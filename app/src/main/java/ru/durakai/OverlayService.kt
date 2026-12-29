package ru.durakai

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import java.util.concurrent.atomic.AtomicBoolean
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.WindowManager
import android.widget.TextView

class OverlayService : Service() {
    companion object {
        const val EXTRA_RESULT_CODE = "projection_result_code"
        const val EXTRA_RESULT_DATA = "projection_result_data"
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "durakai_capture"
    }

    private var wm: WindowManager? = null
    private var bubble: TextView? = null
    private var projection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var imageReader: ImageReader? = null
    private var worker: HandlerThread? = null
    private var framesSeen = 0
    private var scansCompleted = 0
    private var recognizer: CardScreenRecognizer? = null
    private val trumpIndicatorRecognizer = TrumpIndicatorRecognizer()
    private var lastTrumpReading: TrumpIndicatorRecognizer.Reading? = null
    private val recognitionBusy = AtomicBoolean(false)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        showBubble("Durak AI\nЗапуск захвата…")
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Durak AI — захват экрана", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun notification(): Notification {
        val builder = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID)
        else @Suppress("DEPRECATION") Notification.Builder(this)
        return builder.setContentTitle("Durak AI")
            .setContentText("Захват экрана активен на устройстве")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .build()
    }

    private fun showBubble(message: String) {
        // ImageReader callbacks run on a worker thread. All overlay view work
        // must be performed on Android's main thread.
        if (Looper.myLooper() != Looper.getMainLooper()) {
            Handler(Looper.getMainLooper()).post { showBubble(message) }
            return
        }
        if (!android.provider.Settings.canDrawOverlays(this)) return
        if (bubble != null) {
            bubble?.text = message
            return
        }
        bubble = TextView(this).apply {
            text = message
            textSize = 13f
            setTextColor(0xFFF0F1F3.toInt())
            setBackgroundColor(0xEE292D33.toInt())
            setPadding(22, 16, 22, 16)
            setOnClickListener {
                text = if (framesSeen > 0) "Durak AI\nЭкран получен: $framesSeen кадров\nРаспознавание — следующий этап"
                else "Durak AI\nОжидание кадра…"
            }
        }
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 24
            y = 220
        }
        try { wm?.addView(bubble, params) } catch (_: Exception) { bubble = null }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val data = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_RESULT_DATA)
        }
        if (resultCode == 0 || data == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(
                    NOTIFICATION_ID,
                    notification(),
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
                )
            } else startForeground(NOTIFICATION_ID, notification())
            startCapture(resultCode, data)
        } catch (e: Exception) {
            showBubble("Durak AI\nНе удалось начать захват")
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startCapture(resultCode: Int, data: Intent) {
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        projection = manager.getMediaProjection(resultCode, data)
        val metrics = DisplayMetrics()
        val displayManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        @Suppress("DEPRECATION")
        displayManager.defaultDisplay.getRealMetrics(metrics)
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val density = metrics.densityDpi
        worker = HandlerThread("DurakAI-ScreenCapture").also { it.start() }
        val handler = Handler(worker!!.looper)
        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2).apply {
            setOnImageAvailableListener({ reader ->
                val image = reader.acquireLatestImage() ?: return@setOnImageAvailableListener
                try {
                    framesSeen++
                    if (framesSeen == 1) {
                        showBubble("DURAK AI 0.4.2\nЗахват активен • $width×$height\nКадров получено: $framesSeen\nКарты: пока не распознаны")
                    }
                    // Local OCR runs periodically; frames remain in memory and are discarded.
                    if ((framesSeen == 1 || framesSeen % 15 == 0) && recognitionBusy.compareAndSet(false, true)) {
                        try {
                            val plane = image.planes[0]
                            val pixelStride = plane.pixelStride
                            val paddedWidth = plane.rowStride / pixelStride
                            val padded = Bitmap.createBitmap(paddedWidth, height, Bitmap.Config.ARGB_8888)
                            val buffer = plane.buffer
                            buffer.rewind()
                            padded.copyPixelsFromBuffer(buffer)
                            val frame = Bitmap.createBitmap(padded, 0, 0, width, height)
                            if (frame !== padded) padded.recycle()
                            // The trump marker is UI state, not a card in the player's hand.
                            // This first pass only distinguishes red/black ink; exact suit is not guessed.
                            lastTrumpReading = trumpIndicatorRecognizer.analyze(frame)
                            val trumpStatus = when (lastTrumpReading?.colorGroup) {
                                TrumpIndicatorRecognizer.ColorGroup.RED -> "Козырь: красная масть (♥/♦), уточняется"
                                TrumpIndicatorRecognizer.ColorGroup.BLACK -> "Козырь: чёрная масть (♠/♣), уточняется"
                                else -> "Козырь: индикатор не распознан"
                            }
                            try {
                                val scaled = Bitmap.createScaledBitmap(frame, 400, (height * 400f / width).toInt().coerceAtLeast(1), true)
                                try {
                                    val pixels = IntArray(scaled.width * scaled.height)
                                    scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
                                    val hits = CardGlyphs.read(pixels, scaled.width)
                                    val hand = hits.filter { it.y >= scaled.height * .69 }
                                    val middle = hits.filter { it.y < scaled.height * .69 }
                                    val marker = middle.firstOrNull { it.x < 45 && it.y in (scaled.height * .34).toInt()..(scaled.height * .50).toInt() }
                                    val table = middle.filter { it !== marker }
                                    val trump = marker?.let { "Козырь: " + it.card.last() } ?: trumpStatus
                                    fun cards(group: List<CardGlyphs.Hit>) = group.joinToString(" ") { it.card }.ifEmpty { "—" }
                                    showBubble("Рука: " + cards(hand) + "\nСтол: " + cards(table) + "\n" + trump)
                                } finally {
                                    if (scaled !== frame) scaled.recycle()
                                }
                            } finally {
                                frame.recycle()
                                recognitionBusy.set(false)
                            }
                        } catch (_: Exception) {
                            recognitionBusy.set(false)
                        }
                    }
                } finally {
                    image.close()
                }
            }, handler)
        }
        projection?.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                stopCapture()
                stopSelf()
            }
        }, handler)
        virtualDisplay = projection?.createVirtualDisplay(
            "DurakAI-Capture",
            width,
            height,
            density,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface,
            null,
            handler
        )
        showBubble("DURAK AI 0.4.2\nЗахват экрана активен\nКарты: пока не распознаны")
    }

    private fun stopCapture() {
        try { virtualDisplay?.release() } catch (_: Exception) {}
        virtualDisplay = null
        try { imageReader?.setOnImageAvailableListener(null, null); imageReader?.close() } catch (_: Exception) {}
        imageReader = null
        try { projection?.stop() } catch (_: Exception) {}
        projection = null
        worker?.quitSafely()
        worker = null
        try { recognizer?.close() } catch (_: Exception) {}
        recognizer = null
    }

    override fun onDestroy() {
        stopCapture()
        bubble?.let { try { wm?.removeView(it) } catch (_: Exception) {} }
        bubble = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
