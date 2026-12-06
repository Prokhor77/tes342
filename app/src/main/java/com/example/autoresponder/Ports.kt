package com.example.autoresponder

import android.graphics.Bitmap
import android.util.Log

interface ScreenSource {
    suspend fun capture(): Bitmap?
}

interface OcrEngine {
    fun recognize(bitmap: Bitmap): List<OcrWord>
    fun close()
}

interface InputController {
    suspend fun tap(x: Int, y: Int): Boolean
    fun setChatText(text: String): Boolean
    fun confirmChatText(): Boolean
}

interface BotLogger {
    fun info(message: String)
    fun error(message: String, error: Throwable? = null)
}

class AndroidLogger : BotLogger {
    override fun info(message: String) { Log.i(TAG, message) }
    override fun error(message: String, error: Throwable?) { Log.e(TAG, message, error) }

    private companion object { const val TAG = "AutoResponder" }
}
