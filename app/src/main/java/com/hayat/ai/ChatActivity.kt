package com.hayat.ai

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.ByteArrayOutputStream

class ChatActivity : Activity() {
    private lateinit var list: LinearLayout
    private lateinit var scroll: ScrollView
    private lateinit var input: EditText
    private lateinit var status: TextView
    private val history = ArrayList<Pair<String, String>>()

    private fun c(hex: String) = Color.parseColor(hex)
    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()

    private fun box(fill: Int, stroke: Int, radius: Int) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), stroke)
    }

    private fun bubble(text: String, mine: Boolean): TextView {
        val t = TextView(this).apply {
            this.text = text
            textSize = 15f
            setTextColor(Color.WHITE)
            setPadding(dp(14), dp(10), dp(14), dp(10))
            maxWidth = (resources.displayMetrics.widthPixels * 0.78f).toInt()
            background = box(
                if (mine) c("#6D4AFF") else c("#1B1535"),
                if (mine) c("#8B5CF6") else c("#2E2460"),
                18
            )
        }
        val lp = LinearLayout.LayoutParams(-2, -2).apply {
            topMargin = dp(6)
            gravity = if (mine) Gravity.END else Gravity.START
        }
        list.addView(t, lp)
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
        return t
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = c("#07041A")
        window.navigationBarColor = c("#0E0830")
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(c("#07041A"), c("#0E0830"))
            )
        }
        val header = FrameLayout(this)
        val back = TextView(this).apply {
            text = "\u2190"
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = box(c("#120C2B"), c("#2E2460"), 14)
            setOnClickListener { finish() }
        }
        header.addView(back, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.START or Gravity.CENTER_VERTICAL))
        val tcol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        tcol.addView(TextView(this).apply {
            text = "HAYAT"
            textSize = 20f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
            letterSpacing = 0.25f
        })
        tcol.addView(TextView(this).apply {
            text = "online"
            textSize = 10f
            setTextColor(c("#9A93C4"))
            gravity = Gravity.CENTER
        })
        header.addView(tcol, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        root.addView(header, LinearLayout.LayoutParams(-1, dp(52)))

        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll = ScrollView(this).apply { addView(list) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        status = TextView(this).apply {
            textSize = 11f
            setTextColor(c("#9A93C4"))
            setPadding(dp(6), dp(4), dp(6), dp(4))
        }
        root.addView(status)

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = box(c("#120C2B"), c("#3B2A7A"), 28)
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        val attach = TextView(this).apply {
            text = "\uD83D\uDCCE"
            textSize = 20f
            gravity = Gravity.CENTER
            setOnClickListener {
                startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 11)
            }
        }
        input = EditText(this).apply {
            hint = "Hayat se baat karo..."
            setHintTextColor(c("#9A93C4"))
            setTextColor(Color.WHITE)
            background = null
            textSize = 15f
            maxLines = 3
            imeOptions = EditorInfo.IME_ACTION_SEND
        }
        val mic = TextView(this).apply {
            text = "\uD83C\uDF99"
            textSize = 20f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(c("#7C3AED"))
            }
            setOnClickListener { listen() }
        }
        val sendBtn = TextView(this).apply {
            text = "\u27A4"
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = box(c("#7C3AED"), c("#7C3AED"), 16)
            setOnClickListener { send(input.text.toString(), null) }
        }
        bar.addView(attach, LinearLayout.LayoutParams(dp(40), dp(40)))
        bar.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(mic, LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(6) })
        bar.addView(sendBtn, LinearLayout.LayoutParams(dp(52), dp(44)))
        root.addView(bar, LinearLayout.LayoutParams(-1, -2))
        setContentView(root)

        bubble("Hi boss! Bolo, kya baat karni hai?", false)
        intent.getStringExtra("q")?.let { send(it, null) }
        if (intent.getBooleanExtra("mic", false)) listen()
    }

    private fun listen() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 3)
            return
        }
        status.text = "Sun rahi hoon... bolo"
        Thread {
            val wav = Mic.recordWav(this)
            if (wav == null) {
                runOnUiThread { status.text = "Kuch sunai nahi diya, dobara try karo" }
                return@Thread
            }
            runOnUiThread { status.text = "Samajh rahi hoon..." }
            try {
                val t = Brain.transcribe(this, wav)
                runOnUiThread {
                    status.text = ""
                    if (t.isBlank()) status.text = "Samajh nahi aaya, dobara bolo" else send(t, null)
                }
            } catch (e: Exception) {
                runOnUiThread { status.text = "Error: ${e.message}" }
            }
        }.start()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 3 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) listen()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 11 && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            Thread {
                val jpg = loadJpeg(uri)
                runOnUiThread {
                    if (jpg == null) {
                        status.text = "Photo khul nahi payi"
                    } else {
                        val q = input.text.toString().trim().ifEmpty { "Is photo mein kya hai? Batao." }
                        send(q, jpg)
                    }
                }
            }.start()
        }
    }

    private fun loadJpeg(uri: Uri): ByteArray? {
        return try {
            val opt = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opt) }
            var s = 1
            while (opt.outWidth / s > 1600 || opt.outHeight / s > 1600) s *= 2
            val o2 = BitmapFactory.Options().apply { inSampleSize = s }
            val bmp = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) }
                ?: return null
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.JPEG, 80, out)
            out.toByteArray()
        } catch (e: Exception) {
            null
        }
    }

    private fun send(text: String, image: ByteArray?) {
        val t = text.trim()
        if (t.isEmpty()) return
        input.setText("")
        bubble(if (image != null) "\uD83D\uDCF7 $t" else t, true)
        val th = bubble("Hayat soch rahi hai...", false)
        history.add("user" to t)
        val snap = history.toList()
        Thread {
            try {
                val raw = Brain.reply(this, snap, image)
                val say = Actions.strip(raw)
                runOnUiThread {
                    list.removeView(th)
                    history.add("model" to say)
                    bubble(say, false)
                    Actions.run(this, raw)
                }
                Voice.speak(this, say)
                runOnUiThread {
                    status.text = if (Voice.lastError.isEmpty()) "" else "Awaaz: " + Voice.lastError.take(120)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    list.removeView(th)
                    history.removeAt(history.size - 1)
                    bubble("Error: ${e.message}", false)
                }
            }
        }.start()
    }
}
