// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.api

import dev.vlamikx.anikanso.core.navigation.DeepLinkCodec
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeDeepLinkTest {

    private val codec = DeepLinkCodec(setOf(HomeNavKeySerializers.provideSerializers()))

    @Test
    fun theKeyEncodesToItsPublishedPath() {
        assertEquals("/home", codec.encode(HomeKey))
    }

    @Test
    fun thePathDecodesToTheKey() {
        assertEquals(HomeKey, codec.decode("/home"))
    }
}
