package com.hayat.ai

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class ChatActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var log: TextView
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private var tts: TextToSpeech? = null
    private val history = ArrayList<Pair<String, String>>()

    private val system = "Tum Hayat ho, ek friendly, pyaari ladki jaisi AI dost. " +
        "Hamesha simple Hinglish (Roman letters mein Hindi+English) mein baat karo. " +
        "Jawab chhote rakho, 1 se 3 vaakya. Emoji mat use karo. Dosti bhare, garam tone mein bolo."

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 72, 24, 24) }
        log = TextView(this).apply { textSize = 17f; text = "Hayat: Hi! Bolo, kya baat karni hai?\n\n" }
        scroll = ScrollView(this).apply { addView(log) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val row = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        input = EditText(this).apply { hint = "Yahan likho" }
        val mic = Button(this).apply { text = "Mic" }
        val send = Button(this).apply { text = "Bhejo" }
        row.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(mic)
        row.addView(send)
        root.addView(row)
        setContentView(root)

        send.setOnClickListener { send(input.text.toString()) }
        mic.setOnClickListener {
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            try { startActivityForResult(i, 10) }
            catch (e: Exception) { Toast.makeText(this, "Is phone par voice input nahi mila", Toast.LENGTH_LONG).show() }
        }
        if (intent.getBooleanExtra("mic", false)) mic.performClick()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) tts?.language = Locale("en", "IN")
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 10 && resultCode == RESULT_OK) {
            val t = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (t != null) send(t)
        }
    }

    private fun add(s: String) {
        log.append(s + "\n\n")
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun send(text: String) {
        val t = text.trim()
        if (t.isEmpty()) return
        input.setText("")
        add("Aap: $t")
        history.add("user" to t)
        val prefs = getSharedPreferences("hayat", MODE_PRIVATE)
        val key = prefs.getString("key", "") ?: ""
        val model = (prefs.getString("model", "") ?: "").ifEmpty { "gemini-4-hydrogen" }
        if (key.isEmpty()) {
            history.removeAt(history.size - 1)
            add("Hayat: Pehle app ke pehle page par API key save karo.")
            return
        }
        Thread {
            try {
                var h = history.takeLast(12)
                if (h.firstOrNull()?.first == "model") h = h.drop(1)
                val contents = JSONArray()
                for ((r, x) in h) contents.put(JSONObject().put("role", r)
                    .put("parts", JSONArray().put(JSONObject().put("text", x))))
                val body = JSONObject()
                    .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
                    .put("contents", contents)
                var resp = ""
                var attempt = 0
                while (true) {
                    attempt++
                    val c = URL("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent")
                        .openConnection() as HttpURLConnection
                    c.requestMethod = "POST"
                    c.connectTimeout = 20000
                    c.readTimeout = 40000
                    c.doOutput = true
                    c.setRequestProperty("Content-Type", "application/json")
                    c.setRequestProperty("x-goog-api-key", key)
                    c.outputStream.use { it.write(body.toString().toByteArray()) }
                    val code = c.responseCode
                    resp = (if (code == 200) c.inputStream else c.errorStream).bufferedReader().readText()
                    if (code == 200) break
                    if ((code == 503 || code == 429 || code == 500) && attempt < 3) {
                        Thread.sleep(2000L * attempt)
                        continue
                    }
                    throw Exception("HTTP $code: " + resp.take(250))
                }
                val parts = JSONObject(resp).getJSONArray("candidates").getJSONObject(0)
                    .getJSONObject("content").getJSONArray("parts")
                val sb = StringBuilder()
                for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text", ""))
                val reply = sb.toString().trim()
                runOnUiThread {
                    history.add("model" to reply)
                    add("Hayat: $reply")
                    tts?.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "h")
                }
            } catch (e: Exception) {
                runOnUiThread {
                    history.removeAt(history.size - 1)
                    add("Error: ${e.message}")
                }
            }
        }.start()
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }
}
