// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.AppDirs
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import dev.vlamikx.anikanso.feature.discover.domain.LandingRow
import kotlinx.coroutines.flow.first
import java.io.IOException
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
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

/**
 * Empty folders for one start of the app, as a new user's, which are deleted when the process exits. The start that
 * trains the AOT cache gets them, because nothing outside the app can give it folders of its own (ADR-0077).
 */
@OptIn(ExperimentalPathApi::class)
fun throwawayAppDirs(): AppDirs {
    val root = createTempDirectory("anikanso-")
    Runtime.getRuntime().addShutdownHook(
        Thread {
            try {
                root.deleteRecursively()
            } catch (_: IOException) {
                // Windows keeps files that are still open. A few left in the temporary folder must not fail the exit.
            }
        },
    )
    return AppDirs(data = root.resolve("data"), config = root.resolve("config"), cache = root.resolve("cache"))
}

/** The line every smoke test prints once Home is drawn. `scripts/ci/desktop-smoke.sh` looks for it: change both. */
internal fun homeDrawnLine(after: Duration): String =
    "anikanso: smoke test: Home drawn in ${after.inWholeMilliseconds} ms"

/**
 * The line every smoke test prints once the app has [name] on the session bus. Without it, the packaged app would run as
 * on a computer with no bus, and nobody would notice. `scripts/ci/desktop-smoke.sh` looks for it too.
 */
internal fun nameTakenLine(name: String): String = "anikanso: smoke test: took $name on the session bus"

/** The line a live one prints after that. `scripts/ci/desktop-smoke.sh` looks for it too. */
internal fun chartLoadedLine(titles: Int): String = "anikanso: smoke test: the first Chart loaded with $titles titles"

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
