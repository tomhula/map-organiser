package io.github.tomhula

import com.github.ajalt.clikt.core.CliktCommand
import com.github.ajalt.clikt.core.main
import com.github.ajalt.clikt.parameters.arguments.argument
import com.github.ajalt.clikt.parameters.options.convert
import com.github.ajalt.clikt.parameters.options.default
import com.github.ajalt.clikt.parameters.options.option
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
import io.ktor.http.parameters
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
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

/** Base URL of the event page on the ORIS web application. */
private const val EVENT_PAGE_URL_PREFIX = "https://oris.ceskyorientak.cz/Zavod?id="

/** Discipline id 10 = "Cups and ranking" (Žebříčky). These are not races and do not have a map. */
private const val CUPS_AND_RANKING_DISCIPLINE_ID = 10

/** Maximum concurrent HTTP/2 streams to avoid "too many concurrent streams" errors. */
private const val MAX_CONCURRENT_STREAMS = 50

private val oris: Oris = OrisImpl()

private val freemarkerConfig = Configuration(Configuration.VERSION_2_3_34).apply {
    setClassLoaderForTemplateLoading(object {}::class.java.classLoader, "templates")
    defaultEncoding = "UTF-8"
    templateExceptionHandler = TemplateExceptionHandler.RETHROW_HANDLER
    logTemplateExceptions = false
    wrapUncheckedExceptions = true
}

private val dateFormat = LocalDate.Format {
    day(Padding.NONE)
    char('.')
    monthNumber(Padding.NONE)
    char('.')
    year()
}

private val mapycomHttpClient by lazy {
    HttpClient(Java) {
        defaultRequest {
            header(HttpHeaders.UserAgent, "https://github.com/tomhula/map-organiser")
            parameters {
                append("lang", "cs")
            }
            header("X-Mapy-Api-Key", System.getenv("MAPYCOM_API_KEY") ?: error("MAPYCOM_API_KEY is not set"))
        }
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                explicitNulls = false
            })
        }
    }
}

/** Czech collator for string comparison according to Czech locale rules. */
private val czechCollator: Collator = Collator.getInstance(Locale.of("cs", "CZ"))

private class MapOrganiserCommand : CliktCommand(name = "map-organiser") {
    private val registrationNumber by argument(
        name = "registration_number",
        help = "Your ORIS registration number",
    )

    private val eventGridOutputPath by option(
        "--event-grid",
        help = "Path to the event grid HTML file",
    ).default("event_grid.html")

    private val regionIndexOutputPath by option(
        "--region-index",
        help = "Path to the region index HTML file",
    ).default("region_index.html")

    private val mapIndexOutputPath by option(
        "--map-index",
        help = "Path to the map index HTML file",
    ).default("map_index.html")

    private val fromDate by option(
        "--from-date",
        help = "Ignore events before this date (YYYY-MM-DD); numbering includes all events",
    ).convert { value ->
        runCatching { LocalDate.parse(value) }.getOrElse {
            fail("Invalid date '$value'. Expected format: YYYY-MM-DD.")
        }
    }

    override fun run() = runBlocking {
        val numberedEvents = loadNumberedEvents(registrationNumber, fromDate)

        generateEventGrid(numberedEvents, eventGridOutputPath)
        generateMapIndex(numberedEvents, mapIndexOutputPath)
        generateRegionIndex(numberedEvents, regionIndexOutputPath)
    }
}

fun main(args: Array<String>) {
    println("Geocoding by Mapy.com — Map data © Seznam.cz a.s. and others (https://api.mapy.com/copyright)")
    MapOrganiserCommand().main(args)
}

private suspend fun loadNumberedEvents(userRegNum: String, fromDate: LocalDate?): List<NumberedEvent> {
    println("Downloading events of user $userRegNum...")

    val numberedEvents = getUserEvents(userRegNum)
        .filterNot { it.discipline?.id == CUPS_AND_RANKING_DISCIPLINE_ID }
        .sortedBy { it.date }
        .mapIndexed { index, event -> NumberedEvent(index + 1, event) }

    return numberedEvents.filter { numberedEvent ->
        val date = numberedEvent.event.date
        val cutoff = fromDate
        cutoff == null || date == null || date >= cutoff
    }
}

private suspend fun getUserEvents(userRegNum: String): List<Event> {
    val userId = oris.getUser(userRegNum)?.id
        ?: throw RuntimeException("User with registration number $userRegNum not found")

    val userEventEntries = oris.getUserEventEntries(userId)
    val semaphore = Semaphore(MAX_CONCURRENT_STREAMS)

    return coroutineScope {
        userEventEntries
            .map { userEventEntry ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        oris.getEvent(userEventEntry.eventId)
                    }
                }
            }
            .awaitAll()
    }
}

private fun generateEventGrid(numberedEvents: List<NumberedEvent>, outputPath: String) {
    println("Generating event grid...")

    renderGrid(numberedEvents).saveToFile(outputPath)

    println("Event grid of ${numberedEvents.size} events has been generated to $outputPath")
}

private fun generateMapIndex(numberedEvents: List<NumberedEvent>, outputPath: String) {
    println("Generating map index...")

    val mapIndex = buildMapIndex(numberedEvents)
    renderMapIndex(mapIndex).saveToFile(outputPath)

    println("Map index of ${mapIndex.entries.size} maps has been generated to $outputPath")
}

private suspend fun generateRegionIndex(numberedEvents: List<NumberedEvent>, outputPath: String) {
    println("Generating region index...")

    val events = numberedEvents.map { it.event }
    val addressedEvents = numberedEvents.map { numberedEvent ->
        AddressedEvent(numberedEvent, numberedEvent.event.resolveAddress(events))
    }

    val regionIndex = buildRegionIndex(addressedEvents)
    renderRegionIndex(regionIndex).saveToFile(outputPath)

    println("Region index of ${regionIndex.sections.size} regions has been generated to $outputPath")
}

