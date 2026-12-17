package ru.durakai

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * First local OCR pass for the known portrait table layout.
 * It extracts text from the opponent, table and hand zones; it does not
 * claim a card identity unless rank/suit parsing is added and validated.
 */
class CardScreenRecognizer {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    data class Result(
        val opponentText: String,
        val tableText: String,
        val handText: String
    )

    fun recognize(bitmap: Bitmap, callback: (Result) -> Unit) {
        val w = bitmap.width
        val h = bitmap.height
        fun crop(left: Float, top: Float, right: Float, bottom: Float): Bitmap {
            val x = (w * left).toInt().coerceIn(0, w - 1)
            val y = (h * top).toInt().coerceIn(0, h - 1)
            val rw = (w * right).toInt().coerceIn(x + 1, w) - x
            val rh = (h * bottom).toInt().coerceIn(y + 1, h) - y
            return Bitmap.createBitmap(bitmap, x, y, rw, rh)
        }

        val opponent = crop(0.20f, 0.04f, 0.80f, 0.24f)
        val table = crop(0.12f, 0.28f, 0.88f, 0.70f)
        val hand = crop(0.00f, 0.70f, 1.00f, 0.99f)

        val texts = arrayOf("", "", "")
        var completed = 0
        fun run(index: Int, image: Bitmap) {
            recognizer.process(InputImage.fromBitmap(image, 0))
                .addOnSuccessListener { result ->
                    texts[index] = result.textBlocks.joinToString(" ") { it.text }
                        .replace("\\s+".toRegex(), " ")
                        .take(100)
                }
                .addOnFailureListener { texts[index] = "" }
                .addOnCompleteListener {
                    image.recycle()
                    completed++
                    if (completed == 3) {
                        callback(Result(texts[0], texts[1], texts[2]))
                    }
                }
        }
        run(0, opponent)
        run(1, table)
        run(2, hand)
    }

    fun close() {
        recognizer.close()
    }
}
