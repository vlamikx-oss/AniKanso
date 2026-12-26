// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure

/**
 * What the screen of [chart] shows, apart from its titles: those are Paging's, so the ViewModel gives them in a stream
 * of their own (ADR-0054). [look] is null until it has been read from the device, which is quick. [refreshing] is while
 * someone waits for newer titles. [library] is null for a Guest.
 */
@Immutable
internal data class ChartState(
    val chart: Chart,
    val look: ChartLook? = null,
    val refreshing: Boolean = false,
    val library: ViewerLibrary? = null,
)

/** How the titles are drawn, and the language they are named in. */
@Immutable
internal data class ChartLook(val layout: ListLayout, val titleLanguage: TitleLanguage)

/** What the screen of a Chart reports to its ViewModel. */
internal sealed interface ChartEvent {

    /** Open the anime or manga [mediaId]. */
    data class MediaClicked(val mediaId: Int) : ChartEvent

    /** Fetch the Chart again from its start, however new it is. */
    data object Refresh : ChartEvent

    data object BackClicked : ChartEvent
}

internal sealed interface ChartSideEffect {

    data class OpenMedia(val mediaId: Int) : ChartSideEffect

    /** The list has to load again: only the one who shows Paging's items can tell it to. */
    data object ReloadTitles : ChartSideEffect

    /** The refresh someone asked for failed, and the list still shows what it did. */
    data class RefreshFailed(val failure: LoadFailure) : ChartSideEffect

    data object GoBack : ChartSideEffect
}
