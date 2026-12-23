// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.api

import dev.vlamikx.anikanso.core.navigation.DeepLinkCodec
import kotlin.test.Test
import kotlin.test.assertEquals

class LoginDeepLinkTest {

    private val codec = DeepLinkCodec(setOf(AuthNavKeySerializers.provideSerializers()))

    @Test
    fun theKeyEncodesToItsPublishedPath() {
        assertEquals("/login", codec.encode(LoginKey))
    }

    @Test
    fun thePathDecodesToTheKey() {
        assertEquals(LoginKey, codec.decode("/login"))
    }
}
