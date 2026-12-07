package com.hayat.ai

import android.Manifest
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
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
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import kotlin.math.min

class MainActivity : Activity(), SensorEventListener {
    private lateinit var sunoSub: TextView
    private lateinit var floatSub: TextView
    private lateinit var body: FrameLayout
    private lateinit var glowC: View
    private lateinit var glowP: View
    private lateinit var ring1: View
    private lateinit var ring2: View
    private lateinit var ring3: View
    private lateinit var ground: View
    private lateinit var hiText: TextView
    private lateinit var alwaysText: TextView
    private var sm: SensorManager? = null
    private var baseY = Float.NaN
    private var tx = 0f
    private var ty = 0f

    private fun c(hex: String) = Color.parseColor(hex)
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

    private fun chat(mic: Boolean, q: String?) {
        val i = Intent(this, ChatActivity::class.java).putExtra("mic", mic)
        if (q != null) i.putExtra("q", q)
        startActivity(i)
    }

    private fun spin(v: View, ms: Long, reverse: Boolean) {
        ObjectAnimator.ofFloat(v, "rotation", if (reverse) 360f else 0f, if (reverse) 0f else 360f).apply {
            duration = ms
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            start()
        }
    }

    private fun loop(v: View, prop: String, a: Float, b: Float, ms: Long) {
        ObjectAnimator.ofFloat(v, prop, a, b).apply {
            duration = ms
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
    }

    private fun glow(sizeDp: Int, color: String): View = View(this).apply {
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            gradientType = GradientDrawable.RADIAL_GRADIENT
            gradientRadius = dp(sizeDp / 2).toFloat()
            colors = intArrayOf(c(color), c("#00000000"))
        }
    }

    private fun card(icon: String, title: String, sub: TextView, onClick: () -> Unit): LinearLayout {
        val ic = TextView(this).apply {
            text = icon
            textSize = 18f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(c("#2A1F5C"))
            }
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = box(c("#120C2B"), c("#2E2460"), 18)
            setPadding(dp(8), dp(10), dp(8), dp(10))
            addView(ic, LinearLayout.LayoutParams(dp(40), dp(40)))
            addView(tv(title, 14f, Color.WHITE, true), LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(4) })
            addView(sub)
            setOnClickListener { onClick() }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val white = Color.WHITE
        val gray = c("#9A93C4")
        window.statusBarColor = c("#07041A")
        window.navigationBarColor = c("#0E0830")

