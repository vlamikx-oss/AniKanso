// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import dev.vlamikx.anikanso.feature.discover.domain.LandingRow
import kotlinx.coroutines.flow.first
import kotlin.time.Duration

/** What a start of the packaged app by `scripts/ci/desktop-smoke.sh` checks before the app exits by itself. */
enum class SmokeTest {
    /** Home is drawn. The app asks nobody for anything. */
    HomeDrawn,

    /**
     * Then Discover's first Chart loads from AniList: the only test that sends a request through the runtime that is
     * shipped, with its TLS, its HTTP client and the parsing of the answer (ADR-0077).
     */
    Live,
}

/** The line every smoke test prints once Home is drawn. `scripts/ci/desktop-smoke.sh` looks for it: change both. */
internal fun homeDrawnLine(after: Duration): String =
    "anikanso: smoke test: Home drawn in ${after.inWholeMilliseconds} ms"

/** The line a live one prints after that. `scripts/ci/desktop-smoke.sh` looks for it too. */
internal fun chartLoadedLine(titles: Int): String =
    "anikanso: smoke test: the first Chart loaded with $titles titles"

/** Whether the first Chart of [discover] loads. Says so in a line, or in a stack trace why it doesn't. */
internal suspend fun loadsFromAniList(discover: DiscoverRepository): Boolean = discover.fetchFirstChart()
    .onSuccess { titles -> println(chartLoadedLine(titles)) }
    .onFailure { it.printStackTrace() }
    .isSuccess

/** Fetches the landing's first row, even if one is stored, and gives the number of its titles. */
internal suspend fun DiscoverRepository.fetchFirstChart(): Result<Int> {
    val row = row(LandingRow.entries.first(), refresh = true)
        .first { it is Cached.Failed || (it is Cached.Content && !it.refreshing) }
    val failure = when (row) {
        is Cached.Failed -> row.failure
        is Cached.Content -> row.failure
        Cached.Loading -> null
    }
    val titles = (row as? Cached.Content)?.value?.media.orEmpty().size
    return when {
        failure != null -> Result.failure(failure)
        titles == 0 -> Result.failure(IllegalStateException("AniList's first Chart came back empty."))
        else -> Result.success(titles)
    }
}
