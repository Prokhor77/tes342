package com.example.autoresponder

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.os.Bundle
import android.view.Display
import android.view.accessibility.AccessibilityNodeInfo
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

class AccessibilityScreenSource(
    private val service: AccessibilityService,
    private val log: BotLogger
) : ScreenSource {

    override suspend fun capture(): Bitmap? = suspendCancellableCoroutine { continuation ->
        service.takeScreenshot(
            Display.DEFAULT_DISPLAY,
            service.mainExecutor,
            object : AccessibilityService.TakeScreenshotCallback {
                override fun onSuccess(result: AccessibilityService.ScreenshotResult) {
                    val buffer = result.hardwareBuffer
                    val hardware = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                    val software = hardware?.copy(Bitmap.Config.ARGB_8888, false)
                    hardware?.recycle()
                    buffer.close()
                    if (continuation.isActive) continuation.resume(software)
                }

                override fun onFailure(errorCode: Int) {
                    log.error("Скриншот не получен, код $errorCode")
                    if (continuation.isActive) continuation.resume(null)
                }
            }
        )
    }
}

class ServiceInputController(private val service: AccessibilityService) : InputController {

    override suspend fun tap(x: Int, y: Int): Boolean = suspendCancellableCoroutine { continuation ->
        val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        val stroke = GestureDescription.StrokeDescription(path, 0, Timing.TAP_DURATION_MS)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val callback = object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(description: GestureDescription?) {
                if (continuation.isActive) continuation.resume(true)
            }

            override fun onCancelled(description: GestureDescription?) {
                if (continuation.isActive) continuation.resume(false)
            }
        }
        if (!service.dispatchGesture(gesture, callback, null) && continuation.isActive) {
            continuation.resume(false)
        }
    }

    override fun setChatText(text: String): Boolean {
        val node = focusedInput() ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    override fun confirmChatText(): Boolean {
        val node = focusedInput() ?: return false
        return node.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
    }

    private fun focusedInput(): AccessibilityNodeInfo? =
        service.rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
}
