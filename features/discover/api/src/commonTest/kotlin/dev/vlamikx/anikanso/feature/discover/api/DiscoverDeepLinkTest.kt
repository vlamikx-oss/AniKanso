// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.api

import dev.vlamikx.anikanso.core.navigation.DeepLinkCodec
import kotlin.test.Test
import kotlin.test.assertEquals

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
}
