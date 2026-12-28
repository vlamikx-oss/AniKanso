// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.navigation.DeepLinkCodec
import dev.vlamikx.anikanso.feature.credits.api.CharacterKey
import dev.vlamikx.anikanso.feature.credits.api.PersonNavKeySerializers
import dev.vlamikx.anikanso.feature.credits.api.StaffKey
import dev.vlamikx.anikanso.feature.credits.api.StudioKey
import dev.vlamikx.anikanso.feature.media.api.MediaKey
import dev.vlamikx.anikanso.feature.media.api.MediaNavKeySerializers
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AniListLinksTest {

    private val codec = DeepLinkCodec(
        setOf(MediaNavKeySerializers.provideSerializers(), PersonNavKeySerializers.provideSerializers()),
    )

    @Test
    fun eachKindOfPageHasAPathOfOursAndAScreen() {
        val pages = mapOf(
            "anime/21" to ("/media/21" to MediaKey(21)),
            "manga/30013" to ("/media/30013" to MediaKey(30013)),
            "character/40" to ("/character/40" to CharacterKey(40)),
            "staff/95269" to ("/staff/95269" to StaffKey(95269)),
            "studio/18" to ("/studio/18" to StudioKey(18)),
        )
        for ((page, ours) in pages) {
            val (path, screen) = ours
            for (rest in listOf(
                "",
                "/",
                "/One-Piece",
                "/One-Piece/",
                "/One-Piece/characters",
                "/ワンピース",
                "?a=b/c",
                "#d",
            )) {
                val url = "https://anilist.co/$page$rest"
                assertEquals(path, inAppPath(url), url)
                assertEquals(screen, codec.decodeAniListLink(url), url)
            }
        }
    }

    /** As people write them in descriptions. */
    @Test
    fun anOldAddressOfTheSiteIsTheSamePage() {
        for (site in listOf("http://anilist.co", "https://www.anilist.co", "HTTPS://AniList.co")) {
            assertEquals("/media/1", inAppPath("$site/anime/1/Cowboy-Bebop"), site)
        }
    }

    @Test
    fun anyOtherLinkHasNoPathOfOurs() {
        val others = listOf(
            "https://anilist.co",
            "https://anilist.co/",
            "https://anilist.co/anime",
            "https://anilist.co/anime/",
            "https://anilist.co/anime/One-Piece",
            "https://anilist.co/anime/21-One-Piece",
            "https://anilist.co/user/21",
            "https://anilist.co/user/21/animelist",
            "https://anilist.co/search/anime",
            "https://anilist.co/review/21",
            "https://anilist.co/forum/thread/21",
            "https://anilist.co/home/anime/21",
            "https://anilist.co.example.com/anime/21",
            "https://anilist.co@example.com/anime/21",
            "https://example.com/https://anilist.co/anime/21",
            "https://docs.anilist.co/anime/21",
            "https://anilistXco/anime/21",
            "anikanso://app/media/21",
            "ftp://anilist.co/anime/21",
        )
        for (url in others) assertNull(inAppPath(url), url)
    }

    @Test
    fun aPageThatTheAppLacksIsOnAniListToo() {
        for (url in listOf(
            "https://anilist.co",
            "https://anilist.co/anime/One-Piece",
            "http://www.AniList.co/user/1",
        )) {
            assertTrue(isOnAniList(url), url)
        }
        for (url in listOf(
            "https://anilist.co.example.com/",
            "https://anilist.co@example.com/",
            "https://example.com/",
        )) {
            assertFalse(isOnAniList(url), url)
        }
    }

    /** The table takes it, but no page has it, so it goes to the browser as any other link does. */
    @Test
    fun anIdThatIsTooLongHasNoScreen() {
        assertNull(codec.decodeAniListLink("https://anilist.co/anime/99999999999"))
    }
}
