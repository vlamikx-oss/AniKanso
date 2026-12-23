// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.domain

import dev.vlamikx.anikanso.core.model.MediaCard

/**
 * A title in a Chart. Its [rank], from 1, tells it from every other place of the Chart, and [media] may not: AniList
 * can move a title to the next page between two requests, and then it is in the Chart twice.
 */
data class RankedTitle(val rank: Int, val media: MediaCard)
