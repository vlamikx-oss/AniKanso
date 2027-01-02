// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.data

import com.apollographql.apollo.ApolloClient
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.NotificationEntity
import dev.vlamikx.anikanso.core.model.InboxItemType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.network.AniListThrottle
import dev.vlamikx.anikanso.core.network.NetworkBindings
import dev.vlamikx.anikanso.core.network.NetworkSignals
import dev.vlamikx.anikanso.core.network.SteadyNetwork
import dev.vlamikx.anikanso.core.network.TokenSource
import dev.vlamikx.anikanso.core.testing.ScriptedAnswer
import dev.vlamikx.anikanso.core.testing.ScriptedHttpEngine
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Instant

/** What the app's own client sends for the Inbox, and what it reads from AniList's JSON. */
class InboxOnTheWireTest {

    @Test
    fun everyPageAsksForFiftyOfTheEightTypesAndLeavesAniListsCountAlone() = wireTest {
        engine.enqueue(answer(hasNextPage = true, """{"__typename":"FollowingNotification"}"""), times = 2)

        for (page in listOf(1, 4)) {
            assertEquals(true, remote.inbox(page).getOrThrow().hasNext)

            val sent = engine.requests.last().body
            assertContains(sent, """"variables":{"page":$page}""")
            assertContains(sent, "Page(page: ${'$'}page, perPage: 50)")
            assertContains(sent, "resetNotificationCount: false")
            val types = Regex("""type_in: \[([^]]*)]""").find(sent)?.groupValues?.get(1)
            assertEquals(InboxItemType.entries.map { it.name }, types?.split(Regex("[, ]+")))
        }
    }

    @Test
    fun eachTypeIsReadFromAniListsJson() = wireTest {
        engine.enqueue(
            answer(
                hasNextPage = true,
                """{"__typename":"AiringNotification","id":90,"createdAt":100,"animeId":1,"episode":5,
                    "media":$MEDIA}""",
                """{"__typename":"RelatedMediaAdditionNotification","id":89,"createdAt":99,"mediaId":1,
                    "media":$MEDIA}""",
                """{"__typename":"MediaDataChangeNotification","id":88,"createdAt":98,"mediaId":1,"reason":"Why",
                    "media":$MEDIA}""",
                """{"__typename":"MediaMergeNotification","id":87,"createdAt":97,"mediaId":1,"reason":"Why",
                    "deletedMediaTitles":["One",null,"Two"],"media":$MEDIA}""",
                """{"__typename":"MediaDeletionNotification","id":86,"createdAt":96,"reason":null,
                    "deletedMediaTitle":"Gone"}""",
                """{"__typename":"MediaSubmissionUpdateNotification","id":85,"createdAt":95,"status":"ACCEPTED",
                    "notes":"Thanks","submittedTitle":null,"media":$MEDIA}""",
                """{"__typename":"StaffSubmissionUpdateNotification","id":84,"createdAt":94,"status":"REJECTED",
                    "notes":null,"staff":{"__typename":"Staff","id":5,"name":{"first":null,"middle":null,"last":null,
                    "full":"Staff","native":null},"image":null}}""",
                """{"__typename":"CharacterSubmissionUpdateNotification","id":83,"createdAt":93,"status":"REJECTED",
                    "notes":null,"character":{"__typename":"Character","id":5,"name":{"first":null,"middle":null,
                    "last":null,"full":"Character","native":null},"image":null}}""",
            ),
        )

        val page = remote.inbox(page = 1).getOrThrow()

        assertEquals(
            listOf(
                fetched(90, InboxItemType.AIRING, 100).copy(mediaId = 1, episode = 5),
                fetched(89, InboxItemType.RELATED_MEDIA_ADDITION, 99).copy(mediaId = 1),
                fetched(88, InboxItemType.MEDIA_DATA_CHANGE, 98).copy(mediaId = 1, reason = "Why"),
                fetched(87, InboxItemType.MEDIA_MERGE, 97)
                    .copy(mediaId = 1, reason = "Why", deletedTitles = listOf("One", "Two")),
                fetched(86, InboxItemType.MEDIA_DELETION, 96).copy(deletedTitles = listOf("Gone")),
                fetched(85, InboxItemType.MEDIA_SUBMISSION_UPDATE, 95)
                    .copy(mediaId = 1, submissionStatus = "ACCEPTED", notes = "Thanks"),
                fetched(84, InboxItemType.STAFF_SUBMISSION_UPDATE, 94).copy(staffId = 5, submissionStatus = "REJECTED"),
                fetched(83, InboxItemType.CHARACTER_SUBMISSION_UPDATE, 93)
                    .copy(characterId = 5, submissionStatus = "REJECTED"),
            ),
            page.items.map { it.item },
        )
        assertEquals(true, page.hasNext)
        assertEquals(List(4) { card(1) } + null + card(1) + null + null, page.items.map { it.media })
        assertEquals(
            listOf(PersonKind.STAFF to "Staff", PersonKind.CHARACTER to "Character")
                .map { (kind, name) -> PersonCard(kind, id = 5, name = PersonName(full = name)) },
            page.items.mapNotNull { it.person },
        )
    }

