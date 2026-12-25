package com.pickledgames.stardewvalleyguide.enums

enum class FarmType(
        val type: String
) {

    Standard("Standard"),
    Riverland("Riverland"),
    Forest("Forest"),
    Hilltop("Hilltop"),
    Wilderness("Wilderness"),
    FourCorners("Four Corners"),
    Beach("Beach"),
    Meadowlands("Meadowlands");

    override fun toString(): String = type
}
