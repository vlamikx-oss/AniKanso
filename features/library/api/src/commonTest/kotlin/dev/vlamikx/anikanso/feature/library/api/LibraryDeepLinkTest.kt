// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.api

import dev.vlamikx.anikanso.core.navigation.DeepLinkCodec
import kotlin.test.Test
import kotlin.test.assertEquals

class LibraryDeepLinkTest {

    private val codec = DeepLinkCodec(setOf(LibraryNavKeySerializers.provideSerializers()))

    @Test
    fun theKeyEncodesToItsPublishedPath() {
        assertEquals("/library", codec.encode(LibraryKey))
    }

    @Test
    fun thePathDecodesToTheKey() {
        assertEquals(LibraryKey, codec.decode("/library"))
    }
}
