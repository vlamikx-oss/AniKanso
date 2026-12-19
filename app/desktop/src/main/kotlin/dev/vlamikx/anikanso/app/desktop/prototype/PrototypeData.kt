// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// PROTOTYPE (wayfinder ticket 13, Design language). Throwaway code on `prototype/13-design-language`, never merged.
// The titles come live from AniList at launch (two requests, ~8 rate-limit units) and are never stored: the repo
// keeps no AniList data (ADR-0070). The Viewer's Library over them is invented here.

package dev.vlamikx.anikanso.app.desktop.prototype

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

enum class MediaType { Anime, Manga }

data class Tag(val name: String, val rank: Int, val spoiler: Boolean)

data class Media(
    val id: Int,
    val type: MediaType,
    val format: String?,
    val status: String?,
    val episodes: Int?,
    val chapters: Int?,
    val volumes: Int?,
    val duration: Int?,
    val season: String?,
    val seasonYear: Int?,
    val source: String?,
    val title: String,
    val english: String?,
    val native: String?,
    val coverMedium: String?,
    val coverLarge: String?,
    val coverXL: String?,
    val color: Color?,
    val banner: String?,
    val averageScore: Int?,
    val meanScore: Int?,
    val popularity: Int,
    val favourites: Int,
    val genres: List<String>,
    val description: String,
    val nextEpisode: Int?,
    /** Epoch seconds. */
    val airingAt: Long?,
    val studio: String?,
    val tags: List<Tag>,
) {
    val total: Int? get() = if (type == MediaType.Anime) episodes else chapters

    /** Episodes aired so far, for an airing anime. */
    val aired: Int? get() = nextEpisode?.let { it - 1 }
}

data class Person(val id: Int, val name: String, val image: String?)
data class CharacterEdge(val character: Person, val role: String, val voiceActor: Person?)
data class StaffEdge(val staff: Person, val role: String)
data class Relation(
    val type: String,
    val id: Int,
    val title: String,
    val format: String?,
    val cover: String?,
    val color: Color?,
)
data class Ranking(val rank: Int, val type: String, val context: String, val allTime: Boolean, val season: String?, val year: Int?)

data class MediaDetails(
    val media: Media,
    val characters: List<CharacterEdge>,
    val staff: List<StaffEdge>,
    val relations: List<Relation>,
    val rankings: List<Ranking>,
    val scoreDistribution: List<Pair<Int, Int>>,
    val statusDistribution: List<Pair<String, Int>>,
    val startDate: String?,
    val endDate: String?,
    val synonyms: List<String>,
    val trailerThumbnail: String?,
)

enum class EntryStatus { Current, Repeating, Planning, Completed, Paused, Dropped }

data class Entry(
    val media: Media,
    val status: EntryStatus,
    val progress: Int,
    val progressVolumes: Int = 0,
    /** On the Viewer's 10-point decimal format; null when unscored. */
    val score: Double? = null,
    /** Epoch seconds. */
    val updatedAt: Long,
    val customLists: List<String> = emptyList(),
) {
    val newCount: Int
        get() = media.aired?.takeIf { media.type == MediaType.Anime }?.let { it - progress }?.coerceAtLeast(0) ?: 0

    val caughtUp: Boolean
        get() {
            val total = media.total
            return when {
                total != null && progress >= total -> true
                media.type == MediaType.Anime && media.aired != null -> progress >= media.aired!!
                else -> false
            }
        }

    /** What +1 may still add: false at the aired count or the total. */
    val canIncrement: Boolean get() = !caughtUp

    val progressFraction: Float?
        get() = (media.total ?: media.aired?.takeIf { it > 0 })?.let { (progress.toFloat() / it).coerceIn(0f, 1f) }
}

