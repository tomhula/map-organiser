package io.github.tomhula

/** An event rendered as a single cell in the grid. */
data class GridEvent(
    val number: Int,
    val date: String?,
    val name: String,
    val place: String?,
    val qrCodeUrl: String,
    val map: String?,
    val eventUrl: String,
)