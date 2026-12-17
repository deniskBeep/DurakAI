package ru.durakai

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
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

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int = 20, stroke: Int = Color.TRANSPARENT): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke)
        }
    }

    private fun label(value: String, size: Float, color: Int, bold: Boolean = false): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            includeFontPadding = true
        }
    }

    private fun sectionCard(title: String, body: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(panel, 22)
            setPadding(dp(18), dp(16), dp(18), dp(16))
            addView(label(title, 16f, textMain, true))
            addView(label(body, 13f, textMuted).apply {
                setPadding(0, dp(7), 0, 0)
                setLineSpacing(dp(2).toFloat(), 1f)
            })
        }
    }

    private fun actionButton(title: String, filled: Boolean, action: () -> Unit): TextView {
        return TextView(this).apply {
            text = title
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(if (filled) Color.rgb(30, 33, 38) else textMain)
            typeface = Typeface.DEFAULT_BOLD
            background = rounded(if (filled) accent else panelSoft, 16, if (filled) Color.TRANSPARENT else Color.rgb(65, 69, 77))
            setPadding(dp(18), dp(16), dp(18), dp(16))
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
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
        content.addView(label("Спокойный интерфейс. Умные подсказки — в следующих обновлениях.", 14f, textMuted).apply {
            setPadding(0, 0, 0, dp(22))
        })

        val status = TextView(this).apply {
            text = "●  ЛОКАЛЬНЫЙ ДВИЖОК ДОБАВЛЕН"
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(205, 211, 220))
            background = rounded(panelSoft, 30)
            setPadding(dp(13), dp(8), dp(13), dp(8))
        }
        content.addView(status)

        val features = sectionCard(
            "Что уже доступно",
            "Плавающая панель и локальный анализатор ходов: атака, отбой и перевод по доступным картам."
        )
        val featureParams = LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(22)
        }
        content.addView(features, featureParams)

        val next = sectionCard(
            "Что появится дальше",
            "Следующий этап — захват экрана с твоего разрешения и распознавание карт. Сейчас карты для анализатора ещё не считываются автоматически."
        )
        val nextParams = LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(12)
        }
        content.addView(next, nextParams)

        val overlayPermission = {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        val permissionButton = actionButton("Разрешить отображение поверх окон", false, overlayPermission)
        content.addView(permissionButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(22) })

        val launchButton = actionButton("Запустить плавающую панель  →", true) {
            if (Settings.canDrawOverlays(this@MainActivity)) {
                startForegroundService(Intent(this@MainActivity, OverlayService::class.java))
            } else {
                overlayPermission()
            }
        }
        content.addView(launchButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })

        content.addView(label("Версия 0.2.0  •  Анализатор ходов работает с распознанными картами", 11f, textMuted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(22), 0, 0)
        })

        val scroll = ScrollView(this).apply {
            setBackgroundColor(bg)
            isFillViewport = true
            addView(content)
        }
        setContentView(scroll)
    }
}