class Catalogue(
    val airing: List<Media>,
    val anime: List<Media>,
    val animeTop: List<Media>,
    val manga: List<Media>,
    val mangaTop: List<Media>,
    val heroes: List<MediaDetails>,
) {
    val library: List<Entry> = inventLibrary(this)
    private val byMediaId = library.associateBy { it.media.id }

    fun entry(mediaId: Int): Entry? = byMediaId[mediaId]

    fun details(mediaId: Int): MediaDetails? = heroes.firstOrNull { it.media.id == mediaId }

    val continueEntries: List<Entry>
        get() = library
            .filter { it.status == EntryStatus.Current || it.status == EntryStatus.Repeating }
            .filter { !it.caughtUp }
            .sortedByDescending { it.updatedAt }

    /** Library anime airing today, local time: one item per episode, by air time. */
    val airsToday: List<AirsToday>
        get() {
            val zone = java.time.ZoneId.systemDefault()
            val today = java.time.LocalDate.now(zone)
            val now = nowSeconds()
            return library
                .filter { it.media.type == MediaType.Anime }
                .filter { it.status in setOf(EntryStatus.Current, EntryStatus.Repeating, EntryStatus.Planning) }
                .flatMap { entry ->
                    val next = entry.media.nextEpisode ?: return@flatMap emptyList()
                    val at = entry.media.airingAt ?: return@flatMap emptyList()
                    listOf(next to at, next - 1 to at - WEEK).filter { (episode, time) ->
                        episode > 0 && java.time.Instant.ofEpochSecond(time).atZone(zone).toLocalDate() == today
                    }.map { (episode, time) -> AirsToday(entry, episode, time, aired = time <= now) }
                }
                .sortedWith(compareBy({ it.airingAt }, { it.entry.media.title }))
        }
}

data class AirsToday(val entry: Entry, val episode: Int, val airingAt: Long, val aired: Boolean)

private const val HOUR = 3_600L
private const val DAY = 24 * HOUR
private const val WEEK = 7 * DAY

fun nowSeconds(): Long = System.currentTimeMillis() / 1000

/** The invented Viewer's Library over the live titles: every status, both types, a few "N new" and caught-up rows. */
private fun inventLibrary(c: Catalogue): List<Entry> {
    val now = nowSeconds()
    var hoursAgo = 0L
    fun at(): Long = now - HOUR * (hoursAgo++ * 3 + 1)
    val entries = mutableListOf<Entry>()
    fun add(media: Media?, status: EntryStatus, progress: (Media) -> Int, score: Double? = null, lists: List<String> = emptyList()) {
        if (media == null || entries.any { it.media.id == media.id }) return
        entries += Entry(media, status, progress(media).coerceAtLeast(0), score = score, updatedAt = at(), customLists = lists)
    }
    // Airing anime being watched: some caught up, some behind ("N new").
    val behind = listOf(0, 2, 0, 1, 0, 3, 0, 0, 1)
    c.airing.take(9).forEachIndexed { i, m ->
        add(m, EntryStatus.Current, { (it.aired ?: 1) - behind[i] }, score = listOf(8.5, null, 7.0, 9.0, null, 6.5, 8.0, null, 7.5)[i])
    }
    c.airing.getOrNull(9)?.let { add(it, EntryStatus.Planning, { 0 }) }
    c.airing.getOrNull(10)?.let { add(it, EntryStatus.Planning, { 0 }) }
    // Finished anime.
    add(c.anime.getOrNull(0), EntryStatus.Current, { 17 }, lists = listOf("Rewatch with friends"))
    add(c.anime.getOrNull(5), EntryStatus.Current, { 61 }, score = 9.0)
    add(c.anime.getOrNull(3), EntryStatus.Repeating, { 14 }, score = 9.5, lists = listOf("Rewatch with friends"))
    add(c.anime.getOrNull(1), EntryStatus.Completed, { it.episodes ?: 26 }, score = 8.0)
    add(c.anime.getOrNull(2), EntryStatus.Completed, { it.episodes ?: 24 }, score = 8.5)
    add(c.anime.getOrNull(9), EntryStatus.Completed, { it.episodes ?: 64 }, score = 10.0, lists = listOf("All-time favourites"))
    add(c.anime.getOrNull(10), EntryStatus.Completed, { it.episodes ?: 220 }, score = 7.0)
    add(c.anime.getOrNull(11), EntryStatus.Completed, { it.episodes ?: 1 }, score = 9.0, lists = listOf("All-time favourites"))
    add(c.anime.getOrNull(12), EntryStatus.Paused, { 9 })
    add(c.anime.getOrNull(7), EntryStatus.Dropped, { 5 }, score = 4.5)
    add(c.anime.getOrNull(6), EntryStatus.Planning, { 0 })
    add(c.anime.getOrNull(8), EntryStatus.Planning, { 0 })
    // Manga.
    add(c.manga.getOrNull(3), EntryStatus.Current, { 362 }, score = 10.0, lists = listOf("All-time favourites"))
    add(c.manga.getOrNull(4), EntryStatus.Current, { 1121 }, score = 9.0)
    add(c.manga.getOrNull(12), EntryStatus.Current, { 98 })
    add(c.manga.getOrNull(13), EntryStatus.Current, { 150 }, score = 9.5)
    add(c.manga.getOrNull(8), EntryStatus.Repeating, { 40 }, score = 8.5)
    add(c.manga.getOrNull(0), EntryStatus.Completed, { it.chapters ?: 97 }, score = 9.0)
    add(c.manga.getOrNull(2), EntryStatus.Completed, { it.chapters ?: 271 }, score = 8.0)
    add(c.manga.getOrNull(5), EntryStatus.Planning, { 0 })
    add(c.manga.getOrNull(6), EntryStatus.Planning, { 0 })
    add(c.manga.getOrNull(11), EntryStatus.Paused, { 120 })
    // The third hero is in the Library, completed; the second is not (Media details' "Add to Planning" state).
    c.heroes.getOrNull(2)?.let { add(it.media, EntryStatus.Completed, { m -> m.episodes ?: 24 }, score = 8.5) }
    return entries
}

