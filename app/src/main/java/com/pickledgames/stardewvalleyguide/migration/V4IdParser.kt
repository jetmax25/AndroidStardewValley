package com.pickledgames.stardewvalleyguide.migration

/**
 * Splits one stored v4 checklist column (`Farm.communityCenterItems`, `museumItems` or `fishes`) back into ids.
 *
 * The v4 converter (`database/Converters.kt`) joins a set with "," and splits it on "," on every load, so an id
 * that itself contains a comma (the Vault and Joja bundles' gold items, "The Fisherman, Act I/II") is often stored
 * **fragmented**: after a reload and save its pieces are separate set members, so they may be reordered, and a
 * piece two ids share ("10", "The Fisherman") is kept once. The rule (ASV-008):
 *
 * 1. Greedy, left to right: a run of pieces that spells a whole known comma id is that id; a piece that is a whole
 *    known id is that id.
 * 2. A comma id not found whole is recovered when one of its **unique pieces** (a piece no other known comma id
 *    has) is left over. Every piece of a found comma id is then consumed, shared ones included.
 * 3. Any other piece is returned in [Result.unmapped], never dropped. Empty pieces are dropped: the v4 converter
 *    makes one from a new farm's empty string (`"".split(",")` is `[""]`).
 *
 * @param knownIds every v4 id of one column (the keys of `assets/migration/v4_id_map.json` for that column).
 */
class V4IdParser(knownIds: Collection<String>) {

    data class Result(val ids: Set<String>, val unmapped: List<String>)

    private val singleIds: Set<String> = knownIds.filterNot { ',' in it }.toSet()

    /** Comma ids as their pieces, most pieces first so the longest whole match wins. */
    private val commaIds: List<Pair<String, List<String>>> = knownIds.filter { ',' in it }.distinct()
        .map { it to it.split(",") }
        .sortedWith(compareByDescending<Pair<String, List<String>>> { it.second.size }.thenBy { it.first })

    private val uniquePieces: Map<String, Set<String>> = commaIds.associate { (id, pieces) ->
        val others = commaIds.filter { it.first != id }.flatMap { it.second }.toSet()
        id to pieces.filterNot { it in others }.toSet()
    }

    init {
        for ((id, pieces) in commaIds) {
            require(pieces.none { it in singleIds }) { "a piece of comma id '$id' is itself an id" }
            require(uniquePieces.getValue(id).isNotEmpty()) { "comma id '$id' has no unique piece" }
        }
    }

    fun parse(stored: String): Result {
        if (stored.isBlank()) return Result(emptySet(), emptyList())
        val pieces = stored.split(",")
        val found = LinkedHashSet<String>()
        val leftover = mutableListOf<String>()

        var i = 0
        while (i < pieces.size) {
            val whole = commaIds.firstOrNull { (_, idPieces) ->
                i + idPieces.size <= pieces.size && idPieces.indices.all { pieces[i + it] == idPieces[it] }
            }
            when {
                whole != null -> {
                    found += whole.first
                    i += whole.second.size
                }
                pieces[i] in singleIds -> found += pieces[i++]
                else -> {
                    if (pieces[i].isNotEmpty()) leftover += pieces[i]
                    i++
                }
            }
        }

        val leftoverSet = leftover.toSet()
        for ((id, _) in commaIds) {
            if (id !in found && uniquePieces.getValue(id).any { it in leftoverSet }) found += id
        }
        val explained = commaIds.filter { it.first in found }.flatMap { it.second }.toSet()
        return Result(found, leftover.filterNot { it in explained }.distinct())
    }
}
