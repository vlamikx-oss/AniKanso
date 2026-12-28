// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.api

import androidx.navigation3.runtime.NavKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

/** Media details: the page of the anime or manga whose AniList id is [id]. Deep link: `/media/{id}`, such as `/media/1`. */
@Serializable
@SerialName("media")
data class MediaKey(val id: Int) : NavKey

/** All the characters of the media [mediaId]. Deep link: `/media-characters/{mediaId}`. */
@Serializable
@SerialName("media-characters")
data class MediaCharactersKey(val mediaId: Int) : NavKey

/** All the staff of the media [mediaId]. Deep link: `/media-staff/{mediaId}`. */
@Serializable
@SerialName("media-staff")
data class MediaStaffKey(val mediaId: Int) : NavKey

/** All the relations of the media [mediaId]. Deep link: `/media-relations/{mediaId}`. */
@Serializable
@SerialName("media-relations")
data class MediaRelationsKey(val mediaId: Int) : NavKey

/** All the Recommendations of the media [mediaId]. Deep link: `/media-recommendations/{mediaId}`. */
@Serializable
@SerialName("media-recommendations")
data class MediaRecommendationsKey(val mediaId: Int) : NavKey

/** Registers the Feature's keys. A key that is missing here crashes the desktop app when it's opened. */
@ContributesTo(AppScope::class)
@BindingContainer
object MediaNavKeySerializers {
    @Provides
    @IntoSet
    fun provideSerializers(): SerializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(MediaKey::class, MediaKey.serializer())
            subclass(MediaCharactersKey::class, MediaCharactersKey.serializer())
            subclass(MediaStaffKey::class, MediaStaffKey.serializer())
            subclass(MediaRelationsKey::class, MediaRelationsKey.serializer())
            subclass(MediaRecommendationsKey::class, MediaRecommendationsKey.serializer())
        }
    }
}