// --- Loading -----------------------------------------------------------------------------------------------------

private val json = Json { ignoreUnknownKeys = true }

fun loadCatalogue(): Catalogue {
    val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build()
    val catalogue = post(client, resource("catalogue.graphql")).obj("data")!!
    val details = post(client, resource("details.graphql")).obj("data")!!
    fun page(name: String) = catalogue.obj(name)?.arr("media").orEmpty().map { parseMedia(it as JsonObject) }
    return Catalogue(
        airing = page("airing"),
        anime = page("anime"),
        animeTop = page("animeTop"),
        manga = page("manga"),
        mangaTop = page("mangaTop"),
        heroes = listOf("a", "b", "c").mapNotNull { details.obj(it) }.map(::parseDetails),
    )
}

private fun resource(name: String): String =
    Thread.currentThread().contextClassLoader.getResource("prototype/queries/$name")!!.readText()

// --- Round two: the credit pages (wayfinder ticket 24) ---------------------------------------------------------------

data class PersonMedia(val media: Relation, val role: String, val year: Int?, val voiceActor: Person? = null, val character: Person? = null)

data class CharacterPage(
    val person: Person, val native: String?, val alternative: List<String>, val description: String,
    val info: List<Pair<String, String>>, val favourites: Int, val media: List<PersonMedia>,
)

data class StaffPage(
    val person: Person, val native: String?, val description: String, val info: List<Pair<String, String>>,
    val favourites: Int, val media: List<PersonMedia>, val characters: List<PersonMedia>,
)

data class StudioPage(val name: String, val favourites: Int, val media: List<Relation>)

class Credits(val character: CharacterPage?, val staff: StaffPage?, val studio: StudioPage?)

