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
}
