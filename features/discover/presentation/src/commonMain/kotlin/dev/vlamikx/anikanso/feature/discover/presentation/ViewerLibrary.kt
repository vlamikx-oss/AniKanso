// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.designsystem.component.ContextMenuItem
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.core.resources.generated.resources.edit_entry
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.add_to_planning
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/**
 * What Discover's lists show of the Viewer's Library: the status of each title in it, by the id of its media. Until it
 * [isFetched] nobody knows whether another title is in it too.
 */
@Immutable
internal data class ViewerLibrary(val statuses: ImmutableMap<Int, MediaListStatus>, val isFetched: Boolean = true)

/** Where a title leads from every screen of Discover: [open] shows its details, and [edit] the sheet of its entry. */
internal class MediaLinks(val open: (mediaId: Int) -> Unit, val edit: (mediaId: Int) -> Unit)

/** What a Viewer picks in the menu of a title, on every screen of Discover that has titles. */
internal sealed interface MediaMenuEvent :
    DiscoverEvent,
    ChartEvent,
    SeasonalEvent,
    SearchEvent {

    /** Open the sheet that edits the entry of the media [mediaId], or adds one. */
    data class EditEntryClicked(val mediaId: Int) : MediaMenuEvent

    /** Add the media [mediaId], which is called [title], to the Library with the status Planning. */
    data class AddToPlanningClicked(val mediaId: Int, val title: String) : MediaMenuEvent
}

/** Every screen with a [MediaMenuEvent] opens the sheet for it. */
internal data class OpenEditEntry(val mediaId: Int) :
    DiscoverSideEffect,
    ChartSideEffect,
    SeasonalSideEffect,
    SearchSideEffect

/** Opens the sheet of [media]. Only a Viewer has it: a Guest's [library] is null. */
@Composable
internal fun editEntry(media: MediaCard, library: ViewerLibrary?, onEvent: (MediaMenuEvent) -> Unit): ContextMenuItem? {
    if (library == null) return null
    return ContextMenuItem(stringResource(SharedRes.string.edit_entry)) {
        onEvent(MediaMenuEvent.EditEntryClicked(media.id))
    }
}

/**
 * The menu of [media], which only a Viewer has, like [editEntry] in it. It adds a title only once the Library is
 * fetched, or it could replace the status, and Undo the whole entry, that AniList has.
 */
@Composable
internal fun mediaMenu(
    media: MediaCard,
    titleLanguage: TitleLanguage,
    library: ViewerLibrary?,
    onEvent: (MediaMenuEvent) -> Unit,
): ImmutableList<ContextMenuItem> {
    val edit = editEntry(media, library, onEvent)
    if (library == null || edit == null) return persistentListOf()
    if (media.id in library.statuses || !library.isFetched) return persistentListOf(edit)
    val add = ContextMenuItem(stringResource(Res.string.add_to_planning)) {
        onEvent(MediaMenuEvent.AddToPlanningClicked(media.id, media.title.shownIn(titleLanguage)))
    }
    return persistentListOf(edit, add)
}
