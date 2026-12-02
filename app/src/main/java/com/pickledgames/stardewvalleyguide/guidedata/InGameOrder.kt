package com.pickledgames.stardewvalleyguide.guidedata

/**
 * In-game order: ascending [ItemGraph.gameOrder], then the rows with none, A–Z among themselves. Rows sharing a
 * number stay A–Z too. A row with no id at all counts as no number. iOS `Sequence.sortedInGameOrder(id:name:)`
 * (`GuideData/ItemGraph.swift:36`), the one copy every list sorts with (ASV-338).
 */
fun <T> Iterable<T>.sortedInGameOrder(id: (T) -> String?, name: (T) -> String): List<T> =
    map { Triple(id(it)?.let(ItemGraph::gameOrder), name(it), it) }
        .sortedWith { one, two ->
            val a = one.first
            val b = two.first
            when {
                a != null && b != null && a != b -> a.compareTo(b)
                a != null && b == null -> -1
                a == null && b != null -> 1
                else -> one.second.compareTo(two.second)
            }
        }
        .map { it.third }
