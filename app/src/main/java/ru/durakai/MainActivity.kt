package ru.durakai

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {
    private val bg = Color.rgb(24, 26, 30)
    private val panel = Color.rgb(34, 37, 42)
    private val panelSoft = Color.rgb(42, 45, 51)
    private val textMain = Color.rgb(238, 239, 241)
    private val textMuted = Color.rgb(157, 162, 170)
    private val accent = Color.rgb(190, 197, 207)
    private val requestCapture = 701
    private var waitingForOverlayPermission = false

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int = 20, stroke: Int = Color.TRANSPARENT): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke)
        }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            includeFontPadding = true
        }

    private fun card(title: String, body: String): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(panel, 22)
            setPadding(dp(18), dp(16), dp(18), dp(16))
            addView(label(title, 16f, textMain, true))
            addView(label(body, 13f, textMuted).apply {
                setPadding(0, dp(7), 0, 0)
                setLineSpacing(dp(2).toFloat(), 1f)
            })
        }

    private fun actionButton(title: String, filled: Boolean, action: () -> Unit): TextView =
        TextView(this).apply {
            text = title
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(if (filled) Color.rgb(30, 33, 38) else textMain)
            typeface = Typeface.DEFAULT_BOLD
            background = rounded(if (filled) accent else panelSoft, 16,
                if (filled) Color.TRANSPARENT else Color.rgb(65, 69, 77))
            setPadding(dp(18), dp(16), dp(18), dp(16))
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }

    private fun requestOverlayThenCapture() {
        if (!Settings.canDrawOverlays(this)) {
            waitingForOverlayPermission = true
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        launchCaptureConsent()
    }

    private fun launchCaptureConsent() {
        waitingForOverlayPermission = false
        val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        @Suppress("DEPRECATION")
        startActivityForResult(manager.createScreenCaptureIntent(), requestCapture)
    }

    override fun onResume() {
        super.onResume()
        if (waitingForOverlayPermission) {
            waitingForOverlayPermission = false
            if (Settings.canDrawOverlays(this)) {
                launchCaptureConsent()
            }
        }
    }

    @Deprecated("Handled for compatibility with the minimum supported Android version")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestCapture && resultCode == RESULT_OK && data != null) {
            val service = Intent(this, OverlayService::class.java).apply {
                putExtra(OverlayService.EXTRA_RESULT_CODE, resultCode)
                putExtra(OverlayService.EXTRA_RESULT_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(service)
            else startService(service)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(28), dp(22), dp(28))
            setBackgroundColor(bg)
        }
        content.addView(label("DURAK AI", 12f, textMuted, true))
        content.addView(label("Твой помощник\nв переводном дураке", 28f, textMain, true).apply {
            setPadding(0, dp(12), 0, dp(8))
            setLineSpacing(dp(1).toFloat(), 1f)
        })
        content.addView(label("Локальная обработка на телефоне. Без платного облачного ИИ.", 14f, textMuted).apply {
            setPadding(0, 0, 0, dp(22))
        })
        val status = TextView(this).apply {
            text = "●  ВЕРСИЯ 0.4.0 • ЗАХВАТ ЭКРАНА"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(205, 211, 220))
            background = rounded(panelSoft, 30)
            setPadding(dp(13), dp(8), dp(13), dp(8))
        }
        content.addView(status)
        content.addView(card(
            "Что уже реализовано",
            "Графитовый интерфейс, плавающая панель и локальный модуль выбора атаки, отбоя и перевода по известным картам."
        ), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(22) })
        content.addView(card(
            "Текущий этап",
            "Подключён захват экрана и первый этап локального OCR: анализ зон соперника, стола и твоей руки. Точное распознавание всех карт ещё проверяется."
        ), LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        content.addView(actionButton("Разрешить отображение поверх окон", false) {
            requestOverlayThenCapture()
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(22) })
        content.addView(actionButton("Разрешить захват экрана и запустить  →", true) {
            requestOverlayThenCapture()
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        content.addView(label(
            "Захват включается только после системного подтверждения. Изображения экрана не сохраняются.",
            11f, textMuted
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, 0)
        })
        content.addView(label("Версия 0.4.0", 11f, textMuted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        })
        setContentView(ScrollView(this).apply {
            setBackgroundColor(bg)
            isFillViewport = true
            addView(content)
        })
    }
}
