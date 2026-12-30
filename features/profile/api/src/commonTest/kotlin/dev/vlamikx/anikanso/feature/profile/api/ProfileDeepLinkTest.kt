// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.api

import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.navigation.DeepLinkCodec
import kotlin.test.Test
import kotlin.test.assertEquals

class ProfileDeepLinkTest {

    private val codec = DeepLinkCodec(setOf(ProfileNavKeySerializers.provideSerializers()))

    @Test
    fun theKeysEncodeToTheirPublishedPaths() {
        assertEquals("/profile", codec.encode(ProfileKey))
        assertEquals("/favourites", codec.encode(FavouritesKey))
        assertEquals("/stats/ANIME", codec.encode(StatsKey(MediaType.ANIME)))
    }

    @Test
    fun thePathsDecodeToTheKeys() {
        assertEquals(ProfileKey, codec.decode("/profile"))
        assertEquals(FavouritesKey, codec.decode("/favourites"))
        assertEquals(StatsKey(MediaType.MANGA), codec.decode("/stats/MANGA"))
    }
}
