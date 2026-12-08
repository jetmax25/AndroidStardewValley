package com.pickledgames.stardewvalleyguide.animals

// ASV-465: the Animals screens' tracker domains and ids, iOS `AnimalRoster.swift:5-61` at `034ccf35`. Every string
// here is persisted in `tracker_progress`: never change one. The three domains are shared (`ProgressScope`: a domain
// missing from its table is shared, as iOS), so every row is the host's (`playerId = ""`).

/** The domains of the Animals screens (iOS `TrackerDomain.animalRoster`, `.animalChores`, `.animals`). */
object AnimalsDomains {
    /**
     * The farm's animals and pets: one text per roster entry under its UUID (a [RosterEntry] as JSON), plus the
     * [AnimalRosterStore.INDEX_ID] text (a JSON array of the ids in the order added). Texts only: never a check-off.
     */
    const val ANIMAL_ROSTER = "animalRoster"

    /**
     * Today's chores: a completion flag per chore ([AnimalChore.id]). Daily: [DailyDomainRegistrations] registers it,
     * so "Next day" clears it (iOS `AppShellCoordinator.swift:148-149`).
     */
    const val ANIMAL_CHORES = "animalChores"

    /** The screens' own texts ([AnimalsKeys]): kept inside, and each product's last-collected day. Next day keeps them. */
    const val ANIMALS = "animals"
}

/** The text ids of [AnimalsDomains.ANIMALS] (iOS `AnimalsKeys`). Persisted: never change them. */
object AnimalsKeys {
    /** The animals are kept inside, so they need feeding whatever the season. */
    const val KEPT_INSIDE = "keptInside"

    /** The text stored for a setting that is on. */
    const val ON = "on"

    /** The prefix of a last-collected day. */
    const val LAST_COLLECTED_PREFIX = "lastCollected."

    /** The text id of the day [itemId] was last collected from entry [entryId]; its text is `FarmDate.absoluteDay`. */
    fun lastCollected(entryId: String, itemId: String): String = "$LAST_COLLECTED_PREFIX$entryId.$itemId"

    /** iOS R12: an id the content pipeline marks `(UNSOURCED)` is designed to change, so it is never stored. */
    fun isPersistable(itemId: String): Boolean = !itemId.contains("UNSOURCED")
}

/** One chore of one roster entry (iOS `AnimalChore`). */
sealed class AnimalChore {
    data object Pet : AnimalChore()
    data object Feed : AnimalChore()
    data class Collect(val itemId: String) : AnimalChore()

    /** The chore's id in [AnimalsDomains.ANIMAL_CHORES]: `<entryId>.pet`, `<entryId>.feed`, `<entryId>.collect.<itemId>`. */
    fun id(entryId: String): String = when (this) {
        Pet -> "$entryId.pet"
        Feed -> "$entryId.feed"
        is Collect -> "$entryId.collect.$itemId"
    }
}
