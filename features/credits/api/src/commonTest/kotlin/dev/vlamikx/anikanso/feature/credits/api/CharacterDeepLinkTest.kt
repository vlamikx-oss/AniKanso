// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.api

import dev.vlamikx.anikanso.core.navigation.DeepLinkCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CharacterDeepLinkTest {

    private val codec = DeepLinkCodec(setOf(CharacterNavKeySerializers.provideSerializers()))

    @Test
    fun theKeyEncodesToItsPublishedPath() {
        assertEquals("/character/1", codec.encode(CharacterKey(1)))
    }

    @Test
    fun thePathDecodesToTheKey() {
        assertEquals(CharacterKey(1), codec.decode("/character/1"))
    }

    @Test
    fun aPathWithoutANumberOpensNothing() {
        assertNull(codec.decode("/character"))
        assertNull(codec.decode("/character/spike"))
    }
}
