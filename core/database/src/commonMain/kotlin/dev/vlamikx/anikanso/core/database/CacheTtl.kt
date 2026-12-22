// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/**
 * How long each kind of data counts as fresh after it was fetched. Older data still shows while the app fetches it
 * again. What isn't here has no TTL: the Library, the Viewer, the airing schedule and the Inbox change by Sync only.
 */
object CacheTtl {
    /** Discover's rows, the Charts and the seasonal chart. */
    val Charts = 12.hours

    val Search = 1.hours

    /** The top of Media details, which one request fills. */
    val MediaDetails = 24.hours

    /** What Media details loads as it's scrolled to, Recommendations and Theme songs included. */
    val MediaSections = 7.days

    /** The pages of characters, staff and studios: the Info and the tabs. */
    val CreditPages = 7.days

    /** Each kind of Favourite. */
    val Favourites = 7.days

    val Stats = 24.hours

    /** The genres and tags that a search can filter on. */
    val GenresAndTags = 7.days
}
