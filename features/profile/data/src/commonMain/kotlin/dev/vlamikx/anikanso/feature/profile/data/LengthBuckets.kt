// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.model.MediaType

/** AniList's bucket of the lengths that a title this long is in, such as "7-16" or "101+". */
internal fun lengthBucket(length: Int, type: MediaType): String {
    val ends = if (type == MediaType.ANIME) EpisodeBuckets else ChapterBuckets
    val index = ends.indexOfFirst { length <= it }
    return when (index) {
        -1 -> "${ends.last() + 1}+"
        0 -> "${ends.first()}"
        else -> "${ends[index - 1] + 1}-${ends[index]}"
    }
}

/** The longest title of each bucket but the last, which has no end. */
private val EpisodeBuckets = listOf(1, 6, 16, 28, 55, 100)
private val ChapterBuckets = listOf(1, 10, 25, 50, 100, 200)