/** One request for a character and its Japanese voice actor from the first hero, and the hero's studio. */
fun loadCredits(c: Catalogue): Credits {
    val hero = c.heroes.first()
    val edge = hero.characters.first { it.voiceActor != null }
    val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build()
    val vars = buildJsonObject {
        put("c", edge.character.id)
        put("s", edge.voiceActor!!.id)
        put("studio", hero.media.studio ?: "")
    }
    val data = post(client, resource("credits.graphql"), vars).obj("data")!!
    fun person(o: JsonObject) = Person(o.int("id")!!, o.obj("name")?.str("userPreferred").orEmpty(), o.obj("image")?.str("large"))
    fun relation(n: JsonObject, type: String = "") = Relation(
        type, n.int("id")!!, n.obj("title")?.str("userPreferred").orEmpty(), n.str("format"),
        n.obj("coverImage")?.str("large"), n.obj("coverImage")?.str("color")?.let(::parseColor),
    )
    val ch = data.obj("character")?.let { o ->
        CharacterPage(
            person = person(o),
            native = o.obj("name")?.str("native"),
            alternative = o.obj("name")?.arr("alternative").orEmpty().mapNotNull { (it as? JsonPrimitive)?.content }.filter { it.isNotBlank() },
            description = o.str("description").orEmpty(),
            info = listOfNotNull(
                o.str("gender")?.let { "Gender" to it }, o.str("age")?.let { "Age" to it },
                fuzzyDate(o.obj("dateOfBirth"))?.let { "Birthday" to it }, o.str("bloodType")?.let { "Blood type" to it },
            ),
            favourites = o.int("favourites") ?: 0,
            media = o.obj("media")?.arr("edges").orEmpty().map { it as JsonObject }.map { e ->
                val n = e.obj("node")!!
                PersonMedia(relation(n), e.str("characterRole").orEmpty(), n.int("seasonYear"), voiceActor = e.arr("voiceActors")?.firstOrNull()?.let { person(it as JsonObject) })
            },
        )
    }
    val st = data.obj("staff")?.let { o ->
        StaffPage(
            person = person(o),
            native = o.obj("name")?.str("native"),
            description = o.str("description").orEmpty(),
            info = listOfNotNull(
                o.arr("primaryOccupations")?.mapNotNull { (it as? JsonPrimitive)?.content }?.takeIf { it.isNotEmpty() }?.let { "Occupations" to it.joinToString() },
                o.str("gender")?.let { "Gender" to it }, fuzzyDate(o.obj("dateOfBirth"))?.let { "Birthday" to it },
                o.str("homeTown")?.let { "Home town" to it },
                o.arr("yearsActive")?.mapNotNull { (it as? JsonPrimitive)?.content }?.takeIf { it.isNotEmpty() }?.let { "Years active" to it.joinToString("–") + (if (it.size == 1) "–" else "") },
            ),
            favourites = o.int("favourites") ?: 0,
            media = o.obj("staffMedia")?.arr("edges").orEmpty().map { it as JsonObject }.map { e ->
                val n = e.obj("node")!!
                PersonMedia(relation(n), e.str("staffRole").orEmpty(), n.int("seasonYear"))
            },
            characters = o.obj("characterMedia")?.arr("edges").orEmpty().map { it as JsonObject }.mapNotNull { e ->
                val n = e.obj("node")!!
                val character = e.arr("characters")?.firstOrNull()?.let { person(it as JsonObject) } ?: return@mapNotNull null
                PersonMedia(relation(n), e.str("characterRole").orEmpty(), null, character = character)
            },
        )
    }
    val studio = data.obj("studio")?.let { o ->
        StudioPage(o.str("name").orEmpty(), o.int("favourites") ?: 0, o.obj("media")?.arr("nodes").orEmpty().map { relation(it as JsonObject) })
    }
    return Credits(ch, st, studio)
}

private fun post(client: HttpClient, query: String, variables: JsonObject? = null): JsonObject {
    val body = buildJsonObject { put("query", query); variables?.let { put("variables", it) } }.toString()
    val request = HttpRequest.newBuilder(URI("https://graphql.anilist.co"))
        .timeout(Duration.ofSeconds(30))
        .header("Content-Type", "application/json")
        .header("Accept", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(body))
        .build()
    val response = client.send(request, HttpResponse.BodyHandlers.ofString())
    check(response.statusCode() == 200) { "AniList answered ${response.statusCode()}: ${response.body().take(300)}" }
    return json.parseToJsonElement(response.body()) as JsonObject
}

private fun parseMedia(o: JsonObject): Media {
    val title = o.obj("title")!!
    val cover = o.obj("coverImage")
    val next = o.obj("nextAiringEpisode")
    return Media(
        id = o.int("id")!!,
        type = if (o.str("type") == "MANGA") MediaType.Manga else MediaType.Anime,
        format = o.str("format"),
        status = o.str("status"),
        episodes = o.int("episodes"),
        chapters = o.int("chapters"),
        volumes = o.int("volumes"),
        duration = o.int("duration"),
        season = o.str("season"),
        seasonYear = o.int("seasonYear"),
        source = o.str("source"),
        title = title.str("userPreferred") ?: title.str("romaji").orEmpty(),
        english = title.str("english"),
        native = title.str("native"),
        coverMedium = cover?.str("medium"),
        coverLarge = cover?.str("large"),
        coverXL = cover?.str("extraLarge"),
        color = cover?.str("color")?.let(::parseColor),
        banner = o.str("bannerImage"),
        averageScore = o.int("averageScore"),
        meanScore = o.int("meanScore"),
        popularity = o.int("popularity") ?: 0,
        favourites = o.int("favourites") ?: 0,
        genres = o.arr("genres").orEmpty().mapNotNull { (it as? JsonPrimitive)?.content },
        description = cleanDescription(o.str("description").orEmpty()),
        nextEpisode = next?.int("episode"),
        airingAt = next?.long("airingAt"),
        studio = o.obj("studios")?.arr("nodes")?.firstOrNull()?.let { (it as JsonObject).str("name") },
        tags = o.arr("tags").orEmpty().map { it as JsonObject }
            .map { Tag(it.str("name")!!, it.int("rank") ?: 0, it.bool("isMediaSpoiler") ?: false) },
    )
}

