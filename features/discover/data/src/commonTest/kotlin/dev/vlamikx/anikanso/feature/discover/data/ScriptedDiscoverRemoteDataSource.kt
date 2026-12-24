// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.Season
import kotlinx.coroutines.delay
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * Stands in for AniList under the repository: it answers each call with the next queued answer and records the call,
 * at the time of the test's [clock] (ADR-0078). A call with no answer left fails the test. Give each method you add its
 * own queue and its own [Call].
 */
internal class ScriptedDiscoverRemoteDataSource(private val clock: Clock) : DiscoverRemoteDataSource {

    private val chartAnswers = ArrayDeque<Result<CataloguePage>>()
    private val seasonAnswers = ArrayDeque<Result<CataloguePage>>()
    private val searchAnswers = ArrayDeque<Result<CataloguePage>>()
    private val genreAnswers = ArrayDeque<Result<List<String>>>()
    private val tagAnswers = ArrayDeque<Result<List<StoredTag>>>()
    private val recorded = mutableListOf<Call>()

    /** How long each answer takes. */
    var answerAfter: Duration = Duration.ZERO

    /** Every call so far, the oldest first. */
    val calls: List<Call> get() = recorded.toList()

    /** Queues [answer] for the next call of [chart] that has none yet. */
    fun enqueueChart(answer: Result<CataloguePage>) {
        chartAnswers += answer
    }

    /** Queues [answer] for the next call of [season] that has none yet. */
    fun enqueueSeason(answer: Result<CataloguePage>) {
        seasonAnswers += answer
    }

    /** Queues [answer] for the next call of [searchMedia] or [searchPeople] that has none yet. */
    fun enqueueSearch(answer: Result<CataloguePage>) {
        searchAnswers += answer
    }

    /** Queues [answer] for the next call of [genres] that has none yet. */
    fun enqueueGenres(answer: Result<List<String>>) {
        genreAnswers += answer
    }

    /** Queues [answer] for the next call of [tags] that has none yet. */
    fun enqueueTags(answer: Result<List<StoredTag>>) {
        tagAnswers += answer
    }

    override suspend fun chart(chart: Chart, page: Int, showAdult: Boolean, lane: Lane): Result<CataloguePage> {
        recorded += Call.ChartPage(chart, page, showAdult, lane, clock.now())
        return next(chartAnswers)
    }

    override suspend fun season(season: Season, page: Int, showAdult: Boolean, lane: Lane): Result<CataloguePage> {
        recorded += Call.SeasonPage(season, page, showAdult, lane, clock.now())
        return next(seasonAnswers)
    }

    override suspend fun searchMedia(
        search: MediaSearch,
        page: Int,
        showAdult: Boolean,
        lane: Lane,
    ): Result<CataloguePage> {
        recorded += Call.MediaSearchPage(search, page, showAdult, lane, clock.now())
        return next(searchAnswers)
    }

    override suspend fun searchPeople(kind: PersonKind, query: String, page: Int, lane: Lane): Result<CataloguePage> {
        recorded += Call.PeopleSearchPage(kind, query, page, lane, clock.now())
        return next(searchAnswers)
    }

    override suspend fun genres(lane: Lane): Result<List<String>> {
        recorded += Call.Genres(lane, clock.now())
        return next(genreAnswers)
    }

    override suspend fun tags(lane: Lane): Result<List<StoredTag>> {
        recorded += Call.Tags(lane, clock.now())
        return next(tagAnswers)
    }

    private suspend fun <T> next(answers: ArrayDeque<Result<T>>): Result<T> {
        val answer = checkNotNull(answers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }
        delay(answerAfter)
        return answer
    }

    /** One call: which method, with what, and when by the test clock. */
    sealed interface Call {
        data class ChartPage(
            val chart: Chart,
            val page: Int,
            val showAdult: Boolean,
            val lane: Lane,
            val at: Instant,
        ) : Call

        data class SeasonPage(
            val season: Season,
            val page: Int,
            val showAdult: Boolean,
            val lane: Lane,
            val at: Instant,
        ) : Call

        data class MediaSearchPage(
            val search: MediaSearch,
            val page: Int,
            val showAdult: Boolean,
            val lane: Lane,
            val at: Instant,
        ) : Call

        data class PeopleSearchPage(
            val kind: PersonKind,
            val query: String,
            val page: Int,
            val lane: Lane,
            val at: Instant,
        ) : Call

        data class Genres(val lane: Lane, val at: Instant) : Call

        data class Tags(val lane: Lane, val at: Instant) : Call
    }
}
