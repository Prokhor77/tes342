package com.example.autoresponder

// Приводит текст OCR к единому виду: латинские двойники букв заменяются кириллицей
object TextFold {
    private val LOOKALIKES = mapOf(
        'a' to 'а', 'c' to 'с', 'e' to 'е', 'o' to 'о', 'p' to 'р', 'x' to 'х',
        'y' to 'у', 'k' to 'к', 'm' to 'м', 't' to 'т', 'h' to 'н', 'b' to 'в',
        '6' to 'б', '3' to 'з', '0' to 'о'
    )

    fun fold(raw: String): String =
        raw.lowercase()
            .filter { it.isLetterOrDigit() || it == ' ' }
            .map { LOOKALIKES[it] ?: it }
            .joinToString("")

    fun matches(word: String, target: String): Boolean {
        val left = fold(word)
        val right = fold(target)
        if (left == right) return true
        if (right.length < Geometry.MIN_FUZZY_LENGTH) return false
        return editDistance(left, right) <= 1
    }

    private fun editDistance(a: String, b: String): Int {
        var previous = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val current = IntArray(b.length + 1)
            current[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + cost)
            }
            previous = current
        }
        return previous[b.length]
    }
}
