package io.github.tomhula

import kotlinx.serialization.Serializable

@Serializable
data class MapycomGeoResponse(
    val items: List<Item>
)

@Serializable
data class Item(
    val name: String,
    val label: String,
    val position: Position,
    val type: String,
    val regionalStructure: List<RegionalStructure>,
)

@Serializable
data class Position(
    val lat: Double,
    val lon: Double
)

@Serializable
data class RegionalStructure(
    val name: String,
    val type: String
)
