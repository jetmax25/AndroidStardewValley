package com.pickledgames.stardewvalleyguide.enums

enum class Season(
        val type: String
) {

    Fall("Fall"),
    Winter("Winter"),
    Spring("Spring"),
    Summer("Summer");

    companion object {
        fun fromString(string: String): Season {
            return when (string) {
                "Fall" -> Fall
                "Winter" -> Winter
                "Spring" -> Spring
                "Summer" -> Summer
                else -> throw Exception("$string is not a valid Season")
            }
        }
    }
}