    @Test
    fun whatAniListLeavesOutIsLeftOut() = wireTest {
        engine.enqueue(
            answer(
                hasNextPage = false,
                "null",
                // A type that the app doesn't ask for, and an item without a time.
                """{"__typename":"FollowingNotification"}""",
                """{"__typename":"MediaDeletionNotification","id":3,"createdAt":null,"reason":null,
                    "deletedMediaTitle":"Gone"}""",
                // A rejected new title, and a title that is gone since.
                """{"__typename":"MediaSubmissionUpdateNotification","id":2,"createdAt":95,"status":"REJECTED",
                    "notes":null,"submittedTitle":"Mine","media":null}""",
                """{"__typename":"AiringNotification","id":1,"createdAt":94,"animeId":9,"episode":5,"media":null}""",
            ),
        )

        val page = remote.inbox(page = 1).getOrThrow()

        assertEquals(
            listOf(
                fetched(2, InboxItemType.MEDIA_SUBMISSION_UPDATE, 95)
                    .copy(submissionStatus = "REJECTED", submittedTitle = "Mine"),
                fetched(1, InboxItemType.AIRING, 94).copy(mediaId = 9, episode = 5),
            ),
            page.items.map { it.item },
        )
        assertEquals(listOf(null, null), page.items.map { it.media })
    }

    @Test
    fun anEmptyPageIsTheLastOne() = wireTest {
        engine.enqueue(answer(hasNextPage = true))

        assertEquals(InboxPage(emptyList(), hasNext = false), remote.inbox(page = 1).getOrThrow())
    }

    @Test
    fun anAnswerWithoutTheItemsIsAFailureAndNotAnEmptyInbox() = wireTest {
        for (page in listOf(
            "null",
            """{"pageInfo":{"hasNextPage":false},"notifications":null}""",
            """{"pageInfo":null,"notifications":[]}""",
        )) {
            engine.enqueue(ScriptedAnswer(body = """{"data":{"Page":$page}}"""))

            assertIs<AppError.NotFound>(remote.inbox(page = 1).exceptionOrNull(), page)
        }
    }

    @Test
    fun nothingIsAskedOnceTheSessionLapsed() = wireTest {
        token = null

        assertIs<AppError.TokenRefused>(remote.inbox(page = 1, Lane.Later).exceptionOrNull())

        assertEquals(emptyList(), engine.requests)
    }

    private fun fetched(id: Int, type: InboxItemType, createdAt: Long) =
        NotificationEntity(id, type, Instant.fromEpochSeconds(createdAt))

    private fun answer(hasNextPage: Boolean, vararg items: String) = ScriptedAnswer(
        body = """{"data":{"Page":{"pageInfo":{"hasNextPage":$hasNextPage},
            "notifications":[${items.joinToString()}]}}}""",
    )

    /** The app's AniList client over a scripted server, with [token]. */
    private class Wire(scope: TestScope) : TokenSource {
        var token: String? = "secret"

        private val clock = scope.testClock()
        private val dispatchers = TestDispatcherProvider(StandardTestDispatcher(scope.testScheduler))
        private val config = NetworkBindings.provideNetworkConfig(
            BuildInfo(
                debug = false,
                offlineSample = false,
                aniListClientId = "1",
                versionName = "0.1.0",
                versionCode = 1000,
            ),
        )

        val engine = ScriptedHttpEngine(clock)
        private val client: ApolloClient = NetworkBindings
            .provideApolloClient(
                config,
                AniListThrottle(clock, dispatchers, SteadyNetwork),
                tokens = this,
                NetworkSignals.None,
                dispatchers,
            )
            .newBuilder()
            .httpEngine(engine)
            .build()
        val remote = ApolloNotificationsRemoteDataSource(client)

        override suspend fun current(): String? = token

        override suspend fun reportRefused(token: String) = Unit

        override suspend fun refresh(): String? = null
    }

    private fun wireTest(test: suspend Wire.() -> Unit): TestResult = runTest { Wire(this).test() }
}

private const val MEDIA = """{"__typename":"Media","id":1,"type":"ANIME","format":null,"status":null,"isAdult":false,
"title":{"romaji":"Title 1","english":null,"native":null},"coverImage":null,"episodes":null,"chapters":null,
"volumes":null,"startDate":null,"weightedScore":null,"genres":[],"nextAiringEpisode":null}"""
