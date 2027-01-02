// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.api

import dev.vlamikx.anikanso.core.model.LibraryEpisode
import kotlinx.coroutines.flow.Flow

/** When the episodes of the Library's anime air, as far as the device knows (ADR-0075). */
interface AiringEpisodes {

    /**
     * The episodes that aired since yesterday or air within a week, in the order they air, now and each time one of them
     * or its Library entry changes. It doesn't change as time goes by. Those of adult titles are there only while the
     * Viewer shows adult content, and a Guest has none.
     */
    val episodes: Flow<List<LibraryEpisode>>
}
