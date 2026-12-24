// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.domain

import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.TitleLanguage

/**
 * The titles of a landing row in order, and the language to show their names in: the Viewer's, or a Guest's.
 * [withAdult] is whether they are from the list that has adult media in it, which only shows while that is allowed.
 */
data class RowTitles(val media: List<MediaCard>, val titleLanguage: TitleLanguage, val withAdult: Boolean)
