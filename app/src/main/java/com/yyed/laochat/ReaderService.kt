package com.yyed.laochat

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

/**
 * 无障碍服务：读当前屏幕上的文字 + 悬浮窗显示译文。
 *
 * 用 TYPE_ACCESSIBILITY_OVERLAY，不需要「悬浮窗」权限，只要开启无障碍即可。
 */
class ReaderService : AccessibilityService() {

    private var wm: WindowManager? = null
    private var bubble: View? = null
    private var panel: View? = null
    private val ui = Handler(Looper.getMainLooper())
    private val pool = Executors.newSingleThreadExecutor()

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        showBubble()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // 不需要实时事件，只在点悬浮球时抓一次
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        removeView(bubble)
        removeView(panel)
        pool.shutdown()
        super.onDestroy()
    }

    // ---------------- 悬浮球 ----------------

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    private fun showBubble() {
        if (bubble != null) return
        val ctx = this
        val tv = TextView(ctx)
        tv.text = "译"
        tv.textSize = 18f
        tv.setTextColor(Color.WHITE)
        tv.gravity = Gravity.CENTER
        val bg = GradientDrawable()
        bg.shape = GradientDrawable.OVAL
        bg.setColor(Color.parseColor("#1E88E5"))
        tv.background = bg

        val lp = WindowManager.LayoutParams(
            dp(56), dp(56),
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = dp(8)
        lp.y = dp(260)

        var downX = 0f
        var downY = 0f
        var startX = 0
        var startY = 0
        var moved = false

        tv.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downX = e.rawX
                    downY = e.rawY
                    startX = lp.x
                    startY = lp.y
                    moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - downX).toInt()
                    val dy = (e.rawY - downY).toInt()
                    if (Math.abs(dx) > dp(8) || Math.abs(dy) > dp(8)) moved = true
                    lp.x = startX + dx
                    lp.y = startY + dy
                    wm?.updateViewLayout(tv, lp)
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) openPanel()
                }
            }
            true
        }

        try {
            wm?.addView(tv, lp)
            bubble = tv
        } catch (e: Exception) {
            toast("悬浮球创建失败：" + (e.message ?: ""))
        }
    }

    // ---------------- 抓屏 + 面板 ----------------

    private fun collectTexts(): List<String> {
        val root = rootInActiveWindow ?: return emptyList()
        val out = ArrayList<String>()
        val seen = HashSet<String>()
        walk(root, out, seen, 0)
        return out
    }

    private fun walk(
        node: AccessibilityNodeInfo?,
        out: MutableList<String>,
        seen: MutableSet<String>,
        depth: Int
    ) {
        if (node == null || depth > 60 || out.size >= 120) return
        val t = node.text?.toString()?.trim()
        if (!t.isNullOrEmpty() && t.length >= 2 && hasLao(t)) {
            if (seen.add(t)) out.add(t)
        }
        var i = 0
        while (i < node.childCount) {
            walk(node.getChild(i), out, seen, depth + 1)
            i++
        }
    }

    private fun openPanel() {
        val texts = collectTexts()
        if (texts.isEmpty()) {
            toast("这一屏没读到老挝文（先切到 WhatsApp 聊天页）")
            return
        }
        showPanel(texts)
    }

    private fun showPanel(texts: List<String>) {
        removeView(panel)
        val ctx = this

        val root = LinearLayout(ctx)
        root.orientation = LinearLayout.VERTICAL
        root.setBackgroundColor(Color.parseColor("#EE1B1B1B"))
        root.setPadding(dp(12), dp(10), dp(12), dp(10))

        val head = LinearLayout(ctx)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL

        val title = TextView(ctx)
        title.text = "读到 " + texts.size + " 条"
        title.setTextColor(Color.WHITE)
        title.textSize = 15f
        head.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val all = Button(ctx)
        all.text = "全译"
        head.addView(all)

        val close = Button(ctx)
        close.text = "×"
        head.addView(close)

        root.addView(head)

        val sv = ScrollView(ctx)
        val list = LinearLayout(ctx)
        list.orientation = LinearLayout.VERTICAL
        sv.addView(list)
        root.addView(
            sv,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(320)
            )
        )

        val rows = ArrayList<Pair<String, TextView>>()
        for (t in texts) {
            val row = LinearLayout(ctx)
            row.orientation = LinearLayout.VERTICAL
            row.setPadding(0, dp(8), 0, dp(8))

            val src = TextView(ctx)
            src.text = t
            src.setTextColor(Color.parseColor("#B0B0B0"))
            src.textSize = 12f
            row.addView(src)

            val dst = TextView(ctx)
            dst.text = "点一下翻译"
            dst.setTextColor(Color.WHITE)
            dst.textSize = 16f
            row.addView(dst)

            row.setOnClickListener { translateOne(t, dst) }
            list.addView(row)
            rows.add(row to dst)
        }

        all.setOnClickListener { translateAll(texts, rows) }
        close.setOnClickListener { removeView(panel); panel = null }

        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.BOTTOM

        try {
            wm?.addView(root, lp)
            panel = root
        } catch (e: Exception) {
            toast("面板创建失败：" + (e.message ?: ""))
        }
    }

    private fun translateOne(text: String, target: TextView) {
        target.text = "翻译中…"
        pool.execute {
            val zh = Api.translate(this, text)
            ui.post { target.text = zh }
        }
    }

    private fun translateAll(texts: List<String>, rows: List<Pair<String, TextView>>) {
        for ((_, v) in rows) v.text = "…"
        pool.execute {
            val result = Api.translateBatch(this, texts)
            ui.post {
                for (i in rows.indices) {
                    rows[i].second.text =
                        if (i < result.size) result[i] else "（没译出来）"
                }
            }
        }
    }

    // ---------------- 工具 ----------------

    private fun removeView(v: View?) {
        if (v == null) return
        try {
            wm?.removeView(v)
        } catch (e: Exception) {
            // 已经移除过
        }
    }

    private fun toast(s: String) {
        try {
            Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
        }
    }
}
