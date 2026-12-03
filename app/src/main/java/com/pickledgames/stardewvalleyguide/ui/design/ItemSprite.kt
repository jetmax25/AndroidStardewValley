package com.pickledgames.stardewvalleyguide.ui.design

import com.pickledgames.stardewvalleyguide.guidedata.ItemGraph

/**
 * The one item-sprite lookup the item lists share (iOS host's `ItemSpriteLookup.sprite(id:name:)`,
 * `AppShellDependencies.swift:51-57`): Cooking, Community Center and Gifts delegate to it.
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
