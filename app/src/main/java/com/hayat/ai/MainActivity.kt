package com.hayat.ai

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
        }
        val title = TextView(this).apply {
            text = "Hayat AI - Stage 1"
            textSize = 24f
            gravity = Gravity.CENTER
        }
        val start = Button(this).apply { text = "Hayat ko bulao" }
        val stop = Button(this).apply { text = "Hayat ko hatao" }
        root.addView(title)
        root.addView(start)
        root.addView(stop)
        setContentView(root)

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
        stop.setOnClickListener { stopService(Intent(this, FloatService::class.java)) }
    }
}
