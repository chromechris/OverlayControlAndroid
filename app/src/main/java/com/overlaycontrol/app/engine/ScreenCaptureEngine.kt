package com.overlaycontrol.app.engine

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import java.nio.ByteBuffer

/**
 * Wraps Android MediaProjection + VirtualDisplay + ImageReader on a dedicated background thread.
 * Registers MediaProjection.Callback BEFORE createVirtualDisplay() as required on Android 14+.
 */
class ScreenCaptureEngine(
    private val context: Context,
    private val onFrame: (buffer: ByteBuffer, width: Int, height: Int, rowStride: Int, pixelStride: Int) -> Unit,
    private val onStopped: () -> Unit
) {
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var thread: HandlerThread? = null
    private var handler: Handler? = null

    private var lastFrameBytes: ByteArray? = null
    private var lastWidth = 0
    private var lastHeight = 0
    private var lastRowStride = 0
    private var lastPixelStride = 0
    private val frameLock = Any()

    @Volatile
    var isActive: Boolean = false
        private set

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            stop()
            onStopped()
        }
    }

    @SuppressLint("WrongConstant")
    fun start(resultCode: Int, data: Intent): Boolean {
        stop()

        val manager = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val mp = runCatching { manager.getMediaProjection(resultCode, data) }.onFailure {
            Log.e(TAG, "getMediaProjection failed", it)
        }.getOrNull() ?: return false
        projection = mp

        val metrics = ScreenUtils.getRealScreenMetrics(context)
        Log.i(TAG, "Starting capture ${metrics.widthPx}x${metrics.heightPx} @ ${metrics.densityDpi}dpi")
        val t = HandlerThread("OverlayCaptureThread").apply { start() }
        val h = Handler(t.looper)
        thread = t
        handler = h

        // Android 14+ requirement: register callback before createVirtualDisplay
        mp.registerCallback(projectionCallback, h)

        val reader = ImageReader.newInstance(
            metrics.widthPx,
            metrics.heightPx,
            PixelFormat.RGBA_8888,
            2
        )
        imageReader = reader

        reader.setOnImageAvailableListener({ r ->
            var image: Image? = null
            try {
                image = r.acquireLatestImage() ?: return@setOnImageAvailableListener
                val plane = image.planes[0]
                val buf = plane.buffer
                val rowStride = plane.rowStride
                val pixelStride = plane.pixelStride
                val w = image.width
                val hPx = image.height

                // Cache latest raw bytes for on-demand baseline Snapshot even if screen goes static
                synchronized(frameLock) {
                    val isFirst = lastFrameBytes == null
                    val required = buf.remaining()
                    val dest = if (lastFrameBytes?.size == required) lastFrameBytes!! else ByteArray(required)
                    buf.rewind()
                    buf.get(dest)
                    lastFrameBytes = dest
                    lastWidth = w
                    lastHeight = hPx
                    lastRowStride = rowStride
                    lastPixelStride = pixelStride
                    buf.rewind()
                    if (isFirst) {
                        Log.i(TAG, "First frame captured: ${w}x${hPx} rowStride=$rowStride pixelStride=$pixelStride bytes=$required")
                    }
                }

                onFrame(buf, w, hPx, rowStride, pixelStride)
            } catch (t: Throwable) {
                Log.w(TAG, "Frame capture error", t)
            } finally {
                image?.close()
            }
        }, h)

        virtualDisplay = mp.createVirtualDisplay(
            "OverlayControlCapture",
            metrics.widthPx,
            metrics.heightPx,
            metrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            reader.surface,
            null,
            h
        )

        isActive = true
        return true
    }

    /**
     * Reads the most recently captured frame (safe even when the screen is completely static).
     */
    fun withLatestFrame(block: (buffer: ByteBuffer, width: Int, height: Int, rowStride: Int, pixelStride: Int) -> Unit): Boolean {
        synchronized(frameLock) {
            val bytes = lastFrameBytes ?: return false
            val buf = ByteBuffer.wrap(bytes)
            block(buf, lastWidth, lastHeight, lastRowStride, lastPixelStride)
            return true
        }
    }

    fun stop() {
        isActive = false
        try { virtualDisplay?.release() } catch (_: Throwable) {}
        virtualDisplay = null

        try { imageReader?.close() } catch (_: Throwable) {}
        imageReader = null

        try {
            projection?.unregisterCallback(projectionCallback)
            projection?.stop()
        } catch (_: Throwable) {}
        projection = null

        try { thread?.quitSafely() } catch (_: Throwable) {}
        thread = null
        handler = null

        synchronized(frameLock) {
            lastFrameBytes = null
        }
    }

    companion object {
        private const val TAG = "OverlayControl"
    }
}
