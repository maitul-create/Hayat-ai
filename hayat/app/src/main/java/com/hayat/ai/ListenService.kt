package com.hayat.ai

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class ListenService : Service(), TextToSpeech.OnInitListener {
    private var rec: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speaking = false
    private var wl: PowerManager.WakeLock? = null
    private val h = Handler(Looper.getMainLooper())
    private val history = ArrayList<Pair<String, String>>()
    private val wake = Regex("hayat|hayaat|hayath|hayyat|हयात|हायात|हयाद|हयत")

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel("hayat_listen", "Hayat sun rahi hai", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, "hayat_listen")
            .setContentTitle("Hayat sun rahi hai")
            .setContentText("'Hayat' bolke bulao")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()
        startForeground(2, n)
        if (tts == null) tts = TextToSpeech(this, this)
        if (wl == null) {
            wl = (getSystemService(POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "hayat:listen")
            wl?.acquire(6 * 60 * 60 * 1000L)
        }
        h.post { startListen() }
        return START_STICKY
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        tts?.language = Locale("en", "IN")
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}
            override fun onDone(utteranceId: String?) { resume() }
            override fun onError(utteranceId: String?) { resume() }
        })
        ttsReady = true
    }

    private fun resume() {
        speaking = false
        h.post { startListen() }
    }

    private fun startListen() {
        if (speaking) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
        rec?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(this)
        rec = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(b: Bundle?) {
                handle(b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: "")
            }
            override fun onError(e: Int) {
                if (e == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    stopSelf()
                    return
                }
                h.postDelayed({ startListen() }, 1200)
            }
            override fun onReadyForSpeech(p: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onPartialResults(b: Bundle?) {}
            override fun onEvent(t: Int, b: Bundle?) {}
        })
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
        r.startListening(i)
    }

    private fun handle(text: String) {
        val low = text.trim().lowercase()
        if (!wake.containsMatchIn(low)) {
            h.postDelayed({ startListen() }, 300)
            return
        }
        val cmd = low.replace(wake, " ").trim()
        if (cmd.isEmpty()) {
            say("Ji boss, boliye!")
            return
        }
        speaking = true
        history.add("user" to cmd)
        val snap = history.toList()
        Thread {
            var reply: String
            var ok = true
            try {
                reply = Brain.reply(this, snap)
            } catch (e: Exception) {
                ok = false
                reply = "Boss, abhi thodi dikkat aa rahi hai. Thodi der baad try karo."
            }
            h.post {
                if (ok) history.add("model" to reply) else history.removeAt(history.size - 1)
                say(reply)
            }
        }.start()
    }

    private fun say(s: String) {
        speaking = true
        if (!ttsReady) {
            speaking = false
            h.postDelayed({ startListen() }, 500)
            return
        }
        tts?.speak(s, TextToSpeech.QUEUE_FLUSH, null, "u")
    }

    override fun onDestroy() {
        h.removeCallbacksAndMessages(null)
        rec?.destroy()
        tts?.shutdown()
        if (wl?.isHeld == true) wl?.release()
        super.onDestroy()
    }
}
