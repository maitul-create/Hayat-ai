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
import java.util.Locale

class ChatActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var log: TextView
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private var tts: TextToSpeech? = null
    private val history = ArrayList<Pair<String, String>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this, this)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 72, 24, 24) }
        log = TextView(this).apply { textSize = 17f; text = "Hayat: Hi boss! Bolo, kya baat karni hai?\n\n" }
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
        val snap = history.toList()
        Thread {
            try {
                val reply = Brain.reply(this, snap)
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
