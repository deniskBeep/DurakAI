package ru.durakai

import android.graphics.Bitmap
import ru.durakai.engine.Suit

/**
 * Reads the visible trump-indicator card as UI, never as a card in the player's hand.
 *
 * Current pass intentionally detects only red-vs-black ink. Red cannot distinguish
 * hearts from diamonds, and black cannot distinguish spades from clubs. Therefore
 * exactSuit stays null until a validated pip-shape classifier is available.
 */
class TrumpIndicatorRecognizer(
    private val roi: Roi = Roi(
        left = 0.0f,
        top = 0.42f,
        right = 0.16f,
        bottom = 0.68f
    )
) {
    data class Roi(
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float
    )

    enum class ColorGroup { RED, BLACK, UNKNOWN }

    data class Reading(
        val colorGroup: ColorGroup,
        val exactSuit: Suit?,
        val confidence: Float,
        val redPixels: Int,
        val blackPixels: Int,
        val note: String
    )

    fun analyze(frame: Bitmap): Reading {
        val left = (frame.width * roi.left).toInt().coerceIn(0, frame.width - 1)
        val top = (frame.height * roi.top).toInt().coerceIn(0, frame.height - 1)
        val right = (frame.width * roi.right).toInt().coerceIn(left + 1, frame.width)
        val bottom = (frame.height * roi.bottom).toInt().coerceIn(top + 1, frame.height)

        var red = 0
        var black = 0
        var sampled = 0
        val stepX = maxOf(1, (right - left) / 100)
        val stepY = maxOf(1, (bottom - top) / 100)

        for (y in top until bottom step stepY) {
            for (x in left until right step stepX) {
                val color = frame.getPixel(x, y)
                val r = android.graphics.Color.red(color)
                val g = android.graphics.Color.green(color)
                val b = android.graphics.Color.blue(color)
                sampled++

                // Ignore the blue table and white card background.
                val isRedInk = r > 125 && r > g * 1.35 && r > b * 1.25
                val isBlackInk = r < 75 && g < 75 && b < 75
                if (isRedInk) red++
                if (isBlackInk) black++
            }
        }

        val ink = red + black
        if (sampled == 0 || ink < 8) {
            return Reading(ColorGroup.UNKNOWN, null, 0f, red, black,
                "Индикатор козыря не найден в заданной области.")
        }

        val redShare = red.toFloat() / ink
        val group = when {
            redShare >= 0.78f -> ColorGroup.RED
            redShare <= 0.22f -> ColorGroup.BLACK
            else -> ColorGroup.UNKNOWN
        }
        val confidence = when (group) {
            ColorGroup.RED -> redShare
            ColorGroup.BLACK -> 1f - redShare
            ColorGroup.UNKNOWN -> 0f
        }
        val note = when (group) {
            ColorGroup.RED -> "Красная масть: червы или бубны. Точная масть пока не определена."
            ColorGroup.BLACK -> "Чёрная масть: пики или трефы. Точная масть пока не определена."
            ColorGroup.UNKNOWN -> "Недостаточно чистых пикселей для определения цвета козыря."
        }
        return Reading(group, null, confidence, red, black, note)
    }
}
