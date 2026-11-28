package com.yyed.laochat

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** 直接调 OpenAI 兼容接口，不引第三方库，减少编译失败的可能。 */
object Api {

    private const val ENDPOINT =
        "https://generativelanguage.googleapis.com/v1beta/openai/chat/completions"
    private const val MODEL = "gemini-3.5-flash-lite"

    private const val SYS_TRANSLATE =
        "你是老挝语到中文的翻译助手。老挝语聊天常混用泰语借词、英语缩写和口语省略。" +
            "译文要口语化、像中国人说话，最多三行。只输出译文，不要解释。" +
            "听不懂的缩写保留原文并用（？）标注。"

    private const val SYS_SUMMARY =
        "你在帮一个中国留学生读懂老挝语 WhatsApp 群聊。输入是若干条记录，" +
            "格式为「发送者: 原文 => 中文」。\n" +
            "用中文输出，严格按四块，每块不超过 5 行：\n" +
            "【谁说了什么】按人或主题归类，不要逐条复述\n" +
            "【要你做的事】时间、地点、金额、需要回复的；没有就写\"无\"\n" +
            "【生词】老挝语原词 = 中文，最多 6 个\n" +
            "【建议】现在要不要回、大概回什么，一句话"

    fun translate(c: Context, text: String): String = chat(c, SYS_TRANSLATE, text)

    /** 一次请求翻多条，省时间也省额度。返回顺序与输入一致。 */
    fun translateBatch(c: Context, items: List<String>): List<String> {
        if (items.isEmpty()) return emptyList()
        val sb = StringBuilder()
        for (i in items.indices) {
            sb.append(i + 1).append(". ")
            sb.append(items[i].replace("\n", " "))
            sb.append("\n")
        }
        val sys = "你会收到若干条老挝语消息，每条以编号开头。逐条翻译成中文，" +
            "输出格式严格为每行「编号. 译文」，不要合并、不要增减条目、不要解释，" +
            "听不懂的缩写保留原文。"
        val out = chat(c, sys, sb.toString())

        val map = HashMap<Int, String>()
        for (line in out.lines()) {
            val m = Regex("^\\s*(\\d+)\\s*[.、)]\\s*(.+)$").find(line)
            if (m != null) {
                val idx = m.groupValues[1].toIntOrNull()
                if (idx != null) map[idx] = m.groupValues[2].trim()
            }
        }
        val res = ArrayList<String>()
        for (i in items.indices) res.add(map[i + 1] ?: "（没译出来）")
        return res
    }

    fun summarize(c: Context, text: String): String = chat(c, SYS_SUMMARY, text)

    private fun chat(c: Context, system: String, user: String): String {
        val key = Store.key(c)
        if (key.isBlank()) return "还没填 API key（打开 App 粘贴后保存）"

        var conn: HttpURLConnection? = null
        try {
            conn = URL(ENDPOINT).openConnection() as HttpURLConnection
            conn.requestMethod = "POST"
            conn.connectTimeout = 20000
            conn.readTimeout = 90000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Authorization", "Bearer " + key)

            val msgs = JSONArray()
            msgs.put(JSONObject().put("role", "system").put("content", system))
            msgs.put(JSONObject().put("role", "user").put("content", user))

            val body = JSONObject()
            body.put("model", MODEL)
            body.put("temperature", 0.2)
            body.put("messages", msgs)

            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream: InputStream =
                if (code in 200..299) conn.inputStream else conn.errorStream
            val resp = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }

            if (code !in 200..299) return "HTTP " + code + "：" + resp.take(180)

            val obj = JSONObject(resp)
            return obj.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()
        } catch (e: Exception) {
            return "出错：" + (e.message ?: e.javaClass.simpleName)
        } finally {
            conn?.disconnect()
        }
    }
}
