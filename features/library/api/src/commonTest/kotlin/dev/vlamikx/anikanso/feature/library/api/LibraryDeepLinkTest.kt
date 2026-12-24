// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.api

import dev.vlamikx.anikanso.core.navigation.DeepLinkCodec
import kotlin.test.Test
import kotlin.test.assertEquals

class LibraryDeepLinkTest {

    private val codec = DeepLinkCodec(setOf(LibraryNavKeySerializers.provideSerializers()))

    @Test
    fun eachKeyEncodesToItsPublishedPath() {
        assertEquals("/library", codec.encode(LibraryKey))
        assertEquals("/entry/21", codec.encode(EditEntryKey(mediaId = 21)))
    }

    @Test
    fun eachPathDecodesToItsKey() {
        assertEquals(LibraryKey, codec.decode("/library"))
        assertEquals(EditEntryKey(mediaId = 21), codec.decode("/entry/21"))
    }
}
