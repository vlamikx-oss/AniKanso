// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.api

import dev.vlamikx.anikanso.core.navigation.DeepLinkCodec
import kotlin.test.Test
import kotlin.test.assertEquals

class ProfileDeepLinkTest {

    private val codec = DeepLinkCodec(setOf(ProfileNavKeySerializers.provideSerializers()))

    @Test
    fun theKeyEncodesToItsPublishedPath() {
        assertEquals("/profile", codec.encode(ProfileKey))
    }

    @Test
    fun thePathDecodesToTheKey() {
        assertEquals(ProfileKey, codec.decode("/profile"))
    }
}
