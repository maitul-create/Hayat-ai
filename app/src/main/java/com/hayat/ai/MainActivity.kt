package com.hayat.ai

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : Activity(), SensorEventListener {
    private lateinit var img: ImageView
    private lateinit var glowC: View
    private lateinit var glowP: View
    private lateinit var ground: View
    private lateinit var cardsRow: LinearLayout
    private var sm: SensorManager? = null
    private var baseY = Float.NaN
    private var tx = 0f
    private var ty = 0f
    private lateinit var greet: TextView
    private lateinit var dateV: TextView
    private lateinit var dayV: TextView
    private lateinit var notifV: TextView
    private lateinit var floatV: TextView

    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()

    private fun box(fill: Int, stroke: Int, radius: Int) = GradientDrawable().apply {
        setColor(fill)
        cornerRadius = dp(radius).toFloat()
        setStroke(dp(1), stroke)
    }

    private fun tv(t: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
        text = t
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun card(label: String, value: TextView, sub: TextView): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = box(Color.parseColor("#22FFFFFF"), Color.parseColor("#4400E5FF"), 16)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            addView(tv(label, 10f, Color.parseColor("#8899AA")))
            addView(value)
            addView(sub)
        }
    }

    private fun chat(mic: Boolean) {
        startActivity(Intent(this, ChatActivity::class.java).putExtra("mic", mic))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val white = Color.WHITE
        val gray = Color.parseColor("#8899AA")
        val cyan = Color.parseColor("#00E5FF")
        window.statusBarColor = Color.parseColor("#050816")
        window.navigationBarColor = Color.parseColor("#1A0B2E")

        val root = FrameLayout(this)
        root.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.parseColor("#050816"), Color.parseColor("#0B1B3A"), Color.parseColor("#1A0B2E"))
        )
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(8))
        }
        root.addView(col, FrameLayout.LayoutParams(-1, -1))

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        head.addView(tv("HAYAT", 18f, cyan, true).apply { letterSpacing = 0.3f })
        head.addView(tv("PERSONAL AI", 9f, gray).apply { letterSpacing = 0.3f })
        col.addView(head, LinearLayout.LayoutParams(-1, -2))

        greet = tv("", 22f, white, true)
        col.addView(greet, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(8) })
        col.addView(tv("Ready when you are", 12f, gray))

        val stage = FrameLayout(this)
        fun glow(sizeDp: Int, color: String): View = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                gradientType = GradientDrawable.RADIAL_GRADIENT
                gradientRadius = dp(sizeDp / 2).toFloat()
                colors = intArrayOf(Color.parseColor(color), Color.parseColor("#00000000"))
            }
        }
        glowC = glow(300, "#7700E5FF")
        glowP = glow(220, "#66FF4DA6")
        stage.addView(glowC, FrameLayout.LayoutParams(dp(300), dp(300), Gravity.CENTER))
        stage.addView(glowP, FrameLayout.LayoutParams(dp(220), dp(220), Gravity.CENTER))
        ground = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#5500E5FF"))
            }
        }
        stage.addView(ground, FrameLayout.LayoutParams(dp(170), dp(20), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(4) })
        img = ImageView(this)
        img.setImageResource(R.drawable.girl)
        img.scaleType = ImageView.ScaleType.FIT_CENTER
        img.cameraDistance = 8000f * resources.displayMetrics.density
        img.setOnClickListener { chat(false) }
        stage.addView(img, FrameLayout.LayoutParams(-1, -1))
        col.addView(stage, LinearLayout.LayoutParams(-1, 0, 1f))
        ObjectAnimator.ofFloat(img, "translationY", 0f, -dp(10).toFloat()).apply {
            duration = 2200
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            start()
        }
        for (g in listOf(glowC, glowP)) {
            ObjectAnimator.ofFloat(g, "alpha", 0.55f, 1f).apply {
                duration = 2600
                repeatMode = ValueAnimator.REVERSE
                repeatCount = ValueAnimator.INFINITE
                start()
            }
        }

        dateV = tv("", 20f, white, true)
        dayV = tv("", 10f, gray)
        notifV = tv("", 20f, white, true)
        val moodV = tv("Happy", 20f, Color.parseColor("#FF4DA6"), true)
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        cardsRow = row
        fun addCard(c: View, last: Boolean) {
            val lp = LinearLayout.LayoutParams(0, -2, 1f)
            if (!last) lp.rightMargin = dp(8)
            row.addView(c, lp)
        }
        addCard(card("AAJ", dateV, dayV), false)
        val nCard = card("NOTIFICATION", notifV, tv("tap: ON / OFF", 10f, gray))
        nCard.setOnClickListener {
            val p = getSharedPreferences("hayat", MODE_PRIVATE)
            p.edit().putBoolean("notif_on", !p.getBoolean("notif_on", true)).apply()
            refresh()
        }
        addCard(nCard, false)
        addCard(card("MOOD", moodV, tv("Khush", 10f, gray)), true)
        col.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = box(Color.parseColor("#22FFFFFF"), Color.parseColor("#4400E5FF"), 20)
            setPadding(dp(16), dp(8), dp(8), dp(8))
        }
        bar.addView(tv("Hayat se baat karo...", 14f, white), LinearLayout.LayoutParams(0, -2, 1f))
        val mic = TextView(this).apply {
            text = "\uD83C\uDF99"
            textSize = 26f
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#FFB300"), Color.parseColor("#FF3D00"))
            ).apply { shape = GradientDrawable.OVAL }
        }
        bar.addView(mic, LinearLayout.LayoutParams(dp(64), dp(64)))
        bar.setOnClickListener { chat(false) }
        mic.setOnClickListener { chat(true) }
        col.addView(bar, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun navBtn(v: TextView, f: () -> Unit) {
            v.gravity = Gravity.CENTER
            v.setPadding(0, dp(12), 0, dp(12))
            v.setOnClickListener { f() }
            nav.addView(v, LinearLayout.LayoutParams(0, -2, 1f))
        }
        navBtn(tv("Home", 13f, cyan, true)) { }
        floatV = tv("", 13f, white)
        navBtn(floatV) { toggleFloat() }
        navBtn(tv("Settings", 13f, white)) { startActivity(Intent(this, SettingsActivity::class.java)) }
        col.addView(nav, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })

        setContentView(root)
        refresh()
    }

    private fun toggleFloat() {
        val p = getSharedPreferences("hayat", MODE_PRIVATE)
        if (p.getBoolean("float_on", false)) {
            stopService(Intent(this, FloatService::class.java))
            p.edit().putBoolean("float_on", false).apply()
        } else {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Pehle 'Display over other apps' ON karo", Toast.LENGTH_LONG).show()
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                return
            }
            if (Build.VERSION.SDK_INT >= 33) {
                requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
            }
            startForegroundService(Intent(this, FloatService::class.java))
            p.edit().putBoolean("float_on", true).apply()
        }
        refresh()
    }

    private fun refresh() {
        val p = getSharedPreferences("hayat", MODE_PRIVATE)
        val h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val g = when {
            h < 5 -> "Good night"
            h < 12 -> "Good morning"
            h < 17 -> "Good afternoon"
            h < 21 -> "Good evening"
            else -> "Good night"
        }
        val name = p.getString("name", "") ?: ""
        greet.text = if (name.isEmpty()) g else "$g, $name"
        val d = Date()
        dateV.text = SimpleDateFormat("d MMM", Locale.getDefault()).format(d)
        dayV.text = SimpleDateFormat("EEEE", Locale.getDefault()).format(d)
        val on = p.getBoolean("notif_on", true)
        notifV.text = if (on) "ON" else "OFF"
        notifV.setTextColor(if (on) Color.parseColor("#00E5FF") else Color.parseColor("#8899AA"))
        floatV.text = if (p.getBoolean("float_on", false)) "Floating: ON" else "Floating: OFF"
    }

    override fun onResume() {
        super.onResume()
        refresh()
        sm = getSystemService(SENSOR_SERVICE) as SensorManager
        val acc = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (acc != null) sm?.registerListener(this, acc, SensorManager.SENSOR_DELAY_GAME)
    }

    override fun onPause() {
        super.onPause()
        sm?.unregisterListener(this)
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onSensorChanged(e: SensorEvent) {
        if (e.sensor.type != Sensor.TYPE_ACCELEROMETER) return
        if (baseY.isNaN()) baseY = e.values[1]
        val nx = (-e.values[0] / 5f).coerceIn(-1f, 1f)
        val ny = ((e.values[1] - baseY) / 5f).coerceIn(-1f, 1f)
        tx += (nx - tx) * 0.08f
        ty += (ny - ty) * 0.08f
        val d = resources.displayMetrics.density
        img.translationX = tx * 14f * d
        img.rotationY = -tx * 12f
        img.rotationX = ty * 8f
        glowC.translationX = -tx * 10f * d
        glowC.translationY = -ty * 10f * d
        glowP.translationX = tx * 22f * d
        glowP.translationY = ty * 10f * d
        ground.translationX = tx * 6f * d
        cardsRow.translationX = tx * 4f * d
        greet.translationX = tx * 3f * d
    }
}
