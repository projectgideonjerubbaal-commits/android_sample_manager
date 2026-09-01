package com.samplemanager.model

/**
 * Holds all the active library filter + sort inputs in a single immutable
 * object, so the reactive filtered view can combine just a few flows.
 */
data class FilterState(
    val smartView: SmartView = SmartView.ALL,
    val folder: String? = null,
    val set: String? = null,
    val category: String? = null,
    val type: String = "all",
    val key: String? = null,
    val bpm: BpmRange = BpmRange(0, 300),
    val tags: List<String> = emptyList(),
    val search: String = "",
    val sortOption: SortOption = SortOption.NAME,
    val sortDirection: SortDirection = SortDirection.ASC
)
