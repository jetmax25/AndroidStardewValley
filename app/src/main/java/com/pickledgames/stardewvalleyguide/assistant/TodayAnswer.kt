package com.pickledgames.stardewvalleyguide.assistant

import com.pickledgames.stardewvalleyguide.l10n.tr

/**
 * The "today" answer (birthdays, gifts, to-dos, bundle items, links): a port of iOS `TodayAnswer`
 * (`TodayAnswer.swift` at `034ccf35`). Made on every call, so it follows the language.
 */
object TodayAnswer {
    const val MAX_LINKS = 5
    private const val MAX_BUNDLE_ITEMS = 8
    private const val MAX_TODOS = 5
    private const val MAX_NOT_GIFTED = 6
    private const val MAX_LOVED_GIFTS = 3

    val noFarmAnswer: String
        get() = tr("I need a farm to plan your day. Create a farm in Farm → Farms, or import one from your save, then ask again.")

    fun reply(context: AssistantTodayContext?): AssistantReplyPayload =
        if (context == null) {
            AssistantReplyPayload(noFarmAnswer)
        } else {
            AssistantReplyPayload(text(context), links = links(context))
        }

    internal fun text(context: AssistantTodayContext): String {
        val sections = mutableListOf("${context.farmName}: ${context.dateText}")

        val birthdays = mutableListOf(tr("Birthdays"))
        if (context.birthdays.isEmpty()) {
            birthdays += tr("• No birthdays today.")
        } else {
            for (birthday in context.birthdays) {
                val gifts = birthday.lovedGifts.take(MAX_LOVED_GIFTS).joinToString(", ") { it.name }
                birthdays += if (gifts.isEmpty()) {
                    tr("• %@'s birthday.", birthday.name)
                } else {
                    tr("• %@'s birthday: loves %@.", birthday.name, gifts)
                }
            }
        }
        sections += birthdays.joinToString("\n")

        if (context.notGiftedThisWeek.isNotEmpty()) {
            sections += tr("Gifts\n• Not gifted this week: %@.", listed(context.notGiftedThisWeek, MAX_NOT_GIFTED))
        }

        val todos = mutableListOf(tr("To-dos"))
        if (context.todos.isEmpty()) {
            todos += tr("• No open to-dos.")
        } else {
            for (todo in context.todos.take(MAX_TODOS)) {
                val note = when {
                    todo.isOverdue -> tr(" (overdue)")
                    todo.isDueToday -> tr(" (due today)")
                    else -> ""
                }
                todos += "• ${todo.title}$note"
            }
            if (context.todos.size > MAX_TODOS) todos += tr("• and %@ more", "${context.todos.size - MAX_TODOS}")
        }
        sections += todos.joinToString("\n")

        val bundles = mutableListOf(tr("Bundle items this season"))
        if (context.bundleItems.isEmpty()) {
            bundles += tr("• Nothing in season is still needed.")
        } else {
            for (entry in context.bundleItems.take(MAX_BUNDLE_ITEMS)) bundles += "• ${entry.item.name} (${entry.bundleName})"
            if (context.bundleItems.size > MAX_BUNDLE_ITEMS) {
                bundles += tr("• and %@ more", "${context.bundleItems.size - MAX_BUNDLE_ITEMS}")
            }
        }
        sections += bundles.joinToString("\n")

        return sections.joinToString("\n\n")
    }

    /**
     * Birthday villagers, each one's first loved gift, bundle items, then to-do items; deduplicated and cut to
     * [MAX_LINKS]. When a fish bundle item is in season, the first one keeps a slot.
     */
    internal fun links(context: AssistantTodayContext): List<AssistantLink> {
        val ordered = mutableListOf<AssistantLink>()
        for (birthday in context.birthdays) {
            ordered += AssistantLink("villager:${birthday.name}", birthday.name, AssistantDestinations.villager(birthday.name))
        }
        for (birthday in context.birthdays) birthday.lovedGifts.firstOrNull()?.let { ordered += link(it) }
        ordered += context.bundleItems.map { link(it.item) }
        ordered += context.todos.mapNotNull { it.linkedItem?.let(::link) }

        val kept = ordered.distinctBy { it.id }.take(MAX_LINKS).toMutableList()
        val fish = context.bundleItems.firstOrNull { it.isFish }?.let { link(it.item) }
        if (fish != null && fish !in kept && kept.isNotEmpty()) kept[kept.lastIndex] = fish
        return kept
    }

    private fun link(item: AssistantTodayContext.Item): AssistantLink =
        AssistantLink("item:${item.id}", item.name, AssistantDestinations.item(item.id))

    private fun listed(names: List<String>, max: Int): String {
        val shown = names.take(max).joinToString(", ")
        return if (names.size > max) tr("%@ and %@ more", shown, "${names.size - max}") else shown
    }
}

/**
 * Answers the "today" intent from [todayContext] before [base] sees it; every other question goes to [base] unchanged.
 */
class TodayAwareAssistantEngine(
    private val base: AssistantEngine,
    private val todayContext: suspend () -> AssistantTodayContext?,
) : AssistantEngine {
    override val displayName: String get() = base.displayName

    override suspend fun respond(question: String): AssistantReplyPayload =
        if (TodayIntent.matches(question)) TodayAnswer.reply(todayContext()) else base.respond(question)
}
