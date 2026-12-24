package com.pickledgames.stardewvalleyguide.assistant

import com.squareup.moshi.Json

// The knowledge bundle's shapes (iOS `GuideKnowledge/Models.swift` at `034ccf35`); the JSON keys are iOS's.

data class KnowledgeChunk(
    val id: String,
    val corpus: String,
    @Json(name = "data_type") val dataType: String,
    val title: String,
    @Json(name = "heading_path") val headingPath: List<String>,
    val body: String,
    @Json(name = "source_path") val sourcePath: String,
    @Json(name = "source_url") val sourceUrl: String,
    @Json(name = "entity_slugs") val entitySlugs: List<String>,
) {
    val displayHeading: String get() = headingPath.lastOrNull() ?: title
}

data class AppDestination(
    @Json(name = "outer_tab") val outerTab: String,
    @Json(name = "inner_tab") val innerTab: Int,
    @Json(name = "nav_args") val navArgs: Map<String, String>,
)

data class EntityRoute(
    val slug: String,
    @Json(name = "display_name") val displayName: String,
    val kind: String,
    val destination: AppDestination,
)

data class KnowledgeSearchResult(val chunk: KnowledgeChunk, val score: Double)

internal data class KnowledgeChunksFile(
    @Json(name = "schema_version") val schemaVersion: Int,
    val chunks: List<KnowledgeChunk>,
)

internal data class EntityRoutesFile(
    @Json(name = "schema_version") val schemaVersion: Int,
    val entities: List<EntityRoute>,
)
