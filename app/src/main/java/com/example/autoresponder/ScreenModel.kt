package com.example.autoresponder

data class Box(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val centerX get() = (left + right) / 2
    val centerY get() = (top + bottom) / 2
    val height get() = bottom - top
}

data class OcrWord(val text: String, val box: Box)

data class Region(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    companion object {
        val ALL = Region(0f, 0f, 1f, 1f)
        val TOP = Region(0f, 0f, 1f, 0.4f)
        val BOTTOM = Region(0f, 0.55f, 1f, 1f)
        val BOTTOM_LEFT = Region(0f, 0.55f, 0.75f, 1f)
    }
}

data class ComplaintRow(val key: String, val message: String, val takeButton: OcrWord)

// Результат распознавания одного кадра и поиск элементов интерфейса
class ScreenModel(private val words: List<OcrWord>, val width: Int, val height: Int) {

    val isSpectating: Boolean
        get() = has(UiText.SPECTATE_KICK) && has(UiText.SPECTATE_JAIL) && has(UiText.EXIT_OBSERVE)

    val isTicket: Boolean
        get() = !isSpectating && has(UiText.TICKET_INFO) && has(UiText.TICKET_INFO_SECOND) && has(UiText.SEND)

    val isQueue: Boolean
        get() = !isSpectating && !isTicket && has(UiText.QUEUE_HEADER) && has(UiText.QUEUE_HEADER_SECOND)

    fun has(target: String, region: Region = Region.ALL) = find(target, region) != null

    fun find(target: String, region: Region = Region.ALL): OcrWord? =
        words.firstOrNull { inRegion(it, region) && TextFold.matches(it.text, target) }

    fun complaintRows(): List<ComplaintRow> =
        words.filter { TextFold.matches(it.text, UiText.TAKE) }.mapNotNull { buildRow(it) }

    fun readPlayerId(): String? {
        val anchor = find(UiText.PLAYER_ID_LABEL) ?: return null
        return sameLine(anchor)
            .filter { it.box.left > anchor.box.right }
            .map { it.text.trim() }
            .firstOrNull { PLAYER_ID_REGEX.matches(it) }
    }

    fun readSpectatedId(): String? {
        val anchor = find(UiText.EXIT_OBSERVE) ?: return null
        return sameLine(anchor)
            .mapNotNull { SPECTATE_ID_REGEX.matchEntire(it.text.trim())?.groupValues?.get(1) }
            .firstOrNull()
    }

    fun dumpText(): String = words.joinToString(" ") { it.text }

    private fun buildRow(take: OcrWord): ComplaintRow? {
        val band = words.filter {
            kotlin.math.abs(it.box.centerY - take.box.centerY) <= height * Geometry.ROW_BAND_FRACTION &&
                it.box.right < take.box.left
        }
        val title = band.firstOrNull { TextFold.matches(it.text, UiText.COMPLAINT) } ?: return null
        val message = band
            .filter { it.box.centerY > title.box.centerY + title.box.height / 2 }
            .sortedBy { it.box.left }
            .joinToString(" ") { it.text }
        val number = band.firstNotNullOfOrNull { NUMBER_REGEX.find(it.text)?.value }
        return ComplaintRow(number ?: "y${take.box.centerY}", message, take)
    }

    private fun sameLine(anchor: OcrWord) = words.filter {
        kotlin.math.abs(it.box.centerY - anchor.box.centerY) <= height * Geometry.SAME_LINE_FRACTION
    }

    private fun inRegion(word: OcrWord, region: Region): Boolean {
        val x = word.box.centerX.toFloat() / width
        val y = word.box.centerY.toFloat() / height
        return x in region.left..region.right && y in region.top..region.bottom
    }

    private companion object {
        val NUMBER_REGEX = Regex("\\d{4,}")
        val PLAYER_ID_REGEX = Regex("\\d{1,${Geometry.MAX_PLAYER_ID_DIGITS}}")
        val SPECTATE_ID_REGEX = Regex("\\[?(\\d{1,${Geometry.MAX_PLAYER_ID_DIGITS}})]?")
    }
}
