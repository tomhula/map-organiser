package io.github.tomhula

/** All events grouped by map, used by the map index template. */
data class MapIndex(
    val entries: List<MapIndexEntry>,
)

/** A map together with all events that have been run on it. */
data class MapIndexEntry(
    val map: String?,
    val events: List<NumberedEvent>,
)
