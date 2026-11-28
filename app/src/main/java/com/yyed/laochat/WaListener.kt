package com.yyed.laochat

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.Executors

/**
 * 监听通知栏。WhatsApp 的新消息会出现在这里，读到的是原始文字，
 * 不需要 OCR，也不用登录任何账号。
 */
class WaListener : NotificationListenerService() {

    private val pool = Executors.newSingleThreadExecutor()

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try {
            val pkg: String? = sbn.packageName
            if (pkg == null || !pkg.startsWith("com.whatsapp")) return
            if (!Store.auto(this)) return

            val ex = sbn.notification.extras
            val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
            val text = (
                ex.getCharSequence(Notification.EXTRA_TEXT)
                    ?: ex.getCharSequence(Notification.EXTRA_BIG_TEXT)
                )?.toString() ?: ""

            if (text.isBlank()) return
            if (!hasLao(text)) return
            if (text == Store.lastText(this)) return
            Store.setLastText(this, text)

            val ctx = applicationContext
            pool.execute {
                val zh = Api.translate(ctx, text)
                Store.add(ctx, title + ": " + text + " => " + zh)
                Notifier.post(ctx, title, zh)
            }
        } catch (e: Exception) {
            // 监听服务里崩溃会被系统停掉，所以一律吞掉
        }
    }

    override fun onDestroy() {
        pool.shutdown()
        super.onDestroy()
    }
}

/** 把译文弹成一条通知 */
object Notifier {
    private const val CH = "lao_chat"

    fun post(c: Context, title: String, body: String) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CH) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CH, "翻译结果", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val n = Notification.Builder(c, CH)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(if (title.isBlank()) "翻译" else title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .build()
        try {
            nm.notify((System.currentTimeMillis() % 100000).toInt(), n)
        } catch (e: SecurityException) {
            // 没给通知权限
        }
    }
}
