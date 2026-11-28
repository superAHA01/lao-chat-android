package com.yyed.laochat

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/**
 * 调模型。两家厂商轮着试，谁有额度用谁，撞到 429 自动切下一家。
 * 翻译结果先进本地缓存，重复的句子不用再请求。
 */
object Api {

    private class P(val name: String, val endpoint: String, val model: String, val key: String)

    private const val GEMINI =
        "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions"
    private const val GROQ = "https://api.groq.com/openai/v1/chat/completions"

    private const val SYS_TRANSLATE =
        "你是老挝语到中文的翻译助手。老挝语聊天常混用泰语借词、英语缩写和口语省略。" +
            "译文要口语化、像中国人说话，最多三行。只输出译文，不要解释。" +
            "听不懂的缩写保留原文并用（？）标注。"

    private const val SYS_BATCH =
        "你会收到若干条老挝语消息，每条以编号开头。逐条翻译成中文，" +
            "输出格式严格为每行「编号. 译文」，不要合并、不要增减条目、不要解释，" +
            "听不懂的缩写保留原文。"

    private const val SYS_SUMMARY =
        "你在帮一个中国留学生读懂老挝语 WhatsApp 群聊。输入是若干条记录，" +
            "格式为「发送者: 原文 => 中文」。\n" +
            "用中文输出，严格按四块，每块不超过 5 行：\n" +
            "【谁说了什么】按人或主题归类，不要逐条复述\n" +
            "【要你做的事】时间、地点、金额、需要回复的；没有就写\"无\"\n" +
            "【生词】老挝语原词 = 中文，最多 6 个\n" +
            "【建议】现在要不要回、大概回什么，一句话"

    // ---------------- 对外 ----------------

    fun translate(c: Context, text: String): String {
        Store.cacheGet(c, text)?.let { return it }
        val r = chat(c, SYS_TRANSLATE, text)
        if (r.first) Store.cachePut(c, text, r.second)
        return r.second
    }

    fun translateBatch(c: Context, items: List<String>): List<String> {
        val out = arrayOfNulls<String>(items.size)
        val missIdx = ArrayList<Int>()
        for (i in items.indices) {
            val hit = Store.cacheGet(c, items[i])
            if (hit != null) out[i] = hit else missIdx.add(i)
        }
        if (missIdx.isEmpty()) {
            return out.map { it ?: "" }
        }

        val miss = ArrayList<String>()
        for (i in missIdx) miss.add(items[i])

        val sb = StringBuilder()
        for (i in miss.indices) {
            sb.append(i + 1).append(". ")
            sb.append(miss[i].replace("\n", " "))
            sb.append("\n")
        }

        val r = chat(c, SYS_BATCH, sb.toString())
        if (!r.first) {
            for (i in missIdx) out[i] = r.second
            return out.map { it ?: "" }
        }

        val map = HashMap<Int, String>()
        for (line in r.second.lines()) {
            val m = Regex("^\\s*(\\d+)\\s*[.、)]\\s*(.+)$").find(line)
            if (m != null) {
                val idx = m.groupValues[1].toIntOrNull()
                if (idx != null) map[idx] = m.groupValues[2].trim()
            }
        }
        for (j in miss.indices) {
            val zh = map[j + 1]
            if (zh != null) {
                out[missIdx[j]] = zh
                Store.cachePut(c, miss[j], zh)
            } else {
                out[missIdx[j]] = "（没译出来）"
            }
        }
        return out.map { it ?: "" }
    }

    fun summarize(c: Context, text: String): String {
        return chat(c, SYS_SUMMARY, text).second
    }

    // ---------------- 内部 ----------------

    private fun providers(c: Context): List<P> {
        val list = ArrayList<P>()
        val g = Store.key(c)
        if (g.isNotBlank()) list.add(P("Gemini", GEMINI, "gemini-3.5-flash-lite", g))
        val q = Store.groqKey(c)
        if (q.isNotBlank()) {
            list.add(P("Groq-Qwen", GROQ, "qwen/qwen3.8-27b", q))
            list.add(P("Groq-GPT", GROQ, "openai/gpt-oss-120b", q))
        }
        return list
    }

    /** 返回 (是否成功, 文本或错误信息)。失败时自动换下一家。 */
    private fun chat(c: Context, system: String, user: String): Pair<Boolean, String> {
        val ps = providers(c)
        if (ps.isEmpty()) {
            return Pair(false, "还没填 API key（Gemini 或 Groq 至少填一个）")
        }
        var last = ""
        for (p in ps) {
            val r = callOne(p, system, user)
            if (r.first) return r
            last = p.name + "：" + r.second
        }
        return Pair(false, last)
    }

    private fun callOne(p: P, system: String, user: String): Pair<Boolean, String> {
        val conn = URL(p.endpoint).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 20000
            conn.readTimeout = 90000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Authorization", "Bearer " + p.key)

            val msgs = JSONArray()
            msgs.put(JSONObject().put("role", "system").put("content", system))
            msgs.put(JSONObject().put("role", "user").put("content", user))

            val body = JSONObject()
            body.put("model", p.model)
            body.put("temperature", 0.2)
            body.put("messages", msgs)

            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream: InputStream =
                if (code in 200..299) conn.inputStream else conn.errorStream
            val resp = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }

            if (code !in 200..299) {
                return Pair(false, "HTTP " + code + " " + resp.take(120))
            }

            val obj = JSONObject(resp)
            val txt = obj.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()
            if (txt.isBlank()) return Pair(false, "空回复")
            return Pair(true, txt)
        } catch (e: Exception) {
            return Pair(false, e.message ?: e.javaClass.simpleName)
        } finally {
            conn.disconnect()
        }
    }
}
