package io.github.tomhula

import freemarker.template.Configuration
import freemarker.template.TemplateExceptionHandler
import io.github.tomhula.orisclient.Oris
import io.github.tomhula.orisclient.OrisImpl
import io.github.tomhula.orisclient.dto.Event
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.java.Java
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.datetime.LocalDate
import kotlinx.datetime.format
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char
import kotlinx.serialization.json.Json
import qrcode.QRCode
import java.io.File
import java.io.StringWriter
import java.text.Collator
import java.util.Locale
import kotlin.io.encoding.Base64
import kotlin.time.Duration.Companion.seconds


val oris: Oris = OrisImpl()
val freemarkerConfig = Configuration(Configuration.VERSION_2_3_34).apply {
    setClassLoaderForTemplateLoading(object {}::class.java.classLoader, "templates")
    defaultEncoding = "UTF-8"
    templateExceptionHandler = TemplateExceptionHandler.RETHROW_HANDLER
    logTemplateExceptions = false
    wrapUncheckedExceptions = true
}
val dateFormat = LocalDate.Format {
    day(Padding.NONE)
    char('.')
    monthNumber(Padding.NONE)
    char('.')
    year()
}
val nominatimHttpClient = HttpClient(Java) {
    defaultRequest {
        header(HttpHeaders.UserAgent, "https://github.com/tomhula/map-organiser")
    }
    install(ContentNegotiation) {
        json(Json {
            ignoreUnknownKeys = true
            explicitNulls = false
        })
    }
}

/** String used to determine if an address is Prague. */
const val OPENSTREETMAP_PRAGUE_NAME = "Hlavní město Praha"
const val UNKNOWN_PLACE = "~Neznámé místo"
const val UNKNOWN_REGION = "~Neznámá oblast"
const val UNKNOWN_MAP = "~Neznámá mapa"

/** Base URL of the event page on the ORIS web application. */
const val EVENT_PAGE_URL_PREFIX = "https://oris.ceskyorientak.cz/Zavod?id="

/** Attribution required by the OpenStreetMap licence when geocoding via Nominatim. */
const val OPENSTREETMAP_ATTRIBUTION =
    "The tool uses OpenStreetMap data. Map data © OpenStreetMap contributors — available under the Open Database License: https://www.openstreetmap.org/copyright"

// Czech collator for string comparison according to Czech locale rules
val czechCollator: Collator = Collator.getInstance(Locale.of("cs", "CZ"))

fun main(args: Array<String>) = runBlocking {
    println(OPENSTREETMAP_ATTRIBUTION)
    val userRegNum = args.getOrNull(0) ?: throw RuntimeException("User registration number must be provided")
    val eventGridOutputPath = args.getOrNull(1) ?: "event_grid.html"
    val regionIndexOutputPath = args.getOrNull(2) ?: "region_index.html"
    val mapIndexOutputPath = args.getOrNull(3) ?: "map_index.html"

    println("Downloading events of user $userRegNum...")
    val events = getUserEvents(userRegNum)
        // Discipline id 10 = "Cups and ranking" (Žebříčky). Cups and ranking disciplines are not races and do not have a map.
        .filterNot { event -> event.discipline?.id == 10 }
        .sortedBy { event -> event.date }
    val numberedEvents = numberEvents(events)

    generateEventGrid(numberedEvents, eventGridOutputPath)
    generateMapIndex(numberedEvents, mapIndexOutputPath)
    generateRegionIndex(numberedEvents, regionIndexOutputPath)
}

private fun generateEventGrid(numberedEvents: List<NumberedEvent>, outputPath: String)
{
    println("Generating event grid...")
    val gridHtml = renderGrid(numberedEvents)
    gridHtml.saveToFile(outputPath)
    println("Event grid of ${numberedEvents.size} events has been generated to $outputPath")
}

