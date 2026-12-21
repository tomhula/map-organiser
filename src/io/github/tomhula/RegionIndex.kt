package io.github.tomhula

/** All events grouped by region and then by place, used by the region index template. */
data class RegionIndex(
    val sections: List<RegionSection>,
)

/** A region together with its places. */
data class RegionSection(
    val region: String?,
    val places: List<RegionPlaceEntry>,
)

/** A place together with all events that took place there. */
data class RegionPlaceEntry(
    val place: String?,
    val events: List<NumberedEvent>,
)
