package com.hayat.ai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.ImageView
import android.widget.Toast

class FloatService : Service() {
    private var wm: WindowManager? = null
    private var girl: ImageView? = null
    private val lines = listOf(
        "Hi! Main Hayat hoon 😊",
        "Kaise ho? Aaj ka din kaisa gaya?",
        "Main yahin hoon, bolo kya chahiye!",
        "Aapse baat karke accha lagta hai 💙"
    )

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("hayat", "Hayat AI", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "hayat")
            .setContentTitle("Hayat AI chal rahi hai")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .build()
        startForeground(1, n)
        if (girl == null) addGirl()
        return START_STICKY
    }

    private fun addGirl() {
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val d = resources.displayMetrics.density
        val v = ImageView(this)
        v.setImageResource(R.drawable.girl)
        v.scaleType = ImageView.ScaleType.FIT_CENTER
        val p = WindowManager.LayoutParams(
            (120 * d).toInt(), (150 * d).toInt(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        p.gravity = Gravity.TOP or Gravity.START
        p.x = 0
        p.y = (300 * d).toInt()

        var sx = 0f; var sy = 0f; var px = 0; var py = 0; var moved = false
        v.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; px = p.x; py = p.y; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - sx).toInt(); val dy = (e.rawY - sy).toInt()
                    if (Math.abs(dx) > 10 || Math.abs(dy) > 10) moved = true
                    if (moved) { p.x = px + dx; p.y = py + dy; wm?.updateViewLayout(v, p) }
                }
                MotionEvent.ACTION_UP -> if (!moved) {
                    Toast.makeText(this, lines.random(), Toast.LENGTH_SHORT).show()
                }
            }
            true
        }
        wm?.addView(v, p)
        girl = v
    }

    override fun onDestroy() {
        girl?.let { wm?.removeView(it) }
        girl = null
        super.onDestroy()
    }
}
