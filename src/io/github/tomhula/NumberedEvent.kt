package io.github.tomhula

import io.github.tomhula.orisclient.dto.Event

/** An event together with its sequential number in the grid. */
data class NumberedEvent(
    val number: Int,
    val event: Event,
) {
    val url: String get() = event.eventPageUrl()
}

/** An event together with the address resolved from Mapy.com. */
data class AddressedEvent(
    val numberedEvent: NumberedEvent,
    val address: Address?,
)

data class Address(
    val region: String?,
    val place: String?,
)
