package com.yyed.laochat

import android.content.Context
import org.json.JSONArray

/** 本地存储：API key、开关、最近的消息记录。 */
object Store {
    private const val NAME = "laochat"
    private const val MAX_HISTORY = 200

    private fun p(c: Context) = c.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun key(c: Context): String {
        return p(c).getString("key", "") ?: ""
    }

    fun setKey(c: Context, v: String) {
        p(c).edit().putString("key", v.trim()).apply()
    }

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