private fun buildMapIndex(numberedEvents: List<NumberedEvent>): MapIndex =
    MapIndex(
        entries = numberedEvents
            .groupBy { it.event.map }
            .map { (map, events) ->
                MapIndexEntry(
                    map = map,
                    events = events.sortedBy { it.number },
                )
            }
            .sortedBy { it.map.czechCollationKey() },
    )

private fun buildRegionIndex(addressedEvents: List<AddressedEvent>): RegionIndex =
    RegionIndex(
        sections = addressedEvents
            .groupBy { it.address?.region }
            .map { (region, eventsInRegion) ->
                RegionSection(
                    region = region,
                    places = eventsInRegion
                        .groupBy { it.address?.place }
                        .map { (place, eventsInPlace) ->
                            RegionPlaceEntry(
                                place = place,
                                events = eventsInPlace
                                    .map { it.numberedEvent }
                                    .sortedBy { it.number },
                            )
                        }
                        .sortedBy { it.place.czechCollationKey() },
                )
            }
            .sortedBy { it.region.czechCollationKey() },
    )

private fun String?.czechCollationKey() = czechCollator.getCollationKey(orEmpty())

private fun renderGrid(numberedEvents: List<NumberedEvent>): String {
    val gridEvents = numberedEvents.map { numberedEvent ->
        val event = numberedEvent.event
        val qrCodeBase64 = Base64.encode(createEventQrCode(event))

        GridEvent(
            number = numberedEvent.number,
            date = event.date?.format(dateFormat),
            name = event.name,
            place = event.place,
            qrCodeUrl = "data:image/png;base64,$qrCodeBase64",
            map = event.map,
            eventUrl = numberedEvent.url,
        )
    }

    return renderTemplate("grid.ftlh", mapOf("events" to gridEvents))
}

private fun renderMapIndex(mapIndex: MapIndex): String =
    renderTemplate("map_index.ftlh", mapOf("mapIndex" to mapIndex))

private fun renderRegionIndex(regionIndex: RegionIndex): String =
    renderTemplate("region_index.ftlh", mapOf("regionIndex" to regionIndex))

private fun renderTemplate(templateName: String, dataModel: Map<String, Any>): String =
    StringWriter().use { writer ->
        freemarkerConfig.getTemplate(templateName).process(dataModel, writer)
        writer.toString()
    }

private fun createEventQrCode(event: Event): ByteArray =
    QRCode.ofSquares()
        .withInnerSpacing(0)
        .build(event.eventPageUrl())
        .renderToBytes()

fun Event.eventPageUrl(): String = "$EVENT_PAGE_URL_PREFIX$id"

private fun String.saveToFile(path: String) = File(path).writeText(this)

// --- Address resolution ---

private suspend fun Event.resolveAddress(events: List<Event>): Address? {
    val parent = getParent(events)
    val reverseGeocodeCache = mutableMapOf<Coordinates, MapycomGeoResponse>()

    suspend fun reverseGeocode(event: Event): MapycomGeoResponse? {
        val coordinates = event.getCoordinates() ?: return null
        return reverseGeocodeCache[coordinates]
            ?: reverseGeocode(coordinates).also { reverseGeocodeCache[coordinates] = it }
    }

    // Region: own coordinates -> parent coordinates -> own place -> parent place.
    val region = reverseGeocode(this)?.resolveRegion()
        ?: parent?.let { reverseGeocode(it) }?.resolveRegion()
        ?: place?.let { geocode(it).resolveRegion() }
        ?: parent?.place?.let { geocode(it).resolveRegion() }

    // Place: own place -> own coordinates -> parent coordinates.
    val resolvedPlace = place
        ?: reverseGeocode(this)?.resolvePlace()
        ?: parent?.let { reverseGeocode(it) }?.resolvePlace()

    return if (region != null || resolvedPlace != null) {
        Address(region, resolvedPlace)
    } else {
        null
    }
}

private fun Event.getCoordinates(): Coordinates? {
    val lat = gPSLat?.toFloatOrNull()?.takeIf { it != 0f } ?: return null
    val lon = gPSLon?.toFloatOrNull()?.takeIf { it != 0f } ?: return null

    return Coordinates(lat, lon)
}

private fun Event.getParent(events: List<Event>): Event? = events.find { it.id == parentId }

private suspend fun reverseGeocode(coordinates: Coordinates): MapycomGeoResponse =
    mapycomHttpClient
        .get("https://api.mapy.com/v1/rgeocode") {
            parameter("lat", coordinates.lat)
            parameter("lon", coordinates.lon)
            parameter("limit", 1)
            header(HttpHeaders.Accept, "application/json")
        }
        .body<MapycomGeoResponse>()

private suspend fun geocode(place: String): MapycomGeoResponse =
    mapycomHttpClient
        .get("https://api.mapy.com/v1/geocode") {
            parameter("query", place)
            parameter("limit", 1)
            header(HttpHeaders.Accept, "application/json")
        }
        .body<MapycomGeoResponse>()

private fun MapycomGeoResponse.resolveRegion(): String? {
    val structure = items.firstOrNull()?.regionalStructure ?: return null
    val rawRegion = structure.find { it.type == "regional.region" }?.name ?: return null

    return if (rawRegion == "okres Hlavní město Praha") {
        // Praha X
        structure.findLast { it.type == "regional.municipality_part" }?.name
    } else {
        rawRegion.removePrefix("okres ")
    }
}

private fun MapycomGeoResponse.resolvePlace(): String? =
    items.firstOrNull()
        ?.regionalStructure
        ?.find { it.type == "regional.municipality" }
        ?.name
