// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.api

import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.navigation.DeepLinkCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DiscoverDeepLinkTest {

    private val codec = DeepLinkCodec(setOf(DiscoverNavKeySerializers.provideSerializers()))

    @Test
    fun theKeyEncodesToItsPublishedPath() {
        assertEquals("/discover", codec.encode(DiscoverKey))
    }

    @Test
    fun thePathDecodesToTheKey() {
        assertEquals(DiscoverKey, codec.decode("/discover"))
    }

    @Test
    fun everyChartHasItsPublishedPath() {
        val paths = mapOf(
            "/chart/TRENDING_ANIME" to Chart.TRENDING_ANIME,
            "/chart/TRENDING_MANGA" to Chart.TRENDING_MANGA,
            "/chart/POPULAR_ANIME" to Chart.POPULAR_ANIME,
            "/chart/POPULAR_MANGA" to Chart.POPULAR_MANGA,
            "/chart/POPULAR_MANHWA" to Chart.POPULAR_MANHWA,
            "/chart/TOP_100_ANIME" to Chart.TOP_100_ANIME,
            "/chart/TOP_100_MANGA" to Chart.TOP_100_MANGA,
        )

        assertEquals(Chart.entries.toSet(), paths.values.toSet())
        for ((path, chart) in paths) {
            assertEquals(path, codec.encode(ChartKey(chart)))
            assertEquals(ChartKey(chart), codec.decode(path))
        }
        assertNull(codec.decode("/chart/TOP_10"))
    }

    @Test
    fun aSeasonHasItsPublishedPath() {
        val paths = mapOf(
            "/season/WINTER/2027" to SeasonalKey(MediaSeason.WINTER, 2027),
            "/season/SPRING/1998" to SeasonalKey(MediaSeason.SPRING, 1998),
            "/season/SUMMER/2026" to SeasonalKey(MediaSeason.SUMMER, 2026),
            "/season/FALL/1940" to SeasonalKey(MediaSeason.FALL, 1940),
        )

        for ((path, key) in paths) {
            assertEquals(path, codec.encode(key))
            assertEquals(key, codec.decode(path))
        }
        assertNull(codec.decode("/season/AUTUMN/2026"))
        assertNull(codec.decode("/season/FALL"))
        assertNull(codec.decode("/season/FALL/soon"))
    }

    @Test
    fun everySearchTypeHasItsPublishedPath() {
        val paths = mapOf(
            "/search/ANIME" to SearchType.ANIME,
            "/search/MANGA" to SearchType.MANGA,
            "/search/CHARACTERS" to SearchType.CHARACTERS,
            "/search/STAFF" to SearchType.STAFF,
            "/search/STUDIOS" to SearchType.STUDIOS,
        )

        assertEquals(SearchType.entries.toSet(), paths.values.toSet())
        for ((path, type) in paths) {
            assertEquals(path, codec.encode(SearchKey(type)))
            assertEquals(SearchKey(type), codec.decode(path))
        }
        assertNull(codec.decode("/search/USERS"))
    }

    @Test
    fun aGenreAndATagHaveTheirPublishedPaths() {
        val paths = mapOf(
            "/search-genre/ANIME/Sci-Fi" to GenreSearchKey(MediaType.ANIME, "Sci-Fi"),
            "/search-genre/MANGA/Slice%20of%20Life" to GenreSearchKey(MediaType.MANGA, "Slice of Life"),
            "/search-tag/ANIME/Boys%27%20Love" to TagSearchKey(MediaType.ANIME, "Boys' Love"),
            "/search-tag/MANGA/Hip-hop%2FRap%20Music" to TagSearchKey(MediaType.MANGA, "Hip-hop/Rap Music"),
        )

        for ((path, key) in paths) {
            assertEquals(path, codec.encode(key))
            assertEquals(key, codec.decode(path))
        }
        assertNull(codec.decode("/search-genre/STAFF/Drama"))
        assertNull(codec.decode("/search-tag/ANIME"))
    }
}
