package com.pickledgames.stardewvalleyguide.assistant

/**
 * "What should I do today?": a port of iOS `TodayIntent` (`TodayAnswer.swift` at `034ccf35`). Whole-word phrases only:
 * "plan my day", "… do today", or "what should I do" not followed by with / about / for / if / to. Matching is English.
 */
object TodayIntent {
    private val EXCLUDED_AFTER_DO = setOf("with", "about", "for", "if", "to")
    private val PLAN = listOf("plan", "my", "day")
    private val DO_TODAY = listOf("do", "today")
    private val WHAT_SHOULD = listOf("what", "should", "i", "do")

    fun matches(question: String): Boolean {
        val words = words(question)
        if (starts(PLAN, words).isNotEmpty() || starts(DO_TODAY, words).isNotEmpty()) return true
        return starts(WHAT_SHOULD, words).any { start ->
            val next = start + WHAT_SHOULD.size
            next >= words.size || words[next] !in EXCLUDED_AFTER_DO
        }
    }

    /** The lower-cased words: runs of letters, marks and numbers (Swift's `CharacterSet.alphanumerics`). */
    internal fun words(question: String): List<String> =
        SwiftText.lowercased(question).split(SEPARATORS).filter { it.isNotEmpty() }

    private val SEPARATORS = Regex("[^\\p{L}\\p{M}\\p{N}]+")

    private fun starts(phrase: List<String>, words: List<String>): List<Int> =
        (0..words.size - phrase.size).filter { words.subList(it, it + phrase.size) == phrase }
}
