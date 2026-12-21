package ru.durakai

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * Experimental rank-token pass. This is NOT a complete card recognizer:
 * suit, card boundaries and overlapping hand cards still require CV/model work.
 */
class CardScreenRecognizer {
    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    data class Result(
        val opponentText: String,
        val tableText: String,
        val handText: String,
        val rankCandidates: List<String>
    )

    private val rankTokens = setOf(
        "6", "7", "8", "9", "10",
        "J", "Q", "K", "A",
        "В", "Д", "К", "Т"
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

        val opponent = crop(0.10f, 0.03f, 0.90f, 0.27f)
        val table = crop(0.05f, 0.25f, 0.95f, 0.72f)
        val hand = crop(0.00f, 0.68f, 1.00f, 1.00f)

        val texts = arrayOf("", "", "")
        val ranks = linkedSetOf<String>()
        var completed = 0

        fun normalizeToken(raw: String): String? {
            val token = raw.trim().uppercase()
                .replace(".", "")
                .replace("О", "0")
            return token.takeIf { it in rankTokens }
        }

        fun run(index: Int, image: Bitmap) {
            recognizer.process(InputImage.fromBitmap(image, 0))
                .addOnSuccessListener { result ->
                    texts[index] = result.textBlocks.joinToString(" ") { it.text }
                        .replace("\\s+".toRegex(), " ")
                        .take(100)
                    result.textBlocks.forEach { block ->
                        block.lines.forEach { line ->
                            line.elements.forEach { element ->
                                normalizeToken(element.text)?.let { ranks.add(it) }
                            }
                        }
                    }
                }
                .addOnFailureListener { texts[index] = "" }
                .addOnCompleteListener {
                    image.recycle()
                    completed++
                    if (completed == 3) {
                        callback(Result(texts[0], texts[1], texts[2], ranks.toList()))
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
