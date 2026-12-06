package com.example.autoresponder

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.TextView

// Плавающая кнопка ВКЛ/ВЫКЛ, перетаскивается пальцем
class ToggleOverlay(
    private val service: AccessibilityService,
    private val onToggle: () -> Unit
) {
    private val windowManager = service.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val touchSlop = ViewConfiguration.get(service).scaledTouchSlop
    private val label = TextView(service)
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        x = START_X
        y = START_Y
    }

    init {
        label.setTextColor(Color.WHITE)
        label.textSize = TEXT_SIZE_SP
        label.setPadding(PADDING, PADDING / 2, PADDING, PADDING / 2)
        label.setOnTouchListener(DragTouchListener())
    }

    fun show() = windowManager.addView(label, params)

    fun hide() = runCatching { windowManager.removeView(label) }

    // status == null означает, что OCR ещё загружается
    fun render(status: BotStatus?) {
        val (text, color) = when {
            status == null -> "БОТ: ЗАГРУЗКА" to COLOR_LOADING
            status.running -> "БОТ: ВКЛ · ${status.phase}" to COLOR_ON
            else -> "БОТ: ВЫКЛ" to COLOR_OFF
        }
        label.text = text
        label.background = GradientDrawable().apply {
            setColor(color)
            cornerRadius = CORNER_RADIUS
        }
    }

    private inner class DragTouchListener : android.view.View.OnTouchListener {
        private var startX = 0f
        private var startY = 0f
        private var originX = 0
        private var originY = 0
        private var dragged = false

        override fun onTouch(view: android.view.View, event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = event.rawX; startY = event.rawY
                    originX = params.x; originY = params.y
                    dragged = false
                }
                MotionEvent.ACTION_MOVE -> move(event)
                MotionEvent.ACTION_UP -> if (!dragged) onToggle()
            }
            return true
        }

        private fun move(event: MotionEvent) {
            val dx = event.rawX - startX
            val dy = event.rawY - startY
            if (!dragged && kotlin.math.hypot(dx, dy) < touchSlop) return
            dragged = true
            params.x = originX + dx.toInt()
            params.y = originY + dy.toInt()
            windowManager.updateViewLayout(label, params)
        }
    }

    private companion object {
        const val START_X = 0
        const val START_Y = 300
        const val PADDING = 24
        const val TEXT_SIZE_SP = 12f
        const val CORNER_RADIUS = 24f
        val COLOR_ON = Color.argb(220, 30, 140, 60)
        val COLOR_OFF = Color.argb(220, 90, 90, 90)
        val COLOR_LOADING = Color.argb(220, 160, 110, 20)
    }
}
