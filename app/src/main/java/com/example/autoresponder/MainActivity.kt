package com.example.autoresponder

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var config: PrefsBotConfig
    private lateinit var statusView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        config = PrefsBotConfig(this)
        setContentView(buildUi())
    }

    override fun onResume() {
        super.onResume()
        statusView.text = if (BotAccessibilityService.instance != null) {
            "Служба включена. Кнопка БОТ на экране."
        } else {
            "Служба выключена. Включите её в спец. возможностях."
        }
    }

    private fun buildUi(): ScrollView {
        val keywordsField = EditText(this).apply {
            setText(config.keywords.joinToString(","))
            hint = "Ключевые слова через запятую"
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(PADDING, PADDING, PADDING, PADDING)
        }
        statusView = TextView(this)
        column.addView(statusView)
        column.addView(keywordsField)
        column.addView(button("Сохранить слова") { saveKeywords(keywordsField.text.toString()) })
        column.addView(button("Открыть спец. возможности") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        column.addView(button("Указать точку открытия чата") { pickPoint(PointKind.CHAT) })
        column.addView(button("Указать точку возврата в панель (необязательно)") { pickPoint(PointKind.REOPEN) })
        column.addView(button("Сбросить точки") { config.clearPoints(); toast("Точки сброшены") })
        return ScrollView(this).apply { addView(column) }
    }

    private fun saveKeywords(raw: String) {
        config.keywords = raw.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        toast("Сохранено")
    }

    private fun pickPoint(kind: PointKind) {
        val service = BotAccessibilityService.instance ?: return toast("Сначала включите службу")
        service.startPointPicker(kind)
        moveTaskToBack(true)
    }

    private fun button(label: String, onClick: () -> Unit) =
        Button(this).apply {
            text = label
            setOnClickListener { onClick() }
        }

    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    private companion object { const val PADDING = 32 }
}
