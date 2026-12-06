package com.example.autoresponder

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class BotAccessibilityService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val logger = AndroidLogger()
    private lateinit var config: PrefsBotConfig
    private var overlay: ToggleOverlay? = null
    private var ocr: OcrEngine? = null
    private var bot: AutoResponderBot? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        config = PrefsBotConfig(this)
        overlay = ToggleOverlay(this) { toggleBot() }.also {
            it.show()
            it.render(null)
        }
        scope.launch { initBot() }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        bot?.stop()
        overlay?.hide()
        ocr?.close()
        scope.cancel()
        instance = null
        super.onDestroy()
    }

    fun startPointPicker(kind: PointKind) {
        val windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val picker = View(this).apply { setBackgroundColor(Color.argb(60, 255, 0, 0)) }
        picker.setOnTouchListener { view, event -> handlePick(windowManager, view, event, kind) }
        windowManager.addView(picker, pickerParams())
        toast("Нажмите на нужное место на экране игры")
    }

    private fun handlePick(
        windowManager: WindowManager,
        view: View,
        event: MotionEvent,
        kind: PointKind
    ): Boolean {
        if (event.action != MotionEvent.ACTION_UP) return true
        config.savePoint(kind, RelPoint(event.x / view.width, event.y / view.height))
        windowManager.removeView(view)
        toast("Точка сохранена")
        return true
    }

    private fun pickerParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.MATCH_PARENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    ).apply { gravity = Gravity.TOP or Gravity.START }

    private suspend fun initBot() {
        try {
            val engine = withContext(Dispatchers.Default) { TesseractOcrEngine(applicationContext) }
            ocr = engine
            val newBot = AutoResponderBot(
                AccessibilityScreenSource(this, logger), engine,
                ServiceInputController(this), config, logger, scope
            )
            bot = newBot
            scope.launch { newBot.status.collect { overlay?.render(it) } }
        } catch (e: Exception) {
            logger.error("Не удалось запустить OCR", e)
            toast("OCR не запущен: ${e.message}")
        }
    }

    private fun toggleBot() {
        val current = bot ?: return toast("OCR ещё загружается")
        if (current.isRunning) current.stop() else current.start()
    }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    companion object {
        var instance: BotAccessibilityService? = null
            private set
    }
}
