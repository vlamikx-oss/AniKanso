// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.domain

import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.TitleLanguage

/** The titles of a landing row in order, and the language to show their names in: the Viewer's, or a Guest's. */
data class ChartTitles(val media: List<MediaCard>, val titleLanguage: TitleLanguage)
