package com.hayat.ai

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

object Voice {
    @Volatile
    var lastError: String = ""
    private val lock = Any()

    /** Blocking. Background thread se hi bulao. */
    fun speak(ctx: Context, text: String) {
        synchronized(lock) {
            lastError = ""
            val clean = text.replace(Regex("[*_#`\\[\\]]"), "").trim().take(500)
            if (clean.isEmpty()) return
            val pcm = try { fetch(ctx, clean) } catch (e: Exception) {
                lastError = e.message ?: "Awaaz error"
                null
            }
            if (pcm != null) play(pcm) else fallback(ctx, clean)
        }
    }

    private fun fetch(ctx: Context, text: String): ByteArray {
        val p = ctx.getSharedPreferences("hayat", Context.MODE_PRIVATE)
        val model = (p.getString("tts_model", "") ?: "").ifEmpty { "gemini-3.1-flash-tts-preview" }
        val voice = (p.getString("voice", "") ?: "").ifEmpty { "Leda" }
        val lang = p.getString("tts_lang", "hi-IN") ?: ""
        val tries = if (lang.isNotEmpty()) listOf(true, false) else listOf(false)
        var err: Exception? = null
        for (useLang in tries) {
            try {
                val sc = JSONObject().put("voiceConfig",
                    JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", voice)))
                if (useLang) sc.put("languageCode", lang)
                val body = JSONObject()
                    .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(
                        JSONObject().put("text", "Say in a warm, sweet, friendly young Indian girl's voice: $text")))))
                    .put("generationConfig", JSONObject()
                        .put("responseModalities", JSONArray().put("AUDIO"))
                        .put("speechConfig", sc))
                val j = Brain.post(ctx, model, body)
                val parts = j.getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts")
                for (i in 0 until parts.length()) {
                    val po = parts.getJSONObject(i)
                    val inl = po.optJSONObject("inlineData") ?: po.optJSONObject("inline_data")
                    if (inl != null) return Base64.decode(inl.getString("data"), Base64.DEFAULT)
                }
                throw Exception("Awaaz data nahi mila")
            } catch (e: Exception) {
                err = e
            }
        }
        throw err ?: Exception("Awaaz error")
    }

    private fun play(pcm: ByteArray) {
        val t = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(24000)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(pcm.size)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        t.write(pcm, 0, pcm.size)
        t.play()
        val frames = pcm.size / 2
        var waited = 0
        while (t.playbackHeadPosition < frames && waited < 90000) {
            Thread.sleep(50)
            waited += 50
        }
        t.stop()
        t.release()
    }

    private fun fallback(ctx: Context, text: String) {
        val done = CountDownLatch(1)
        var tts: TextToSpeech? = null
        tts = TextToSpeech(ctx.applicationContext) { st ->
            if (st == TextToSpeech.SUCCESS) {
                tts?.language = Locale("en", "IN")
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) { done.countDown() }
                    override fun onError(utteranceId: String?) { done.countDown() }
                })
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "fb")
            } else {
                done.countDown()
            }
        }
        done.await(30, TimeUnit.SECONDS)
        tts?.shutdown()
    }
}

object Mic {
    /** Blocking. Bolna shuru hone par record karta hai, chup hone par rukta hai. */
    fun recordWav(ctx: Context, maxMs: Int = 15000): ByteArray? {
        if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return null
        val sr = 16000
        val minBuf = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) return null
        val ar = AudioRecord(
            MediaRecorder.AudioSource.MIC, sr,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minBuf * 2
        )
        if (ar.state != AudioRecord.STATE_INITIALIZED) {
            ar.release()
            return null
        }
        val pcm = ByteArrayOutputStream()
        val buf = ShortArray(1600)
        var started = false
        var silent = 0
        var total = 0
        ar.startRecording()
        try {
            while (total < maxMs) {
                val n = ar.read(buf, 0, buf.size)
                if (n <= 0) break
                var sum = 0.0
                for (i in 0 until n) sum += buf[i].toDouble() * buf[i].toDouble()
                val rms = Math.sqrt(sum / n)
                val bb = ByteArray(n * 2)
                for (i in 0 until n) {
                    bb[i * 2] = (buf[i].toInt() and 0xff).toByte()
                    bb[i * 2 + 1] = (buf[i].toInt() shr 8).toByte()
                }
                pcm.write(bb)
                total += 100
                if (rms > 700) {
                    started = true
                    silent = 0
                } else if (started) {
                    silent += 100
                    if (silent >= 1400) break
                }
                if (!started && total >= 6000) return null
            }
        } finally {
            ar.stop()
            ar.release()
        }
        if (!started) return null
        return wav(pcm.toByteArray(), sr)
    }

    private fun wav(pcm: ByteArray, sr: Int): ByteArray {
        val bb = ByteBuffer.allocate(44 + pcm.size).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray())
        bb.putInt(36 + pcm.size)
        bb.put("WAVE".toByteArray())
        bb.put("fmt ".toByteArray())
        bb.putInt(16)
        bb.putShort(1)
        bb.putShort(1)
        bb.putInt(sr)
        bb.putInt(sr * 2)
        bb.putShort(2)
        bb.putShort(16)
        bb.put("data".toByteArray())
        bb.putInt(pcm.size)
        bb.put(pcm)
        return bb.array()
    }
}
