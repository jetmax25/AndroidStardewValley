package com.pickledgames.stardewvalleyguide.notes

/**
 * An "Add to to-do" button's link to the farm's to-dos (iOS `TodoLink`, `NotesTodos.swift` at `034ccf35`; SVG-405's
 * `ItemTodoLink` shape, shared by the item page (ASV-430) and the bundle and quest pages (ASV-431)).
 *
 * [isAdded] reads whether an open to-do already links the entity; [add] is the host's call into [TodoStore.add], which
 * decides under its lock and dedupes by link. Adding a to-do is an edit, never a check-off (R21).
 *
 * This constructor is iOS's `init(isAdded:addDue:)` (SVG-414): [addDue] also takes the to-do's due day
 * (`FarmDate.absoluteDay`), e.g. a special order's last day; null adds one with no date. [withoutDueDay] is the
 * shipped two-argument shape.
 */
class TodoLink(
        val isAdded: suspend () -> Boolean,
        private val addDue: suspend (entityId: String, title: String, dueDay: Int?) -> Unit
) {
    /** Adds a to-do titled [title] linked to [entityId], due on [dueDay] when given and the link takes one. */
    suspend fun add(entityId: String, title: String, dueDay: Int? = null) = addDue(entityId, title, dueDay)

    companion object {
        /** The button's words before a tap (one set for every screen). */
        const val ADD_TITLE = "Add to to-do"

        /** The button's words once an open to-do links the entity. */
        const val ADDED_TITLE = "Added"

        /**
         * iOS `init(isAdded:add:)`, SVG-405's shape: an `add` with no due day. A `dueDay` passed to [TodoLink.add] is
         * not forwarded.
         */
        fun withoutDueDay(isAdded: suspend () -> Boolean, add: suspend (entityId: String, title: String) -> Unit) =
                TodoLink(isAdded) { entityId, title, _ -> add(entityId, title) }

        /**
         * The link of [entityId] over [store] (iOS `AppShellCoordinator.todoLink(entityId:)`): added while
         * [TodoStore.openTask] finds an open to-do linked to it; [add] stores one that does not repeat, deduped by the
         * id, with the page's due day when it gives one.
         */
        fun forEntity(store: TodoStore, entityId: String) = TodoLink(
                isAdded = { store.openTask(entityId) != null },
                addDue = { id, title, dueDay -> store.add(title, id, dueDay, TodoRepeat.NONE) }
        )
    }
}
