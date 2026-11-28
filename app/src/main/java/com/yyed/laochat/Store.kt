package com.yyed.laochat

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** 本地存储：API key、开关、消息记录、翻译缓存。 */
object Store {
    private const val NAME = "laochat"
    private const val MAX_HISTORY = 200
    private const val MAX_CACHE = 800
    private const val KEEP_CACHE = 400
    private const val KEY_MAX_LEN = 300

    private fun p(c: Context) = c.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    // ---------- key ----------
    // 优先用手动填的；没填就用编译时内置的
    fun key(c: Context): String {
        val v = p(c).getString("key", "") ?: ""
        if (v.isNotBlank()) return v
        return c.getString(R.string.builtin_gemini).trim()
    }

    fun setKey(c: Context, v: String) {
        p(c).edit().putString("key", v.trim()).apply()
    }

    fun groqKey(c: Context): String {
        val v = p(c).getString("groq", "") ?: ""
        if (v.isNotBlank()) return v
        return c.getString(R.string.builtin_groq).trim()
    }

    fun setGroqKey(c: Context, v: String) {
        p(c).edit().putString("groq", v.trim()).apply()
    }

    /** 这个 key 是不是编译时烧进去的（界面上提示用） */
    fun keyIsBuiltin(c: Context): Boolean {
        val manual = (p(c).getString("key", "") ?: "").isNotBlank()
        return !manual && c.getString(R.string.builtin_gemini).trim().isNotBlank()
    }

    // ---------- 开关 ----------
    fun auto(c: Context): Boolean {
        return p(c).getBoolean("auto", true)
    }

    fun setAuto(c: Context, v: Boolean) {
        p(c).edit().putBoolean("auto", v).apply()
    }

    fun lastText(c: Context): String {
        return p(c).getString("last", "") ?: ""
    }

    fun setLastText(c: Context, v: String) {
        p(c).edit().putString("last", v).apply()
    }

    // ---------- 消息记录 ----------
    fun add(c: Context, line: String) {
        val arr = JSONArray(p(c).getString("hist", "[]"))
        arr.put(line)
        val keep = JSONArray()
        val start = if (arr.length() > MAX_HISTORY) arr.length() - MAX_HISTORY else 0
        var i = start
        while (i < arr.length()) {
            keep.put(arr.getString(i))
            i++
        }
        p(c).edit().putString("hist", keep.toString()).apply()
    }

    fun history(c: Context): List<String> {
        val arr = JSONArray(p(c).getString("hist", "[]"))
        val out = ArrayList<String>()
        var i = 0
        while (i < arr.length()) {
            out.add(arr.getString(i))
            i++
        }
        return out
    }

    fun clear(c: Context) {
        p(c).edit().putString("hist", "[]").apply()
    }

    // ---------- 翻译缓存 ----------
    // 同一个词/同一句话只翻一次；离线时也能命中。
    private fun cacheKey(src: String): String {
        return if (src.length > KEY_MAX_LEN) src.substring(0, KEY_MAX_LEN) else src
    }

    fun cacheGet(c: Context, src: String): String? {
        val obj = JSONObject(p(c).getString("cache", "{}"))
        if (!obj.has(cacheKey(src))) return null
        val v = obj.optString(cacheKey(src), "")
        return if (v.isBlank()) null else v
    }

    fun cachePut(c: Context, src: String, zh: String) {
        if (zh.isBlank()) return
        val prefs = p(c)
        val obj = JSONObject(prefs.getString("cache", "{}"))
        obj.put(cacheKey(src), zh)

        if (obj.length() > MAX_CACHE) {
            val keys = ArrayList<String>()
            val it = obj.keys()
            while (it.hasNext()) keys.add(it.next())
            val trimmed = JSONObject()
            var i = keys.size - KEEP_CACHE
            if (i < 0) i = 0
            while (i < keys.size) {
                val k = keys[i]
                trimmed.put(k, obj.optString(k, ""))
                i++
            }
            prefs.edit().putString("cache", trimmed.toString()).apply()
            return
        }
        prefs.edit().putString("cache", obj.toString()).apply()
    }

    fun cacheSize(c: Context): Int {
        return JSONObject(p(c).getString("cache", "{}")).length()
    }

    fun clearCache(c: Context) {
        p(c).edit().putString("cache", "{}").apply()
    }
}

/** 老挝文 Unicode 区间 U+0E80–U+0EFF */
fun hasLao(s: String): Boolean {
    var i = 0
    while (i < s.length) {
        val code = s[i].code
        if (code in 0x0E80..0x0EFF) return true
        i++
    }
    return false
}
