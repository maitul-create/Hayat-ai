package com.hayat.ai

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("hayat", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }
        val title = TextView(this).apply { text = "Hayat AI - Stage 3"; textSize = 24f }
        val keyBox = EditText(this).apply {
            hint = "Gemini API key yahan paste karo"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(prefs.getString("key", ""))
        }
        val modelBox = EditText(this).apply {
            hint = "Model ka naam"
            setText(prefs.getString("model", "gemini-4-hydrogen"))
        }
        val save = Button(this).apply { text = "Save" }
        val start = Button(this).apply { text = "Hayat ko bulao" }
        val chat = Button(this).apply { text = "Chat kholo" }
        val stop = Button(this).apply { text = "Hayat ko hatao" }
        val access = Button(this).apply { text = "Notification access kholo" }
        val tog = Button(this).apply {
            text = if (prefs.getBoolean("notif_on", true)) "Notification bolna: ON" else "Notification bolna: OFF"
        }
        for (v in listOf(title, keyBox, modelBox, save, start, chat, access, tog, stop)) root.addView(v)
        setContentView(ScrollView(this).apply { addView(root) })

        save.setOnClickListener {
            prefs.edit()
                .putString("key", keyBox.text.toString().trim())
                .putString("model", modelBox.text.toString().trim())
                .apply()
            Toast.makeText(this, "Save ho gaya", Toast.LENGTH_SHORT).show()
        }
        start.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Pehle 'Display over other apps' ON karo", Toast.LENGTH_LONG).show()
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            } else {
                if (Build.VERSION.SDK_INT >= 33) {
                    requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
                }
                startForegroundService(Intent(this, FloatService::class.java))
            }
        }
        chat.setOnClickListener { startActivity(Intent(this, ChatActivity::class.java)) }
        stop.setOnClickListener { stopService(Intent(this, FloatService::class.java)) }
        access.setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        tog.setOnClickListener {
            val on = !prefs.getBoolean("notif_on", true)
            prefs.edit().putBoolean("notif_on", on).apply()
            tog.text = if (on) "Notification bolna: ON" else "Notification bolna: OFF"
        }
    }
}
