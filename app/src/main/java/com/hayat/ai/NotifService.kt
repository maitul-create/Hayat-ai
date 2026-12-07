package com.hayat.ai

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object NotifStore {
    private val items = ArrayList<String>()

    @Synchronized
    fun add(s: String) {
        items.add(0, s)
        if (items.size > 15) items.removeAt(items.size - 1)
    }

    @Synchronized
    fun recent(n: Int): List<String> = items.take(n)
}

class NotifService : NotificationListenerService() {
    private var lastKey = ""
    private val skip = setOf("android", "com.android.systemui", "com.hayat.ai")

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val prefs = getSharedPreferences("hayat", MODE_PRIVATE)
        if (!prefs.getBoolean("notif_on", true)) return
        if (sbn.packageName in skip) return
        val n = sbn.notification
        if (sbn.isOngoing || (n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        val cat = n.category
        if (cat == Notification.CATEGORY_TRANSPORT || cat == Notification.CATEGORY_PROGRESS ||
            cat == Notification.CATEGORY_SERVICE || cat == Notification.CATEGORY_SYSTEM ||
            cat == Notification.CATEGORY_CALL) return
        val ex = n.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim() ?: ""
        val text = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim() ?: ""
        if (title.isEmpty() && text.isEmpty()) return
        val app = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
        } catch (e: Exception) { "Ek app" }
        val key = "${sbn.packageName}|$title|$text"
        if (key == lastKey) return
        lastKey = key
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val isOtp = Regex("otp|verification code|one.time", RegexOption.IGNORE_CASE).containsMatchIn("$title $text")
        val line = if (isOtp) "$time $app: OTP wala message (chhupa diya)"
        else "$time $app: $title - $text".take(200)
        NotifStore.add(line)

        // Sirf wahi apps bolengi jo Settings mein 'announce' list mein hain
        val ann = (prefs.getString("announce", "") ?: "").lowercase()
            .split(",").map { it.trim() }.filter { it.isNotEmpty() }
        if (ann.isNotEmpty() && ann.any { app.lowercase().contains(it) }) {
            val say = if (isOtp) "Boss, $app par OTP wala message aaya hai."
            else "Boss, $app par $title ka message aaya hai. $text".take(300)
            val ctx = applicationContext
            Thread { Voice.speak(ctx, say) }.start()
        }
    }
}
