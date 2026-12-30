// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.annotations.ApolloExperimental
import com.apollographql.apollo.testing.QueueTestNetworkTransport
import com.apollographql.apollo.testing.enqueueTestNetworkError
import com.apollographql.apollo.testing.enqueueTestResponse
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.network.graphql.animethemes.type.ResourceSite
import dev.vlamikx.anikanso.core.network.graphql.animethemes.type.ThemeType
import dev.vlamikx.anikanso.feature.media.data.graphql.animethemes.ThemeSongsQuery
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** What the Feature makes of AnimeThemes.moe's answers, one table for each rule (ADR-0079). */
// Apollo's test transport is experimental. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ApolloExperimental::class)
class ThemeSongMappersTest {

    private val aniList = ApolloClient.Builder().networkTransport(QueueTestNetworkTransport()).build()
    private val client = ApolloClient.Builder().networkTransport(QueueTestNetworkTransport()).build()
    private val remote = ApolloMediaRemoteDataSource(aniList, client)

    @Test
    fun givesEverythingThatThePageAndTheDatabaseKeep() = runTest {
        val theme = theme(
            ThemeType.OP,
            sequence = 1,
            title = "Tank!",
            staff = listOf(staff("The Seatbelts", character = "Spike")),
            entries = listOf(entry(episodes = "1-25", spoiler = true, nsfw = true, tags = listOf("BD"))),
        )

        val song = StoredThemeSong(
            slug = "OP1",
            title = "Tank!",
            performers = listOf(StoredPerformer("The Seatbelts", `as` = "Spike")),
            entries = listOf(StoredThemeEntry(version = 1, episodes = "1-25", isSpoiler = true, isNsfw = true)),
            url = "$SITE/OP1-BD",
        )
        assertEquals(StoredThemeSongs(listOf(song)), songsOf(anime(theme)))
    }

    @Test
    fun keepsEveryAnimeWithTheIdOnAniListInTheAnswersOrder() = runTest {
        fun titled(title: String) = theme(ThemeType.OP, 1, title)
        val shown = songsOf(
            anime(titled("another id"), ids = listOf(ResourceSite.ANILIST to 2)),
            anime(titled("another site"), ids = listOf(ResourceSite.MAL to ID)),
            anime(titled("without an id"), ids = listOf(ResourceSite.ANILIST to null)),
            anime(titled("first"), ids = listOf(ResourceSite.MAL to 9, ResourceSite.ANILIST to ID)),
            anime(titled("second")),
        )

        assertEquals(listOf<String?>("first", "second"), shown.songs.map { it.title })
    }

    @Test
    fun openingsComeBeforeEndingsEachByNumberAndInsertSongsNever() = runTest {
        val shown = songsOf(
            anime(
                theme(ThemeType.ED, 2, "ED2"),
                theme(ThemeType.IN, 1, "IN1"),
                theme(ThemeType.OP, 2, "OP2"),
                // The only one has no number, and reads as the first.
                theme(ThemeType.OP, null, "OP"),
                theme(ThemeType.ED, 1, "ED1"),
                theme(ThemeType.UNKNOWN__, 1, "??"),
            ),
        )

        assertEquals(listOf<String?>("OP", "OP2", "ED1", "ED2"), shown.songs.map { it.title })
    }

    @Test
    fun aSongThatIsThereTwiceCountsOnce() = runTest {
        val shown = songsOf(
            anime(
                theme(ThemeType.OP, 1, "We Are!"),
                theme(ThemeType.OP, 1, "We Are!", slug = "OP1-EN"),
                theme(ThemeType.OP, 1, "Another", slug = "OP1-TV"),
                theme(ThemeType.OP, 7, "We Are!"),
                theme(ThemeType.ED, 1, "We Are!"),
            ),
            anime(theme(ThemeType.OP, null, "We Are!")),
        )

        assertEquals(listOf("OP1", "OP1-TV", "OP7", "ED1"), shown.songs.map { it.slug })
    }