private fun parseDetails(o: JsonObject): MediaDetails {
    fun person(p: JsonObject?) = p?.let {
        Person(it.int("id")!!, it.obj("name")?.str("userPreferred").orEmpty(), it.obj("image")?.str("large"))
    }
    return MediaDetails(
        media = parseMedia(o),
        characters = o.obj("characters")?.arr("edges").orEmpty().map { it as JsonObject }.map {
            CharacterEdge(
                person(it.obj("node"))!!,
                it.str("role").orEmpty(),
                it.arr("voiceActors")?.firstOrNull()?.let { va -> person(va as JsonObject) },
            )
        },
        staff = o.obj("staff")?.arr("edges").orEmpty().map { it as JsonObject }
            .map { StaffEdge(person(it.obj("node"))!!, it.str("role").orEmpty()) },
        relations = o.obj("relations")?.arr("edges").orEmpty().map { it as JsonObject }.map {
            val node = it.obj("node")!!
            Relation(
                type = it.str("relationType").orEmpty(),
                id = node.int("id")!!,
                title = node.obj("title")?.str("userPreferred").orEmpty(),
                format = node.str("format"),
                cover = node.obj("coverImage")?.str("large"),
                color = node.obj("coverImage")?.str("color")?.let(::parseColor),
            )
        },
        rankings = o.arr("rankings").orEmpty().map { it as JsonObject }.map {
            Ranking(
                it.int("rank")!!, it.str("type").orEmpty(), it.str("context").orEmpty(),
                it.bool("allTime") ?: false, it.str("season"), it.int("year"),
            )
        },
        scoreDistribution = o.obj("stats")?.arr("scoreDistribution").orEmpty().map { it as JsonObject }
            .map { it.int("score")!! to (it.int("amount") ?: 0) },
        statusDistribution = o.obj("stats")?.arr("statusDistribution").orEmpty().map { it as JsonObject }
            .map { it.str("status").orEmpty() to (it.int("amount") ?: 0) },
        startDate = fuzzyDate(o.obj("startDate")),
        endDate = fuzzyDate(o.obj("endDate")),
        synonyms = o.arr("synonyms").orEmpty().mapNotNull { (it as? JsonPrimitive)?.content },
        trailerThumbnail = o.obj("trailer")?.let { t ->
            if (t.str("site") == "youtube") "https://i.ytimg.com/vi/${t.str("id")}/hqdefault.jpg" else t.str("thumbnail")
        },
    )
}

private val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

private fun fuzzyDate(o: JsonObject?): String? {
    val year = o?.int("year") ?: return null
    val month = o.int("month")
    val day = o.int("day")
    return when {
        month == null -> "$year"
        day == null -> "${months[month - 1]} $year"
        else -> "${months[month - 1]} $day, $year"
    }
}

private fun cleanDescription(html: String): String = html
    .replace(Regex("(?i)<br\\s*/?>"), "\n")
    .replace(Regex("<[^>]+>"), "")
    .replace("&amp;", "&").replace("&quot;", "\"").replace("&#039;", "'").replace("&mdash;", "—")
    .replace(Regex("\n{3,}"), "\n\n")
    .trim()

private fun parseColor(hex: String): Color = Color(0xFF000000 or hex.removePrefix("#").toLong(16))

private fun JsonObject.el(k: String): JsonElement? = this[k]?.takeUnless { it is JsonNull }
private fun JsonObject.obj(k: String): JsonObject? = el(k) as? JsonObject
private fun JsonObject.arr(k: String): JsonArray? = el(k) as? JsonArray
private fun JsonObject.str(k: String): String? = (el(k) as? JsonPrimitive)?.content
private fun JsonObject.int(k: String): Int? = (el(k) as? JsonPrimitive)?.content?.toIntOrNull()
private fun JsonObject.long(k: String): Long? = (el(k) as? JsonPrimitive)?.content?.toLongOrNull()
private fun JsonObject.bool(k: String): Boolean? = (el(k) as? JsonPrimitive)?.content?.toBooleanStrictOrNull()
