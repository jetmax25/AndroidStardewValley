package com.pickledgames.stardewvalleyguide.ui.design

import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph

/**
 * The shared item-sprite lookup for item lists and item pages, iOS host's one `ItemSpriteLookup.sprite(id:name:)`
 * (`AppShellDependencies.swift:51-57`). The lookup to use for an item's sprite by id or name; its callers
 * are `grep -rl "ItemSprite\." app/src/main`, not listed here so the list cannot go stale.
 */
object ItemSprite {
    /**
     * With an item [id], that item's `Items.json` `spriteKey`, or null (a blank, as iOS draws nothing) when the item has
     * none, [graph] has no such item, or [graph] is null (not read yet). Never the name when there is an id: for some
     * items (Coffee Bean, Midnight Carp, ...) the name resolves to another member of the sprite's collision group. With
     * no id (the generic "Fish", a name-only row), the [name] itself.
     */
    fun of(graph: ItemGraph?, id: String?, name: String): String? =
        if (id == null) name else graph?.item(id)?.spriteKey
}
