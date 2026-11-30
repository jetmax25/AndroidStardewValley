package com.pickledgames.stardewvalleyguide.guidedata

/**
 * A row of `Synonyms.json`: a query word and what else global search tries when it is typed. iOS `SynonymRow`
 * (`Packages/GuideData/Sources/GuideData/PipelineRows.swift:576-579` at `034ccf35`); the row's `id` is not read.
 */
data class SynonymRow(
    val term: String,
    val expansions: List<String>,
)

/** `Synonyms.json`, with the same envelope checks as every typed table. */
suspend fun GuideData.synonyms(): GuideTable<SynonymRow> = typedTable("Synonyms", SynonymRow::class.java)
