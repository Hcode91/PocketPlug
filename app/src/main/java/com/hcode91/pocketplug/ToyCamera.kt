package com.hcode91.pocketplug

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.media.ImageReader
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log

/**
 * The phone's camera as the lens of a camera toy. Frames come in small (about 320 x 240) and each is
 * cut to a centred square, turned upright for the way the screen is showing and, for the front camera,
 * mirrored like a selfie view. [onFrame] gets OUT x OUT ARGB pixels about [FPS] times a second, on the
 * camera's own thread. [displayDegrees] says how the screen is turned (0, 90, 180, 270).
 */
class ToyCamera(
    private val context: Context,
    private val front: Boolean,
    private val displayDegrees: () -> Int,
    private val onFrame: (IntArray, Int, Int) -> Unit,
) {
    companion object {
        const val OUT = 240
        private const val FPS = 15
        private const val TAG = "ToyCamera"
    }

    private var thread: HandlerThread? = null
    private var handler: Handler? = null
    private var device: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var reader: ImageReader? = null
    private var sensorDegrees = 90
    private var lastMs = 0L
    private val out = IntArray(OUT * OUT)
    @Volatile private var running = false

    /** The camera can't be opened without the permission; returns false if there's no camera to use. */
    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (running) return true
        val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val want = if (front) CameraCharacteristics.LENS_FACING_FRONT else CameraCharacteristics.LENS_FACING_BACK
        val ids = try { cm.cameraIdList.toList() } catch (e: Exception) { emptyList() }
        val id = ids.firstOrNull { cm.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == want }
            ?: ids.firstOrNull() ?: return false
        val ch = cm.getCameraCharacteristics(id)
        sensorDegrees = ch.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
        val sizes = ch.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)?.getOutputSizes(ImageFormat.YUV_420_888)
        // the smallest size that still covers the toy's sensor
        val size = sizes?.filter { minOf(it.width, it.height) >= OUT }?.minByOrNull { it.width * it.height }
            ?: sizes?.maxByOrNull { it.width * it.height } ?: return false
        val t = HandlerThread("ToyCamera").also { it.start() }
        thread = t
        val h = Handler(t.looper)
        handler = h
        val r = ImageReader.newInstance(size.width, size.height, ImageFormat.YUV_420_888, 2)
        reader = r
        r.setOnImageAvailableListener({ rd ->
            val img = try { rd.acquireLatestImage() } catch (e: Exception) { null } ?: return@setOnImageAvailableListener
            try {
                val now = SystemClock.uptimeMillis()
                if (running && now - lastMs >= 1000L / FPS) { lastMs = now; convert(img); onFrame(out, OUT, OUT) }
            } catch (e: Exception) {
                Log.w(TAG, "frame", e)
            } finally { img.close() }
        }, h)
        running = true
        try {
            cm.openCamera(id, object : CameraDevice.StateCallback() {
                override fun onOpened(d: CameraDevice) {
                    if (!running) { d.close(); return }
                    device = d
                    try {
                        @Suppress("DEPRECATION")
                        d.createCaptureSession(listOf(r.surface), object : CameraCaptureSession.StateCallback() {
                            override fun onConfigured(s: CameraCaptureSession) {
                                if (!running) { s.close(); return }
                                session = s
                                try {
                                    val req = d.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                        addTarget(r.surface)
                                        set(CaptureRequest.CONTROL_MODE, CaptureRequest.CONTROL_MODE_AUTO)
                                        set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                                    }
                                    s.setRepeatingRequest(req.build(), null, h)
                                } catch (e: Exception) { Log.w(TAG, "request", e) }
                            }
                            override fun onConfigureFailed(s: CameraCaptureSession) { Log.w(TAG, "configure failed") }
                        }, h)
                    } catch (e: Exception) { Log.w(TAG, "session", e) }
                }
                override fun onDisconnected(d: CameraDevice) { d.close(); if (device === d) device = null }
                override fun onError(d: CameraDevice, error: Int) { Log.w(TAG, "camera error $error"); d.close(); if (device === d) device = null }
            }, h)
        } catch (e: Exception) {
            Log.w(TAG, "open", e); stop(); return false
        }
        return true
    }

    fun stop() {
        running = false
        try { session?.close() } catch (_: Exception) {}
        try { device?.close() } catch (_: Exception) {}
        try { reader?.close() } catch (_: Exception) {}
        session = null; device = null; reader = null
        // let a frame already being handed over finish before the emulator can go away
        thread?.let { it.quitSafely(); if (Thread.currentThread() !== it) runCatching { it.join(500) } }
        thread = null; handler = null
    }

    /** YUV 4:2:0 to an upright, centred OUT x OUT square of ARGB. */
    private fun convert(img: android.media.Image) {
        val w = img.width; val h = img.height
        val py = img.planes[0]; val pu = img.planes[1]; val pv = img.planes[2]
        val yb = py.buffer; val ub = pu.buffer; val vb = pv.buffer
        val yRow = py.rowStride; val yPix = py.pixelStride
        val uRow = pu.rowStride; val uPix = pu.pixelStride
        val vRow = pv.rowStride; val vPix = pv.pixelStride
        // how far the sensor's picture must turn (clockwise) to stand upright on the screen
        val disp = displayDegrees()
        val rot = if (front) (sensorDegrees + disp) % 360 else (sensorDegrees - disp + 360) % 360
        val side = minOf(w, h)
        val x0 = (w - side) / 2; val y0 = (h - side) / 2
        val last = side - 1
        for (oy in 0 until OUT) {
            val v0 = oy * side / OUT
            for (ox in 0 until OUT) {
                // the selfie camera is shown mirrored, the way people expect to see themselves
                val u0 = (if (front) OUT - 1 - ox else ox) * side / OUT
                // (u0, v0) on the upright square back to the sensor's square
                val sx: Int; val sy: Int
                when (rot) {
                    90 -> { sx = v0; sy = last - u0 }
                    180 -> { sx = last - u0; sy = last - v0 }
                    270 -> { sx = last - v0; sy = u0 }
                    else -> { sx = u0; sy = v0 }
                }
                val x = x0 + sx; val y = y0 + sy
                val yy = (yb.get(y * yRow + x * yPix).toInt() and 0xff) - 16
                val cx = x shr 1; val cy = y shr 1
                val u = (ub.get(cy * uRow + cx * uPix).toInt() and 0xff) - 128
                val v = (vb.get(cy * vRow + cx * vPix).toInt() and 0xff) - 128
                val c = 1192 * maxOf(yy, 0)
                val r = ((c + 1634 * v) shr 10).coerceIn(0, 255)
                val g = ((c - 833 * v - 400 * u) shr 10).coerceIn(0, 255)
                val b = ((c + 2066 * u) shr 10).coerceIn(0, 255)
                out[oy * OUT + ox] = (0xff shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
    }
}
