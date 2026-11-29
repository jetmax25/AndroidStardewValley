package com.pickledgames.stardewvalleyguide.database

import androidx.room.TypeConverter
import com.pickledgames.stardewvalleyguide.enums.FarmType
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types

class Converters {

    @TypeConverter
    fun farmTypeToString(farmType: FarmType): String {
        return farmType.type
    }

    @TypeConverter
    fun stringToFarmType(value: String): FarmType {
        return when (value) {
            "Standard" -> FarmType.Standard
            "Riverland" -> FarmType.Riverland
            "Forest" -> FarmType.Forest
            "Hilltop" -> FarmType.Hilltop
            "Wilderness" -> FarmType.Wilderness
            "Four Corners" -> FarmType.FourCorners
            "Beach" -> FarmType.Beach
            "Meadowlands" -> FarmType.Meadowlands
            else -> FarmType.Standard
        }
    }

    @TypeConverter
    fun mutableSetToString(mutableSet: MutableSet<String>): String {
        return mutableSet.asSequence().toList().joinToString(",")
    }

    @TypeConverter
    fun stringToMutableSet(value: String): MutableSet<String> {
        return value.split(",").toMutableSet()
    }

    /** `Farm.enabledPacks` as a JSON array, never comma-joined (ASV-006). */
    @TypeConverter
    fun stringListToJson(list: List<String>): String = stringListAdapter.toJson(list)

    /** Anything that is not a JSON array of strings reads as no packs (the vanilla game). */
    @TypeConverter
    fun jsonToStringList(value: String): List<String> =
            runCatching { stringListAdapter.fromJson(value) }.getOrNull() ?: emptyList()

    private companion object {
        val stringListAdapter: JsonAdapter<List<String>> = Moshi.Builder().build()
                .adapter(Types.newParameterizedType(List::class.java, String::class.java))
    }
}
