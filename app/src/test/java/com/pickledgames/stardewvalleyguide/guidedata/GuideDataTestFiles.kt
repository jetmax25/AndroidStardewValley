package com.pickledgames.stardewvalleyguide.guidedata

import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import java.io.File

/** Locates the committed `guidedata/` assets from a JVM unit test (Gradle runs them in `app/`). */
object GuideDataTestFiles {
    val assetsDir: File by lazy {
        listOf("src/main/assets/guidedata", "app/src/main/assets/guidedata")
            .map(::File)
            .firstOrNull { File(it, GuideData.MANIFEST).isFile }
            ?: error("guidedata assets not found from ${File(".").absolutePath}")
    }

    fun guideData(): GuideData = GuideData(FileGuideDataSource(assetsDir))

    /** `row_counts.json`, written by `tools/sync_ios_content.py` from the iOS files. */
    val expectedRowCounts: Map<String, Int> by lazy {
        val text = GuideDataTestFiles::class.java.getResourceAsStream("/guidedata/row_counts.json")
            ?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: error("test resource guidedata/row_counts.json missing; run tools/sync_ios_content.py")
        val type = Types.newParameterizedType(Map::class.java, String::class.java, Int::class.javaObjectType)
        Moshi.Builder().build().adapter<Map<String, Int>>(type).fromJson(text)!!
    }
}
