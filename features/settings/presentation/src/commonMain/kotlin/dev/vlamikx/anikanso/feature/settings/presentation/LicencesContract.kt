// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.runtime.Immutable
import com.mikepenz.aboutlibraries.entity.Library
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** What the licences list shows. */
@Immutable
internal data class LicencesState(
    /** AniKanso, then every library by its name. Empty until the list has been read from the app, which is quick. */
    val libraries: ImmutableList<Library> = persistentListOf(),
)

/** What the user can do on the licences list. A licence's text opens on the screen itself. */
internal sealed interface LicencesEvent {

    data object BackClicked : LicencesEvent
}

internal sealed interface LicencesSideEffect {

    data object GoBack : LicencesSideEffect
}
