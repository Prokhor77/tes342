package com.example.autoresponder

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import java.io.FileNotFoundException

class TesseractOcrEngine(private val context: Context) : OcrEngine {
    private val api = TessBaseAPI()

    init {
        LANGUAGES.split("+").forEach { copyLanguageData(it) }
        check(api.init(context.filesDir.absolutePath, LANGUAGES)) { "Не удалось запустить Tesseract" }
        api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT)
    }

    override fun recognize(bitmap: Bitmap): List<OcrWord> {
        val prepared = toInvertedGray(bitmap)
        api.setImage(prepared)
        api.getUTF8Text()
        val words = readWords()
        api.clear()
        prepared.recycle()
        return words
    }

    override fun close() = api.recycle()

    private fun readWords(): List<OcrWord> {
        val iterator = api.getResultIterator() ?: return emptyList()
        val words = mutableListOf<OcrWord>()
        iterator.begin()
        do {
            val text = iterator.getUTF8Text(LEVEL)?.trim().orEmpty()
            val rect = iterator.getBoundingRect(LEVEL)
            if (text.isNotEmpty()) words += OcrWord(text, Box(rect.left, rect.top, rect.right, rect.bottom))
        } while (iterator.next(LEVEL))
        iterator.delete()
        return words
    }

    // Светлый текст на тёмном фоне распознаётся хуже, поэтому инвертируем
    private fun toInvertedGray(source: Bitmap): Bitmap {
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix(INVERT_GRAY)) }
        Canvas(result).drawBitmap(source, 0f, 0f, paint)
        return result
    }

    private fun copyLanguageData(language: String) {
        val target = File(context.filesDir, "tessdata/$language.traineddata")
        if (target.exists()) return
        target.parentFile?.mkdirs()
        try {
            context.assets.open("tessdata/$language.traineddata").use { input ->
                target.outputStream().use { input.copyTo(it) }
            }
        } catch (e: FileNotFoundException) {
            throw IllegalStateException("В assets/tessdata нет $language.traineddata", e)
        }
    }

    private companion object {
        const val LANGUAGES = "rus+eng"
        const val LEVEL = TessBaseAPI.PageIteratorLevel.RIL_WORD
        val INVERT_GRAY = floatArrayOf(
            -0.299f, -0.587f, -0.114f, 0f, 255f,
            -0.299f, -0.587f, -0.114f, 0f, 255f,
            -0.299f, -0.587f, -0.114f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f
        )
    }
}
