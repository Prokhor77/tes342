package com.example.autoresponder

// Совпадение по началу слова: "чин" ловит "чини", но не "машина"
class ComplaintMatcher(keywords: List<String>) {
    private val prefixes = keywords.map { TextFold.fold(it) }.filter { it.isNotBlank() }

    fun matches(text: String): Boolean {
        if (prefixes.isEmpty()) return false
        return tokenize(text).any { token -> prefixes.any { token.startsWith(it) } }
    }

    private fun tokenize(text: String): List<String> =
        TextFold.fold(text.replace('_', ' ')).split(' ').filter { it.isNotEmpty() }
}
