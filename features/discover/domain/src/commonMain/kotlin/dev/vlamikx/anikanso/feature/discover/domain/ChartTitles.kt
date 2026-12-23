// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.domain

import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.TitleLanguage

/** Titles of a Chart in its order, and the language to show their names in: the Viewer's, or a Guest's. */
data class ChartTitles(val media: List<MediaCard>, val titleLanguage: TitleLanguage)