        val root = FrameLayout(this)
        root.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(c("#07041A"), c("#0E0830"), c("#07041A"))
        )
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(10))
        }
        root.addView(col, FrameLayout.LayoutParams(-1, -1))

        // ---- header ----
        val header = FrameLayout(this)
        fun sq(label: String, g: Int) {
            val b = TextView(this).apply {
                text = label
                textSize = 20f
                setTextColor(white)
                gravity = Gravity.CENTER
                background = box(c("#120C2B"), c("#2E2460"), 14)
                setOnClickListener { startActivity(Intent(this@MainActivity, SettingsActivity::class.java)) }
            }
            header.addView(b, FrameLayout.LayoutParams(dp(44), dp(44), g or Gravity.CENTER_VERTICAL))
        }
        sq("\u2630", Gravity.START)
        sq("\u2699", Gravity.END)
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }
        titleCol.addView(tv("HAYAT", 26f, white, true).apply { letterSpacing = 0.25f })
        titleCol.addView(tv("YOUR AI ASSISTANT", 9f, gray).apply { letterSpacing = 0.35f })
        header.addView(titleCol, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
        col.addView(header, LinearLayout.LayoutParams(-1, dp(52)))

        // ---- character stage ----
        val stage = FrameLayout(this)
        glowC = glow(300, "#778B5CF6")
        glowP = glow(220, "#66F472B6")
        ring3 = RingView(this, c("#668B5CF6"), 2)
        ring1 = RingView(this, c("#CCA78BFA"), 0)
        ring2 = RingView(this, c("#AAF472B6"), 1)
        stage.addView(glowC, FrameLayout.LayoutParams(dp(300), dp(300), Gravity.CENTER))
        stage.addView(glowP, FrameLayout.LayoutParams(dp(220), dp(220), Gravity.CENTER))
        stage.addView(ring3, FrameLayout.LayoutParams(dp(300), dp(300), Gravity.CENTER))
        stage.addView(ring1, FrameLayout.LayoutParams(dp(260), dp(260), Gravity.CENTER))
        stage.addView(ring2, FrameLayout.LayoutParams(dp(220), dp(220), Gravity.CENTER))
        spin(ring1, 14000, false)
        spin(ring2, 20000, true)
        spin(ring3, 32000, false)
        ground = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(c("#558B5CF6"))
            }
        }
        stage.addView(
            ground,
            FrameLayout.LayoutParams(dp(170), dp(20), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply { bottomMargin = dp(4) }
        )
        val hv = HayatView(this)
        val cam = 8000f * resources.displayMetrics.density
        hv.cameraDistance = cam
        hv.setOnClickListener { chat(false, null) }
        hv.addOnLayoutChangeListener { v, _, top, _, bottom, _, _, _, _ -> v.pivotY = (bottom - top).toFloat() }
        loop(hv, "rotationY", -9f, 9f, 3600)
        loop(hv, "rotationX", -2.5f, 2.5f, 4700)
        loop(hv, "translationY", 0f, -dp(8).toFloat(), 2200)
        loop(hv, "scaleY", 1f, 1.012f, 2400)
        body = FrameLayout(this)
        body.cameraDistance = cam
        body.addView(hv, FrameLayout.LayoutParams(-1, -1))
        stage.addView(body, FrameLayout.LayoutParams(-1, -1))

        hiText = tv("Hi,\nI'm\nHAYAT \u2661", 24f, white).apply {
            typeface = Typeface.create("cursive", Typeface.ITALIC)
            setShadowLayer(14f, 0f, 0f, c("#8B5CF6"))
        }
        stage.addView(hiText, FrameLayout.LayoutParams(-2, -2, Gravity.START or Gravity.TOP).apply { topMargin = dp(36) })
        alwaysText = tv("Always\nHere\nFor You \u2661", 22f, white).apply {
            typeface = Typeface.create("cursive", Typeface.ITALIC)
            gravity = Gravity.END
            setShadowLayer(14f, 0f, 0f, c("#8B5CF6"))
        }
        stage.addView(alwaysText, FrameLayout.LayoutParams(-2, -2, Gravity.END or Gravity.TOP).apply { topMargin = dp(8) })

        for (g in listOf(glowC, glowP)) {
            ObjectAnimator.ofFloat(g, "alpha", 0.55f, 1f).apply {
                duration = 2600
                repeatMode = ValueAnimator.REVERSE
                repeatCount = ValueAnimator.INFINITE
                start()
            }
        }
        stage.addOnLayoutChangeListener { _, l, t, r, b, _, _, _, _ ->
            val s = min(r - l, b - t)
            if (s > 0) {
                fun sz(v: View, k: Float) {
                    val w = (s * k).toInt()
                    val lp = v.layoutParams
                    if (lp.width != w) {
                        lp.width = w
                        lp.height = w
                        v.layoutParams = lp
                    }
                }
                sz(glowC, 1.1f)
                sz(glowP, 0.85f)
                sz(ring3, 1.0f)
                sz(ring1, 0.86f)
                sz(ring2, 0.72f)
            }
        }
        col.addView(stage, LinearLayout.LayoutParams(-1, 0, 1f))

        // ---- tap to talk ----
        val micWrap = FrameLayout(this)
        val micRing = RingView(this, 0, 3)
        micWrap.addView(micRing, FrameLayout.LayoutParams(-1, -1))
        spin(micRing, 9000, false)
        val micIn = TextView(this).apply {
            text = "\uD83C\uDF99"
            textSize = 28f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(c("#140B3A"))
            }
        }
        micWrap.addView(micIn, FrameLayout.LayoutParams(dp(68), dp(68), Gravity.CENTER))
        micWrap.setOnClickListener { chat(true, null) }
        col.addView(micWrap, LinearLayout.LayoutParams(dp(88), dp(88)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        col.addView(tv("Tap to Talk", 16f, white, true).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(-1, -2))
        col.addView(
            tv("\u00B7\u00B7\u00B7|\u00B7\u00B7\u00B7\u00B7\u00B7|\u00B7\u00B7\u00B7\u00B7\u00B7|\u00B7\u00B7\u00B7", 14f, c("#8B5CF6")).apply { gravity = Gravity.CENTER },
            LinearLayout.LayoutParams(-1, -2)
        )

        // ---- ask bar ----
        val askBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = box(c("#120C2B"), c("#3B2A7A"), 28)
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        val spark = TextView(this).apply {
            text = "\u2726"
            textSize = 18f
            setTextColor(c("#A78BFA"))
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(c("#2A1F5C"))
            }
        }
        val ask = EditText(this).apply {
            hint = "Ask me anything..."
            setHintTextColor(gray)
            setTextColor(white)
            background = null
            textSize = 15f
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_SEND
        }
        val sendBtn = TextView(this).apply {
            text = "\u27A4"
            textSize = 20f
            setTextColor(white)
            gravity = Gravity.CENTER
            background = box(c("#7C3AED"), c("#7C3AED"), 16)
        }
        fun doAsk() {
            val q = ask.text.toString().trim()
            if (q.isNotEmpty()) {
                ask.setText("")
                chat(false, q)
            }
        }
        sendBtn.setOnClickListener { doAsk() }
        ask.setOnEditorActionListener { _, id, _ ->
            if (id == EditorInfo.IME_ACTION_SEND) {
                doAsk()
                true
            } else false
        }
        askBar.addView(spark, LinearLayout.LayoutParams(dp(40), dp(40)))
        askBar.addView(ask, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(8) })
        askBar.addView(sendBtn, LinearLayout.LayoutParams(dp(56), dp(44)))
        col.addView(askBar, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        // ---- cards ----
        sunoSub = tv("", 10f, gray).apply { gravity = Gravity.CENTER }
        floatSub = tv("", 10f, gray).apply { gravity = Gravity.CENTER }
        val chatSub = tv("Instant answers", 10f, gray).apply { gravity = Gravity.CENTER }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun addCard(v: View, last: Boolean) {
            val lp = LinearLayout.LayoutParams(0, -2, 1f)
            if (!last) lp.rightMargin = dp(8)
            row.addView(v, lp)
        }
        addCard(card("\uD83D\uDCAC", "Chat", chatSub) { chat(false, null) }, false)
        addCard(card("\uD83D\uDC42", "Suno", sunoSub) { toggleListen() }, false)
        addCard(card("\u2728", "Float", floatSub) { toggleFloat() }, true)
        col.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        // ---- bottom nav ----
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = box(c("#1A1245"), c("#2E2460"), 30)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        fun item(icon: String, label: String, active: Boolean, f: () -> Unit): View {
            val cl = if (active) c("#FFB020") else gray
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
                setPadding(0, dp(6), 0, dp(6))
                addView(tv(icon, 18f, cl).apply { gravity = Gravity.CENTER })
                addView(tv(label, 11f, cl, active))
                setOnClickListener { f() }
            }
        }
        nav.addView(item("\uD83C\uDFE0", "Home", true) { }, LinearLayout.LayoutParams(0, -2, 1f))
        nav.addView(item("\uD83D\uDCAC", "Chat", false) { chat(false, null) }, LinearLayout.LayoutParams(0, -2, 1f))
        val orb = TextView(this).apply {
            text = "\u2726"
            textSize = 22f
            setTextColor(white)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                gradientType = GradientDrawable.RADIAL_GRADIENT
                gradientRadius = dp(28).toFloat()
                colors = intArrayOf(c("#C4B5FD"), c("#6D28D9"), c("#2E1065"))
                setStroke(dp(3), c("#C9A24D"))
            }
            setOnClickListener { chat(true, null) }
        }
        nav.addView(orb, LinearLayout.LayoutParams(dp(56), dp(56)).apply {
            leftMargin = dp(6)
            rightMargin = dp(6)
        })
        nav.addView(item("\uD83D\uDD14", "Notifs", false) { chat(false, "Hayat abhi kya notification aayi hai?") }, LinearLayout.LayoutParams(0, -2, 1f))
        nav.addView(item("\u2699", "Settings", false) { startActivity(Intent(this, SettingsActivity::class.java)) }, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(nav, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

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

    private fun toggleListen() {
        val p = getSharedPreferences("hayat", MODE_PRIVATE)
        if (p.getBoolean("listen_on", false)) {
            stopService(Intent(this, ListenService::class.java))
            p.edit().putBoolean("listen_on", false).apply()
            refresh()
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 2)
            return
        }
        startListening()
    }

    private fun startListening() {
        startForegroundService(Intent(this, ListenService::class.java))
        getSharedPreferences("hayat", MODE_PRIVATE).edit().putBoolean("listen_on", true).apply()
        refresh()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 2 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            startListening()
        }
    }

    private fun refresh() {
        val p = getSharedPreferences("hayat", MODE_PRIVATE)
        sunoSub.text = if (p.getBoolean("listen_on", false)) "ON" else "OFF"
        floatSub.text = if (p.getBoolean("float_on", false)) "ON" else "OFF"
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
        body.translationX = tx * 14f * d
        body.rotationY = -tx * 12f
        body.rotationX = ty * 8f
        glowC.translationX = -tx * 10f * d
        glowC.translationY = -ty * 10f * d
        glowP.translationX = tx * 22f * d
        glowP.translationY = ty * 10f * d
        ring1.translationX = -tx * 8f * d
        ring2.translationX = tx * 5f * d
        ring3.translationX = -tx * 14f * d
        ground.translationX = tx * 6f * d
        hiText.translationX = tx * 5f * d
        alwaysText.translationX = tx * 5f * d
    }
}
