package com.pickledgames.stardewvalleyguide.saveimport

/**
 * Swift's text rules where Kotlin's differ, for the save import (BACKLOG 14.1.7, ASV-549). iOS reads save text with
 * `Int(_:)`, `trimmingCharacters(in: .whitespacesAndNewlines)` and `Character.isWhitespace`
 * (`Packages/SaveImport/Sources/SaveImport/SaveProgressValues.swift:14, 20`, `SaveFolderReader.swift:78, 109, 136` at
 * `034ccf35`); every `saveimport/` site that reads a number or trims a value goes through here.
 *
 * - Kotlin's `toIntOrNull` / `toLongOrNull` accept any Unicode decimal digit (`Character.digit`: `"١٢"`, `"１２"`);
 *   Swift's `Int(_:)` accepts only an optional `+` or `-` and ASCII digits.
 * - Kotlin's `trim()` / `Char.isWhitespace()` leave U+0085 (NEL) and count U+001C…U+001F; Swift's
 *   `.whitespacesAndNewlines` and `Character.isWhitespace` (Unicode `White_Space`) are the reverse: general categories
 *   Zs, Zl, Zp, U+0009…U+000D and U+0085.
 */
object SwiftText {
    private val SWIFT_INT = Regex("[+-]?[0-9]+")

    /** Swift's `Int(text)`: an optional sign and ASCII digits, in the 64-bit range; anything else is null. */
    fun long(text: String): Long? = if (SWIFT_INT.matches(text)) text.toLongOrNull() else null

    /**
     * [long] inside Kotlin's `Int` range, else null (a value past it was already null under `toIntOrNull`; Swift's
     * `Int` is 64-bit, so a caller that needs the wider range reads [long]).
     */
    fun int(text: String): Int? = long(text)?.takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt()

    /** Swift's `Character.isWhitespace` (Unicode `White_Space`), which equals `.whitespacesAndNewlines` per character. */
    fun isWhitespace(char: Char): Boolean =
        char in '\u0009'..'\u000D' ||
            char == '\u0085' ||
            when (Character.getType(char).toByte()) {
                Character.SPACE_SEPARATOR, Character.LINE_SEPARATOR, Character.PARAGRAPH_SEPARATOR -> true
                else -> false
            }

    /** Swift's `text.trimmingCharacters(in: .whitespacesAndNewlines)`. */
    fun trim(text: String): String = text.trim(::isWhitespace)
}
