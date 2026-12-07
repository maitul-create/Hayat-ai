package com.hayat.ai

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {
    private val fields = LinkedHashMap<String, EditText>()
    private lateinit var prefs: SharedPreferences
    private lateinit var col: LinearLayout

    private fun c(hex: String) = Color.parseColor(hex)
    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()

    private fun box(fill: Int, stroke: Int, radius: Int) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), stroke)
    }

    private fun section(t: String) {
        col.addView(TextView(this).apply {
            text = t
            textSize = 11f
            setTextColor(c("#A78BFA"))
            letterSpacing = 0.15f
            setTypeface(typeface, Typeface.BOLD)
        }, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(20)
            bottomMargin = dp(2)
        })
    }

    private fun field(label: String, key: String, def: String = "", secret: Boolean = false, multi: Boolean = false) {
        col.addView(TextView(this).apply {
            text = label
            textSize = 12f
            setTextColor(c("#9A93C4"))
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        val e = EditText(this).apply {
            setText(prefs.getString(key, def))
            setTextColor(Color.WHITE)
            textSize = 14f
            background = box(c("#120C2B"), c("#2E2460"), 12)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            inputType = when {
                secret -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                multi -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                else -> InputType.TYPE_CLASS_TEXT
            }
            if (multi) {
                minLines = 4
                gravity = Gravity.TOP
            }
        }
        fields[key] = e
        col.addView(e, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })
    }

    private fun button(label: String, f: () -> Unit) {
        col.addView(TextView(this).apply {
            text = label
            textSize = 14f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(12))
            background = box(c("#7C3AED"), c("#7C3AED"), 14)
            setOnClickListener { f() }
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
    }

    private fun save() {
        val ed = prefs.edit()
        for ((k, e) in fields) ed.putString(k, e.text.toString().trim())
        ed.apply()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = c("#07041A")
        window.navigationBarColor = c("#0E0830")
        prefs = getSharedPreferences("hayat", MODE_PRIVATE)
        col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(24), dp(18), dp(40))
        }
        col.addView(TextView(this).apply {
            text = "Settings"
            textSize = 26f
            setTextColor(Color.WHITE)
            setTypeface(typeface, Typeface.BOLD)
        })

        section("ACCOUNT  \u00B7  PERSONAL")
        field("Tumhara naam", "name")
        field("Gemini API key", "key", secret = true)
        field("Gemini model (chat)", "model", "gemini-4-hydrogen")

        section("ASSISTANT  \u00B7  AWAAZ (real ladki jaisi)")
        field("Awaaz model", "tts_model", "gemini-3.1-flash-tts-preview")
        field("Awaaz ka naam (Leda, Aoede, Kore, Zephyr...)", "voice", "Leda")
        field("Awaaz ki bhasha code (khaali = auto)", "tts_lang", "hi-IN")
        button("Awaaz test karo") {
            save()
            Thread {
                Voice.speak(this, "Hi boss, main Hayat hoon. Ab meri awaaz kaisi lag rahi hai?")
                runOnUiThread {
                    val msg = if (Voice.lastError.isEmpty()) "Awaaz chali" else "Awaaz error: " + Voice.lastError.take(150)
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                }
            }.start()
        }

        section("YAADEIN")
        field("Hayat ko jo yaad rakhna hai (ek line ek baat)", "memory", multi = true)

        section("MESSAGES AUR WHATSAPP")
        field("Ye apps ke message Hayat khud bolegi (comma se alag, jaise: WhatsApp, Telegram)", "announce")
        button("Notification access kholo") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        section("PHONE CONTROL")
        button("Accessibility access kholo") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        button("Battery settings kholo") {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }

        button("SAVE") {
            save()
            Toast.makeText(this, "Save ho gaya", Toast.LENGTH_SHORT).show()
        }

        setContentView(ScrollView(this).apply {
            setBackgroundColor(c("#07041A"))
            addView(col)
        })
    }

    override fun onPause() {
        super.onPause()
        save()
    }
}