private fun generateMapIndex(numberedEvents: List<NumberedEvent>, outputPath: String)
{
    println("Generating map index...")

    val mapIndex = buildMapIndex(numberedEvents)
    val mapIndexHtml = renderMapIndex(mapIndex)
    mapIndexHtml.saveToFile(outputPath)

    println("Map index of ${mapIndex.entries.size} maps has been generated to $outputPath")
}

private suspend fun generateRegionIndex(numberedEvents: List<NumberedEvent>, outputPath: String)
{
    println("Generating region index...")

    val events = numberedEvents.map { it.event }

    val addressedEvents = numberedEvents.map { numberedEvent ->
        // No running in parallel and with a 1-second delay because of the Nominatim policy:
        // https://operations.osmfoundation.org/policies/nominatim/
        delay(1.seconds)
        AddressedEvent(numberedEvent, numberedEvent.event.getAddress(events)).also {
            println("${it.numberedEvent.number}\n${it.address}")
        }
    }

    val regionIndex = buildRegionIndex(addressedEvents, events)
    val regionIndexHtml = renderRegionIndex(regionIndex)

    File(outputPath).writeText(regionIndexHtml)

    println("Region index of ${regionIndex.sections.size} regions has been generated to $outputPath")
}

private fun buildMapIndex(numberedEvents: List<NumberedEvent>): MapIndex
{
    val entries = numberedEvents
        .groupBy { numberedEvent -> numberedEvent.event.map ?: UNKNOWN_MAP }
        .map { (map, events) ->
            MapIndexEntry(
                map = map,
                events = events.sortedBy { numberedEvent -> numberedEvent.number },
            )
        }
        .sortedBy { entry -> entry.map.let { czechCollator.getCollationKey(it) } }

    return MapIndex(entries)
}

private fun buildRegionIndex(addressedEvents: List<AddressedEvent>, events: List<Event>): RegionIndex
{
    val sections = addressedEvents
        .groupBy { addressedEvent -> addressedEvent.address?.determineRegion() }
        .map { (region, eventsInRegion) ->
            val places = eventsInRegion
                .groupBy { addressedEvent ->
                    addressedEvent.numberedEvent.event.determinePlaceName(addressedEvent.address, events)
                }
                .map { (place, eventsInPlace) ->
                    RegionPlaceEntry(
                        place = place ?: UNKNOWN_PLACE,
                        events = eventsInPlace
                            .map { addressedEvent -> addressedEvent.numberedEvent }
                            .sortedBy { numberedEvent -> numberedEvent.number },
                    )
                }
                .sortedBy { place -> place.place.let { czechCollator.getCollationKey(it) } }

            RegionSection(
                region = region ?: UNKNOWN_REGION,
                places = places,
            )
        }
        .sortedBy { section -> section.region.let { czechCollator.getCollationKey(it) } }

    return RegionIndex(sections)
}

private fun String.saveToFile(path: String) = File(path).writeText(this)

fun Event.eventPageUrl(): String = "$EVENT_PAGE_URL_PREFIX$id"

private fun Event.getParent(events: List<Event>): Event? = events.find { it.id == parentId }

private fun Event.getCoordinates(): Coordinates?
{
    val lat = gPSLat?.toFloatOrNull()
    val lon = gPSLon?.toFloatOrNull()

    if (lat == null || lat == 0f ||
        lon == null || lon == 0f
    )
        return null

    return Coordinates(lat, lon)
}

private fun numberEvents(events: List<Event>): List<NumberedEvent>
{
    return events.mapIndexed { index, event -> NumberedEvent(index + 1, event) }
}

private fun Event.determinePlaceName(address: NominatimPlace.Address?, events: List<Event>): String?
{
    if (place != null)
        return place

    val parentEvent = getParent(events)

    if (parentEvent?.place != null)
        return parentEvent.place

    if (address != null)
    {
        if (address.city == OPENSTREETMAP_PRAGUE_NAME)
            return null

        if (address.village != null)
            return address.village

        if (address.town != null)
            return address.town
    }

    if (parentEvent != null)
        return parentEvent.determinePlaceName(address, events)

    return null
}