    @Test
    fun theTitleIsTheRomajiOneElseTheNativeOne() = runTest {
        val titles = listOf(
            ThemeSongsQuery.Title("Guren", "紅蓮") to "Guren",
            ThemeSongsQuery.Title(null, "紅蓮") to "紅蓮",
            ThemeSongsQuery.Title("", "紅蓮") to "紅蓮",
            ThemeSongsQuery.Title(null, null) to null,
        )
        for ((title, expected) in titles) {
            val theme = theme(ThemeType.OP, 1, null).copy(song = ThemeSongsQuery.Song(title, emptyList()))
            assertEquals(expected, songsOf(anime(theme)).songs.single().title)
        }
        val unknown = theme(ThemeType.OP, 1, null).copy(song = null)
        assertEquals(listOf<String?>(null), songsOf(anime(unknown)).songs.map { it.title })
    }

    @Test
    fun onlyWhoPerformsItIsNamedAndOnce() = runTest {
        val staff = listOf(
            staff("Writer", role = "Lyrics"),
            staff("Yui", character = "Mia"),
            staff("Ken"),
            staff("Yui", character = "Tom"),
        )

        val song = songsOf(anime(theme(ThemeType.OP, 1, "Song", staff = staff))).songs.single()

        assertEquals(listOf(StoredPerformer("Yui", "Mia"), StoredPerformer("Ken")), song.performers)
    }

    @Test
    fun theLinkIsThePageOfTheFirstVideoAsTheSiteNamesIt() = runTest {
        val table = listOf(
            listOf(entry(tags = listOf("NCBD1080", "BD"))) to "$SITE/OP1-NCBD1080",
            // Many videos have no tags, and then there is no dash either.
            listOf(entry(tags = listOf(""))) to "$SITE/OP1",
            listOf(entry(tags = emptyList()), entry(version = 2, tags = listOf("BD"))) to "$SITE/OP1v2-BD",
            listOf(entry(version = 2, tags = listOf(""))) to "$SITE/OP1v2",
            // The page of the song alone doesn't exist.
            listOf(entry(tags = emptyList())) to SITE,
            emptyList<ThemeSongsQuery.Entry>() to SITE,
        )
        for ((entries, url) in table) {
            assertEquals(url, songsOf(anime(theme(ThemeType.OP, 1, "Song", entries = entries))).songs.single().url)
        }
    }

    @Test
    fun anAnimeThatNobodyKnowsHasNone() = runTest {
        assertEquals(StoredThemeSongs(), songsOf())
    }

    @Test
    fun failsWithAnAppError() = runTest {
        client.enqueueTestNetworkError()

        assertIs<AppError.Network>(remote.themeSongs(ID).exceptionOrNull())
    }

    private suspend fun songsOf(vararg anime: ThemeSongsQuery.FilterAnimeByExternalSite): StoredThemeSongs {
        client.enqueueTestResponse(ThemeSongsQuery(ID), ThemeSongsQuery.Data(anime.toList()))
        return remote.themeSongs(ID).getOrThrow()
    }

    private fun anime(
        vararg themes: ThemeSongsQuery.Theme,
        ids: List<Pair<ResourceSite, Int?>> = listOf(ResourceSite.ANILIST to ID),
    ) = ThemeSongsQuery.FilterAnimeByExternalSite(
        siteUrl = SITE,
        resourcesV2 = ids.map { (site, id) -> ThemeSongsQuery.ResourcesV2(site, id) },
        themes = themes.toList(),
    )

    private fun theme(
        type: ThemeType,
        sequence: Int?,
        title: String?,
        slug: String = "$type${sequence ?: 1}",
        staff: List<ThemeSongsQuery.Staff> = emptyList(),
        entries: List<ThemeSongsQuery.Entry> = emptyList(),
    ) = ThemeSongsQuery.Theme(
        type = type,
        sequence = sequence,
        slug = slug,
        song = ThemeSongsQuery.Song(ThemeSongsQuery.Title(title, native = null), staff),
        entries = entries,
    )

    private fun staff(name: String, role: String = "Performance", character: String? = null) =
        ThemeSongsQuery.Staff(role, character, ThemeSongsQuery.Artist(ThemeSongsQuery.Name(name)))

    private fun entry(
        version: Int = 1,
        episodes: String? = null,
        spoiler: Boolean = false,
        nsfw: Boolean = false,
        tags: List<String>,
    ) = ThemeSongsQuery.Entry(
        version,
        episodes,
        spoiler,
        nsfw,
        ThemeSongsQuery.Videos(tags.map { ThemeSongsQuery.Node(it) }),
    )
}

private const val ID = 1
private const val SITE = "https://animethemes.moe/anime/cowboy_bebop"
