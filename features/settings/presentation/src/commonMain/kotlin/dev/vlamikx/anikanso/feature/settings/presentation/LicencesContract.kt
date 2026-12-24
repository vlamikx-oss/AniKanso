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
    /** The one whose licences are open, in a dialog. */
    val open: Library? = null,
) {
    // Every State goes to the debug log, and this one holds every licence, most of them many times: over a megabyte.
    override fun toString() = "LicencesState(libraries=${libraries.size}, open=${open?.uniqueId})"
}

/** What the user can do on the licences list. */
internal sealed interface LicencesEvent {

    data object BackClicked : LicencesEvent

    /** [id] is the library's `uniqueId`. */
    data class LibraryClicked(val id: String) : LicencesEvent

    data object LicenceClosed : LicencesEvent
}

internal sealed interface LicencesSideEffect {

    data object GoBack : LicencesSideEffect
}
