package com.hayat.ai

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import java.util.Locale

class NotifService : NotificationListenerService(), TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var lastKey = ""
    private val skip = setOf("android", "com.android.systemui", "com.hayat.ai")

    override fun onCreate() {
        super.onCreate()
        tts = TextToSpeech(this, this)
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale("en", "IN")
            ready = true
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!getSharedPreferences("hayat", MODE_PRIVATE).getBoolean("notif_on", true)) return
        if (!ready || sbn.packageName in skip) return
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
        val speech = if (Regex("otp|verification code|one.time", RegexOption.IGNORE_CASE).containsMatchIn("$title $text"))
            "$app par ek OTP wala message aaya hai. Maine use padha nahi."
        else "$app se. $title. $text".take(300)
        tts?.speak(speech, TextToSpeech.QUEUE_ADD, null, "n")
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }
}
