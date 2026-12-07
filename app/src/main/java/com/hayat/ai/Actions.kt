package com.hayat.ai

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

class HayatAccess : AccessibilityService() {
    companion object {
        @Volatile
        var inst: HayatAccess? = null

        fun global(action: Int): Boolean = inst?.performGlobalAction(action) ?: false
    }

    override fun onServiceConnected() {
        inst = this
    }

    override fun onUnbind(intent: Intent?): Boolean {
        inst = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}
}

object Actions {
    private val tag = Regex("\\[\\[([a-z]+)(?::([^\\]]*))?\\]\\]")

    fun strip(s: String): String = s.replace(tag, "").replace(Regex("\\s+"), " ").trim()

    fun run(ctx: Context, raw: String) {
        val app = ctx.applicationContext
        for (m in tag.findAll(raw)) {
            val a = m.groupValues[1]
            val arg = m.groupValues[2].trim()
            if (a == "remember") {
                if (arg.isNotEmpty()) Mem.add(app, arg)
                continue
            }
            Handler(Looper.getMainLooper()).post {
                try { exec(app, a, arg) } catch (e: Exception) { }
            }
        }
    }

    private fun needAccess(ctx: Context, ok: Boolean) {
        if (!ok) Toast.makeText(ctx, "Settings mein 'Accessibility access' ON karo", Toast.LENGTH_LONG).show()
    }

    private fun exec(ctx: Context, a: String, arg: String) {
        when (a) {
            "open" -> openApp(ctx, arg)
            "web" -> {
                val url = if (arg.startsWith("http")) arg else "https://www.google.com/search?q=" + Uri.encode(arg)
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            "dial" -> {
                val num = arg.filter { it.isDigit() || it == '+' }
                ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$num")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            "torch" -> torch(ctx, arg == "on")
            "volume" -> {
                val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
                am.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    if (arg == "up") AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                    AudioManager.FLAG_SHOW_UI
                )
            }
            "back" -> needAccess(ctx, HayatAccess.global(AccessibilityService.GLOBAL_ACTION_BACK))
            "home" -> needAccess(ctx, HayatAccess.global(AccessibilityService.GLOBAL_ACTION_HOME))
            "recents" -> needAccess(ctx, HayatAccess.global(AccessibilityService.GLOBAL_ACTION_RECENTS))
            "notifications" -> needAccess(ctx, HayatAccess.global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS))
            "lock" -> needAccess(ctx, HayatAccess.global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN))
            "screenshot" -> needAccess(ctx, HayatAccess.global(AccessibilityService.GLOBAL_ACTION_TAKE_SCREENSHOT))
        }
    }

    private fun openApp(ctx: Context, name: String) {
        val pm = ctx.packageManager
        val apps = pm.queryIntentActivities(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0
        )
        val q = name.lowercase().trim()
        if (q.isEmpty()) return
        val best = apps.firstOrNull { it.loadLabel(pm).toString().lowercase() == q }
            ?: apps.firstOrNull { it.loadLabel(pm).toString().lowercase().contains(q) }
            ?: apps.firstOrNull {
                val l = it.loadLabel(pm).toString().lowercase()
                l.length > 2 && q.contains(l)
            }
        if (best == null) {
            Toast.makeText(ctx, "'$name' app nahi mili", Toast.LENGTH_SHORT).show()
            return
        }
        val li = pm.getLaunchIntentForPackage(best.activityInfo.packageName) ?: return
        li.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        ctx.startActivity(li)
    }

    private fun torch(ctx: Context, on: Boolean) {
        val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = cm.cameraIdList.firstOrNull {
            cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return
        cm.setTorchMode(id, on)
    }
}
