package com.overlaycontrol.app.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.random.Random

/**
 * AccessibilityService strictly scoped to dispatching user-configured tap gestures.
 * canRetrieveWindowContent is explicitly false in accessibility_service_config.xml so
 * this service never reads text, passwords, or view hierarchies.
 */
class AutoClickAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        notifyStateChanged(true)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally unused: this service does not inspect or collect screen events.
    }

    override fun onInterrupt() {
        // No ongoing speech/feedback to interrupt.
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
            notifyStateChanged(false)
        }
        super.onDestroy()
    }

    fun performTap(
        x: Int,
        y: Int,
        doubleTap: Boolean = false,
        jitterPx: Int = 0,
        maxWidth: Int = 0,
        maxHeight: Int = 0,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        var tx = x
        var ty = y
        if (jitterPx > 0) {
            tx += Random.nextInt(-jitterPx, jitterPx + 1)
            ty += Random.nextInt(-jitterPx, jitterPx + 1)
        }
        if (maxWidth > 0) tx = tx.coerceIn(0, maxWidth - 1)
        if (maxHeight > 0) ty = ty.coerceIn(0, maxHeight - 1)

        dispatchSingleTap(tx.toFloat(), ty.toFloat()) { ok ->
            if (ok && doubleTap) {
                mainHandler.postDelayed({
                    dispatchSingleTap(tx.toFloat(), ty.toFloat(), onComplete)
                }, 65L)
            } else {
                onComplete?.invoke(ok)
            }
        }
    }

    private fun dispatchSingleTap(
        x: Float,
        y: Float,
        onComplete: ((Boolean) -> Unit)?
    ) {
        val path = Path().apply { moveTo(x, y) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 45L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        val callback = object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) {
                onComplete?.invoke(true)
            }

            override fun onCancelled(gestureDescription: GestureDescription?) {
                onComplete?.invoke(false)
            }
        }

        val dispatched = runCatching { dispatchGesture(gesture, callback, mainHandler) }.getOrDefault(false)
        if (!dispatched) {
            onComplete?.invoke(false)
        }
    }

    companion object {
        @Volatile
        var instance: AutoClickAccessibilityService? = null
            private set

        private val listeners = CopyOnWriteArrayList<(Boolean) -> Unit>()

        fun addStateListener(listener: (Boolean) -> Unit) {
            listeners.addIfAbsent(listener)
        }

        fun removeStateListener(listener: (Boolean) -> Unit) {
            listeners.remove(listener)
        }

        private fun notifyStateChanged(connected: Boolean) {
            listeners.forEach { it(connected) }
        }

        fun isEnabledInSettings(context: Context): Boolean {
            if (instance != null) return true
            val expected = ComponentName(context, AutoClickAccessibilityService::class.java).flattenToString()
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
        }
    }
}
