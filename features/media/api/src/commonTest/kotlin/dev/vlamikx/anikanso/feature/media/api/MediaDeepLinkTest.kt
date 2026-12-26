// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.api

import dev.vlamikx.anikanso.core.navigation.DeepLinkCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MediaDeepLinkTest {

    private val codec = DeepLinkCodec(setOf(MediaNavKeySerializers.provideSerializers()))

    @Test
    fun theKeyEncodesToItsPublishedPath() {
        assertEquals("/media/1", codec.encode(MediaKey(1)))
    }

    @Test
    fun thePathDecodesToTheKey() {
        assertEquals(MediaKey(1), codec.decode("/media/1"))
    }

    @Test
    fun aPathWithoutANumberOpensNothing() {
        assertNull(codec.decode("/media"))
        assertNull(codec.decode("/media/naruto"))
    }

    @Test
    fun eachWholeListHasItsOwnPath() {
        val paths = mapOf(
            "/media-characters/1" to MediaCharactersKey(1),
            "/media-staff/1" to MediaStaffKey(1),
            "/media-relations/1" to MediaRelationsKey(1),
            "/media-recommendations/1" to MediaRecommendationsKey(1),
        )
        for ((path, key) in paths) {
            assertEquals(path, codec.encode(key))
            assertEquals(key, codec.decode(path))
        }
    }
}
