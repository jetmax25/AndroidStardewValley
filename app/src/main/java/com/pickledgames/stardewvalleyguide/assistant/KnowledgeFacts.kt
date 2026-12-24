package com.pickledgames.stardewvalleyguide.assistant

/**
 * Curated facts that keyword search misses because words like "gold" are everywhere in the corpus: a port of iOS
 * `GuideKnowledgeFacts.swift` at `034ccf35`, texts byte for byte (English only, as iOS).
 */
object GuideKnowledgeFacts {
    fun structuredAnswer(question: String): String? = miningOreAnswer(question)

    fun miningOreAnswer(question: String): String? {
        val q = SwiftText.lowercased(question)
        fun mentions(vararg words: String) = words.any { SwiftText.contains(q, it) }
        if (!mentions("mine", "cave", "floor", "level", "skull cavern", "cavern")) return null
        if (!mentions("ore", "gold", "copper", "iron", "iridium")) return null

        return when {
            mentions("gold") -> GOLD
            mentions("copper") -> COPPER
            mentions("iron") -> IRON
            mentions("iridium") -> IRIDIUM
            else -> null
        }
    }

    private const val GOLD = "Gold ore in the Mines first appears on floors 81-89 (you reach the lava section after floor 80). The best floors to farm gold ore are 101-109, where it spawns in abundance. Use the elevator every 5 floors to reach depth quickly. For iridium, Skull Cavern (unlocked with the Skull Key from floor 120) is the main endgame source, though gold ore can still appear there."
    private const val COPPER = "Copper ore is most common in the Mines on floors 1-39. Floors 31-39 have copper ore and geodes in abundance."
    private const val IRON = "Iron ore appears in the Mines from floor 41 onward. Good iron farming floors include 41-49 and 71-79."
    private const val IRIDIUM = "Iridium ore is primarily found in the Skull Cavern in the Desert (unlock with the Skull Key from Mines floor 120). Iridium node chance increases steadily as you descend, especially from floor 10 to 100."
}
