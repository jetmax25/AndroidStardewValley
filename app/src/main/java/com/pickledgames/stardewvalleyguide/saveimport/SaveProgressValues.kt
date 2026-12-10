package com.pickledgames.stardewvalleyguide.saveimport

/**
 * Item ids as the pipeline's `Item` table writes them: qualified, like `(O)145`. iOS `SaveItemID`
 * (`Packages/SaveImport/Sources/SaveImport/SaveProgressValues.swift` at `034ccf35`).
 */
object SaveItemId {
    /**
     * Qualified ids (`(O)145`, `(BC)12`) are kept as they are. Every other non-empty id with no whitespace is an
     * object id written bare and becomes `(O)<id>`: 1.5 writes numbers (`145`), and 1.6 writes bare ids, numbers or
     * words (`Carrot`, `MossSoup`), in `basicShipped`, `recipesCooked` and `museumPieces` (only `fishCaught` is
     * qualified). An empty id, one with whitespace, a negative number (`-1`) or a malformed `(` prefix is null: the
     * collector leaves it out of the field and lists it in [SaveSnapshot.unmappedKeys].
     *
     * Surrounding whitespace is trimmed first. A number is read as Swift's 64-bit `Int` reads it (a leading `+` or `-`
     * is allowed); text that is not a number in that range counts as non-negative, as iOS's `Int(text) ?? 0`.
     */
    fun normalise(raw: String): String? {
        val text = SwiftText.trim(raw)
        if (text.startsWith("(")) {
            val close = text.indexOf(')')
            // At least one character between the brackets and at least one after them.
            if (close <= 1 || close + 1 >= text.length || text.any(SwiftText::isWhitespace)) return null
            return text
        }
        if (text.isEmpty() || (SwiftText.long(text) ?: 0L) < 0L || text.any(SwiftText::isWhitespace)) return null
        return "(O)$text"
    }
}

/** A villager's `Friendship/Status` as the save writes it. iOS `SaveFriendshipStatus`. */
sealed class SaveFriendshipStatus {
    data object Friendly : SaveFriendshipStatus()

    data object Dating : SaveFriendshipStatus()

    data object Engaged : SaveFriendshipStatus()

    data object Married : SaveFriendshipStatus()

    data object Divorced : SaveFriendshipStatus()

    data object Roommate : SaveFriendshipStatus()

    /** Any other text, kept as written (never a throw). */
    data class Other(val raw: String) : SaveFriendshipStatus()

    companion object {
        /** iOS `init(raw:)`: the six statuses the game writes, matched exactly; anything else is [Other]. */
        fun fromRaw(raw: String): SaveFriendshipStatus =
            when (raw) {
                "Friendly" -> Friendly
                "Dating" -> Dating
                "Engaged" -> Engaged
                "Married" -> Married
                "Divorced" -> Divorced
                "Roommate" -> Roommate
                else -> Other(raw)
            }
    }
}

/** One villager's friendship in the save (`player/friendshipData/item`). iOS `SaveFriendship`. */
data class SaveFriendship(
    val points: Int,
    val status: SaveFriendshipStatus,
) {
    /** Hearts shown in game for [points]. */
    val hearts: Int get() = hearts(points)

    companion object {
        /** The most hearts a villager shows (a spouse's maximum). */
        const val MAX_HEARTS = 14

        private const val POINTS_PER_HEART = 250

        /**
         * 250 friendship points per heart (Stardew Valley Wiki, "Friendship"), floored and clamped to 0…14 (14 is a
         * spouse's maximum; negative points show no hearts).
         */
        fun hearts(points: Int): Int = (points / POINTS_PER_HEART).coerceIn(0, MAX_HEARTS)
    }
}

/** One slot of a bundle: the item the bundle asks for, how many, and the minimum quality. iOS `SaveBundleSlot`. */
data class SaveBundleSlot(
    /** Qualified item id; null for a money slot (the save writes id `-1`, quantity = gold). */
    val itemId: String?,
    val quantity: Int,
    val quality: Int,
)

/**
 * A bundle as the save's `bundleData` defines it: key `Room/index`, value
 * `name/reward/id qty quality …/color/requiredCount/…` (slash-separated). iOS `SaveBundleDefinition`.
 */
data class SaveBundleDefinition(
    /** The raw `bundleData` key, like `Pantry/0`. */
    val key: String,
    val room: String,
    val index: Int,
    val name: String,
    val slots: List<SaveBundleSlot>,
    /** The value's fifth field when it is a positive number; otherwise every slot. */
    val requiredCount: Int,
) {
    /** Complete when the number of `true` slot flags reaches [requiredCount]. */
    fun isComplete(flags: List<Boolean>): Boolean = flags.count { it } >= requiredCount

    companion object {
        private const val ITEMS_FIELD = 2
        private const val REQUIRED_COUNT_FIELD = 4
        private const val SLOT_WORDS = 3
        private const val MONEY_ID = "-1"

        /**
         * Parses one `bundleData` entry (iOS `init?(key:value:)`); null when the key has no `/index`, the value has
         * fewer than three fields, or the item list is not whole `id qty quality` triples of readable ids. The item
         * list is split on spaces with empty words dropped, as Swift's `split(separator:)`.
         */
        fun parse(
            key: String,
            value: String,
        ): SaveBundleDefinition? {
            val slash = key.lastIndexOf('/')
            if (slash < 0) return null
            val index = SwiftText.int(key.substring(slash + 1)) ?: return null
            val fields = value.split("/")
            if (fields.size <= ITEMS_FIELD) return null
            val words = fields[ITEMS_FIELD].split(' ').filter { it.isNotEmpty() }
            if (words.isEmpty() || words.size % SLOT_WORDS != 0) return null
            val slots =
                words.chunked(SLOT_WORDS).map { (id, quantityText, qualityText) ->
                    val quantity = SwiftText.int(quantityText) ?: return null
                    val quality = SwiftText.int(qualityText) ?: return null
                    val itemId = if (id == MONEY_ID) null else SaveItemId.normalise(id) ?: return null
                    SaveBundleSlot(itemId = itemId, quantity = quantity, quality = quality)
                }
            val count = fields.getOrNull(REQUIRED_COUNT_FIELD)?.let(SwiftText::int)
            val required = if (count != null && count > 0) count else slots.size
            return SaveBundleDefinition(
                key = key,
                room = key.substring(0, slash),
                index = index,
                name = fields[0],
                slots = slots,
                requiredCount = required,
            )
        }
    }
}
