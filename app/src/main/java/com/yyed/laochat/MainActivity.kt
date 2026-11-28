package com.yyed.laochat

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var keyEdit: EditText
    private lateinit var groqEdit: EditText
    private lateinit var autoBox: CheckBox
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val ll = LinearLayout(this)
        ll.orientation = LinearLayout.VERTICAL
        ll.setPadding(48, 72, 48, 48)

        val title = TextView(this)
        title.text = "老挝语群聊翻译"
        title.textSize = 22f
        ll.addView(title)

        val desc = TextView(this)
        desc.text = "悬浮球读屏翻译 + 通知自动翻译 + 本地缓存"
        desc.textSize = 13f
        ll.addView(desc)

        val l1 = TextView(this)
        l1.text = "Gemini key（首选）"
        ll.addView(l1)
        keyEdit = EditText(this)
        keyEdit.hint = "AIza..."
        keyEdit.setText(Store.key(this))
        keyEdit.inputType = InputType.TYPE_CLASS_TEXT
        ll.addView(keyEdit)

        val l2 = TextView(this)
        l2.text = "Groq key（备选，Gemini 额度用完自动切）"
        ll.addView(l2)
        groqEdit = EditText(this)
        groqEdit.hint = "gsk_..."
        groqEdit.setText(Store.groqKey(this))
        groqEdit.inputType = InputType.TYPE_CLASS_TEXT
        ll.addView(groqEdit)

        val save = Button(this)
        save.text = "保存 key"
        save.setOnClickListener {
            Store.setKey(this, keyEdit.text.toString())
            Store.setGroqKey(this, groqEdit.text.toString())
            refresh()
            toast("已保存")
        }
        ll.addView(save)

        autoBox = CheckBox(this)
        autoBox.text = "收到 WhatsApp 消息时自动翻译"
        autoBox.isChecked = Store.auto(this)
        autoBox.setOnCheckedChangeListener { _, v -> Store.setAuto(this, v) }
        ll.addView(autoBox)

        val perm = Button(this)
        perm.text = "① 开启通知使用权"
        perm.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        ll.addView(perm)

        val sum = Button(this)
        sum.text = "② 总结最近的群消息"
        sum.setOnClickListener { summarize() }
        ll.addView(sum)

        val acc = Button(this)
        acc.text = "③ 开启悬浮翻译（无障碍服务）"
        acc.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        ll.addView(acc)

        val clr = Button(this)
        clr.text = "清空消息记录"
        clr.setOnClickListener {
            Store.clear(this)
            refresh()
            toast("已清空记录")
        }
        ll.addView(clr)

        val clrCache = Button(this)
        clrCache.text = "清空翻译缓存"
        clrCache.setOnClickListener {
            Store.clearCache(this)
            refresh()
            toast("缓存已清空")
        }
        ll.addView(clrCache)

        status = TextView(this)
        ll.addView(status)

        val root = ScrollView(this)
        root.addView(
            ll,
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        setContentView(root)

        askNotifPermission()
        refresh()
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val hist = Store.history(this).size
        val cache = Store.cacheSize(this)
        val gem = when {
            Store.key(this).isBlank() -> "Gemini✗"
            Store.keyIsBuiltin(this) -> "Gemini✓内置"
            else -> "Gemini✓"
        }
        val groq = if (Store.groqKey(this).isNotBlank()) "Groq✓" else "Groq✗"
        status.text = "记录 $hist 条 · 缓存 $cache 句 · $gem $groq"
    }

    private fun askNotifPermission() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            }
        }
    }

    private fun summarize() {
        val hist = Store.history(this)
        if (hist.isEmpty()) {
            toast("还没有记录，先去群里收几条消息")
            return
        }
        toast("总结中，请稍等…")
        val text = hist.takeLast(120).joinToString("\n")
        Thread {
            val out = Api.summarize(this, text)
            runOnUiThread { showResult(out) }
        }.start()
    }

    private fun showResult(s: String) {
        val tv = TextView(this)
        tv.text = s
        tv.textSize = 15f
        tv.setPadding(40, 40, 40, 40)
        val sv = ScrollView(this)
        sv.addView(tv)
        AlertDialog.Builder(this)
            .setTitle("总结")
            .setView(sv)
            .setPositiveButton("关闭", null)
            .show()
    }

    private fun toast(s: String) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    }
}