/**
 * Returns the first place for the [query].
 */
private suspend fun nominatimSearch(query: String): NominatimPlace?
{
    val response = nominatimHttpClient
        .get("https://nominatim.openstreetmap.org/search") {
            parameter("format", "json")
            parameter("q", query)
            parameter("addressdetails", 1)
            parameter("limit", 1)
        }
        .body<List<NominatimPlace>>()

    return response.firstOrNull()
}

private suspend fun nominatimReverse(coordinates: Coordinates): NominatimPlace
{
    val response = nominatimHttpClient
        .get("https://nominatim.openstreetmap.org/reverse") {
            parameter("format", "json")
            parameter("lat", coordinates.lat)
            parameter("lon", coordinates.lon)
            parameter("addressdetails", 1)
        }
        .body<NominatimPlace>()

    return response
}

private suspend fun Event.getAddress(events: List<Event>): NominatimPlace.Address?
{
    val coordinates = getCoordinates()

    if (coordinates != null)
        return nominatimReverse(coordinates).address

    if (place != null)
    {
        val address = nominatimSearch(place!!)?.address

        if (address != null)
            return address
    }

    val parent = getParent(events)

    if (parent != null)
        return parent.getAddress(events)

    return null
}

/**
 * Returns municipality if available.
 * If municipality is not available and the address is in Prague, city_district is returned.
 */
private fun NominatimPlace.Address.determineRegion(): String?
{
    if (district != null)
        return district.removePrefix("okres ")

    val isPrague = city == OPENSTREETMAP_PRAGUE_NAME

    if (isPrague)
        return city_district?.removePrefix("obvod ")

    return null
}

/** Maximum concurrent HTTP/2 streams to avoid "too many concurrent streams" errors. */
const val MAX_CONCURRENT_STREAMS = 50

private suspend fun getUserEvents(userRegNum: String): List<Event>
{
    val userId =
        oris.getUser(userRegNum)?.id ?: throw RuntimeException("User with registration number $userRegNum not found")

    val userEventEntries = oris.getUserEventEntries(userId)

    val semaphore = Semaphore(MAX_CONCURRENT_STREAMS)

    return coroutineScope {
        userEventEntries.map { userEventEntry ->
            async(Dispatchers.IO) {
                semaphore.acquire()
                try {
                    oris.getEvent(userEventEntry.eventId)
                } finally {
                    semaphore.release()
                }
            }
        }.awaitAll()
    }
}

private fun createEventQrCode(event: Event): ByteArray
{
    return QRCode.ofSquares()
        .withInnerSpacing(0)
        .build(event.eventPageUrl())
        .renderToBytes()
}

private fun renderRegionIndex(regionIndex: RegionIndex): String
{
    return renderTemplate("region_index.ftlh", mapOf("regionIndex" to regionIndex))
}

private fun renderMapIndex(mapIndex: MapIndex): String
{
    return renderTemplate("map_index.ftlh", mapOf("mapIndex" to mapIndex))
}

private fun renderGrid(numberedEvents: List<NumberedEvent>): String
{
    val gridEvents = numberedEvents.map { numberedEvent ->
        val qrCode = createEventQrCode(numberedEvent.event)
        val qrCodeBase64 = Base64.encode(qrCode)
        GridEvent(
            number = numberedEvent.number,
            date = numberedEvent.event.date?.format(dateFormat),
            name = numberedEvent.event.name,
            place = numberedEvent.event.place,
            qrCodeUrl = "data:image/png;base64,$qrCodeBase64",
            map = numberedEvent.event.map,
            eventUrl = numberedEvent.url,
        )
    }

    return renderTemplate("grid.ftlh", mapOf("events" to gridEvents))
}

private fun renderTemplate(templateName: String, dataModel: Map<String, Any>): String
{
    val template = freemarkerConfig.getTemplate(templateName)
    val writer = StringWriter()
    template.process(dataModel, writer)
    val result = writer.toString()
    writer.close()
    return result
}
