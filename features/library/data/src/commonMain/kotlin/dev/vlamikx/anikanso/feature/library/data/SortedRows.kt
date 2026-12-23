// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.LibraryEntryWithMedia
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.feature.library.domain.LibrarySort
import dev.vlamikx.anikanso.feature.library.domain.LibrarySortKey
import kotlin.time.Instant

/** These entries in the order that [sort] says, with their titles as shown in this [language]. */
internal fun List<LibraryEntryWithMedia>.sortedFor(
    sort: LibrarySort,
    language: TitleLanguage,
): List<LibraryEntryWithMedia> {
    val inDirection = Comparator<SortedEntry> { a, b -> compareValues(a.value, b.value) }
        .let { ascending -> if (sort.descends) ascending.reversed() else ascending }
    return map { entry ->
        val title = fold(entry.media.toCard().title.shownIn(language))
        SortedEntry(entry, title, entry.valueOf(sort.by, title))
    }.sortedWith(
        // Apart from the direction, so that the ones without a value are last in both.
        compareBy<SortedEntry> { it.value == null }
            .then(inDirection)
            .thenBy { it.title }
            .thenBy { it.entry.entry.mediaId },
    ).map { it.entry }
}

/** An [entry] with its folded [title], and the [value] it is sorted by, or null when it has none. */
private class SortedEntry(val entry: LibraryEntryWithMedia, val title: String, val value: Comparable<*>?)

/** Only the titles start with the lowest. */
private val LibrarySort.descends: Boolean
    get() = (by != LibrarySortKey.TITLE) != reversed

private fun LibraryEntryWithMedia.valueOf(key: LibrarySortKey, title: String): Comparable<*>? = when (key) {
    LibrarySortKey.LAST_UPDATED -> lastChangedAt
    LibrarySortKey.TITLE -> title
    LibrarySortKey.SCORE -> entry.scoreRaw.takeIf { it != UNSCORED }
    LibrarySortKey.PROGRESS -> entry.progress
    LibrarySortKey.LAST_ADDED -> entry.createdAt
    LibrarySortKey.STARTED -> with(entry) { firstDay(startedYear, startedMonth, startedDay) }
    LibrarySortKey.COMPLETED -> with(entry) { firstDay(completedYear, completedMonth, completedDay) }
}

/**
 * When this entry last changed, on AniList or here in a Pending edit, or null when AniList doesn't know. An edit counts
 * by the device's clock.
 */
private val LibraryEntryWithMedia.lastChangedAt: Instant?
    get() = (editedAt + listOfNotNull(entry.updatedAt)).maxOrNull()

/** The first day that a date with unknown parts can be, as a number that sorts as the days do. Null without a year. */
private fun firstDay(year: Int?, month: Int?, day: Int?): Int? =
    year?.let { (it * MONTHS + (month ?: 1)) * DAYS + (day ?: 1) }

/** What [LibraryEntryEntity.scoreRaw] is without a score. */
private const val UNSCORED = 0

/** More than a year has months, and a month days, so that no two dates are the same number. */
private const val MONTHS = 100
private const val DAYS = 100
