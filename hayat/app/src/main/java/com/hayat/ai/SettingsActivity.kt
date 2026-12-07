package com.hayat.ai

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("hayat", MODE_PRIVATE)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }
        val title = TextView(this).apply { text = "Settings"; textSize = 24f }
        val nameBox = EditText(this).apply {
            hint = "Aapka naam (greeting ke liye)"
            setText(prefs.getString("name", ""))
        }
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
        val access = Button(this).apply { text = "Notification access kholo" }
        for (v in listOf(title, nameBox, keyBox, modelBox, save, access)) root.addView(v)
        setContentView(ScrollView(this).apply { addView(root) })

        save.setOnClickListener {
            prefs.edit()
                .putString("name", nameBox.text.toString().trim())
                .putString("key", keyBox.text.toString().trim())
                .putString("model", modelBox.text.toString().trim())
                .apply()
            Toast.makeText(this, "Save ho gaya", Toast.LENGTH_SHORT).show()
        }
        access.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
    }
}
