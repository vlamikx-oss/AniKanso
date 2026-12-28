// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.domain

import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage

/** The Viewer's Favourites of one kind as they are on the device, and the languages to show their names in. */
data class FavouritesPage(
    /** In the Viewer's order. Adult media are here only while the Viewer has adult content on. */
    val items: List<Favourite>,
    /** Whether these are all of them. The first ones show while AniList is asked for the rest for the first time. */
    val isComplete: Boolean,
    val titleLanguage: TitleLanguage,
    val nameLanguage: StaffNameLanguage,
)

/** What a Viewer marked as a Favourite. */
sealed interface Favourite {
    /** AniList's id of it, which something of another kind may have too. */
    val id: Int

    data class Media(val card: MediaCard) : Favourite {
        override val id: Int get() = card.id
    }

    /** A character, a staff member or a studio. */
    data class Person(val card: PersonCard) : Favourite {
        override val id: Int get() = card.id
    }
}
