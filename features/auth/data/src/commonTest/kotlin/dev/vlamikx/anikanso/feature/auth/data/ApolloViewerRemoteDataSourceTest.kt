// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.annotations.ApolloExperimental
import com.apollographql.apollo.api.ApolloRequest
import com.apollographql.apollo.api.ApolloResponse
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.api.Optional.Companion.present
import com.apollographql.apollo.interceptor.ApolloInterceptor
import com.apollographql.apollo.interceptor.ApolloInterceptorChain
import com.apollographql.apollo.testing.QueueTestNetworkTransport
import com.apollographql.apollo.testing.enqueueTestNetworkError
import com.apollographql.apollo.testing.enqueueTestResponse
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.network.graphql.type.UserStaffNameLanguage
import dev.vlamikx.anikanso.core.network.graphql.type.UserTitleLanguage
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
import dev.vlamikx.anikanso.feature.auth.data.graphql.UpdateViewerOptionMutation
import dev.vlamikx.anikanso.feature.auth.data.graphql.ViewerQuery
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import dev.vlamikx.anikanso.core.network.graphql.type.ScoreFormat as RemoteScoreFormat

/** What the Feature makes of AniList's answers, which Apollo's test transport gives (ADR-0078). */
// Apollo's test transport is experimental. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ApolloExperimental::class)
class ApolloViewerRemoteDataSourceTest {

    private val client = ApolloClient.Builder().networkTransport(QueueTestNetworkTransport()).build()
    private val remote = ApolloViewerRemoteDataSource(client)

    @Test
    fun givesTheViewerWithTheirOptionsAndTheirListsInOrder() = runTest {
        answer(
            ViewerQuery.Viewer(
                id = 7,
                name = "Viewer",
                avatar = ViewerQuery.Avatar(medium = "m", large = "l"),
                bannerImage = "b",
                siteUrl = "s",
                options = ViewerQuery.Options(
                    titleLanguage = UserTitleLanguage.ENGLISH_STYLISED,
                    staffNameLanguage = UserStaffNameLanguage.NATIVE,
                    displayAdultContent = true,
                ),
                mediaListOptions = ViewerQuery.MediaListOptions(
                    scoreFormat = RemoteScoreFormat.POINT_100,
                    animeList = ViewerQuery.AnimeList(
                        customLists = listOf("Second", null, "First"),
                        advancedScoring = listOf("Story", "Audio"),
                        advancedScoringEnabled = true,
                    ),
                    mangaList = ViewerQuery.MangaList(customLists = listOf("Manga")),
                ),
            ),
        )

        assertEquals(
            ViewerEntity(
                id = 7,
                name = "Viewer",
                avatarMedium = "m",
                avatarLarge = "l",
                bannerImage = "b",
                siteUrl = "s",
                titleLanguage = TitleLanguage.ENGLISH_STYLISED,
                staffNameLanguage = StaffNameLanguage.NATIVE,
                displayAdultContent = true,
                scoreFormat = ScoreFormat.POINT_100,
                animeCustomLists = listOf("Second", "First"),
                mangaCustomLists = listOf("Manga"),
                advancedScoringEnabled = true,
                advancedScoringSections = listOf("Story", "Audio"),
            ),
            remote.viewer().getOrThrow(),
        )
    }

    @Test
    fun whatAniListLeavesOutIsAsAGuests() = runTest {
        val bare = ViewerQuery.Viewer(
            id = 7,
            name = "Viewer",
            avatar = null,
            bannerImage = null,
            siteUrl = null,
            options = ViewerQuery.Options(
                titleLanguage = UserTitleLanguage.UNKNOWN__,
                staffNameLanguage = null,
                displayAdultContent = null,
            ),
            mediaListOptions = null,
        )
        for (viewer in listOf(bare, bare.copy(options = null))) {
            answer(viewer)

            assertEquals(guestLikeViewer, remote.viewer().getOrThrow())
        }
    }

    @Test
    fun failsWithAnAppError() = runTest {
        client.enqueueTestNetworkError()
        assertIs<AppError.Network>(remote.viewer().exceptionOrNull())

        answer(null)
        assertIs<AppError.NotFound>(remote.viewer().exceptionOrNull())
    }

    /** Every value of every option by its name, since AniList has the same names. */
    @Test
    fun aChangeSendsItsOneOptionAlone() = runTest {
        val changes = TitleLanguage.entries.map {
            ViewerOption.Titles(it) to
                UpdateViewerOptionMutation(titleLanguage = present(UserTitleLanguage.safeValueOf(it.name)))
        } + StaffNameLanguage.entries.map {
            ViewerOption.Names(it) to
                UpdateViewerOptionMutation(staffNameLanguage = present(UserStaffNameLanguage.safeValueOf(it.name)))
        } + ScoreFormat.entries.map {
            ViewerOption.Scores(it) to
                UpdateViewerOptionMutation(scoreFormat = present(RemoteScoreFormat.safeValueOf(it.name)))
        } + listOf(true, false).map {
            ViewerOption.AdultContent(it) to UpdateViewerOptionMutation(displayAdultContent = present(it))
        }
        for ((option, mutation) in changes) {
            val sent = mutableListOf<Operation<*>>()
            val remote = ApolloViewerRemoteDataSource(client.newBuilder().addInterceptor(recordingTo(sent)).build())
            client.enqueueTestResponse(
                mutation,
                UpdateViewerOptionMutation.Data(UpdateViewerOptionMutation.UpdateUser(id = 7)),
            )

            assertEquals(7, remote.update(option).getOrThrow())
            assertEquals(listOf<Operation<*>>(mutation), sent)
        }
    }

    @Test
    fun aChangeFailsWithAnAppError() = runTest {
        val option = ViewerOption.AdultContent(shown = true)
        client.enqueueTestNetworkError()
        assertIs<AppError.Network>(remote.update(option).exceptionOrNull())

        client.enqueueTestResponse(
            UpdateViewerOptionMutation(displayAdultContent = present(true)),
            UpdateViewerOptionMutation.Data(UpdateUser = null),
        )
        assertIs<AppError.NotFound>(remote.update(option).exceptionOrNull())
    }

    /** Keeps each operation that is sent, with its variables. */
    private fun recordingTo(sent: MutableList<Operation<*>>) = object : ApolloInterceptor {
        override fun <D : Operation.Data> intercept(
            request: ApolloRequest<D>,
            chain: ApolloInterceptorChain,
        ): Flow<ApolloResponse<D>> {
            sent += request.operation
            return chain.proceed(request)
        }
    }

    private fun answer(viewer: ViewerQuery.Viewer?) =
        client.enqueueTestResponse(ViewerQuery(), ViewerQuery.Data(viewer))

    private val guestLikeViewer = ViewerEntity(
        id = 7,
        name = "Viewer",
        avatarMedium = null,
        avatarLarge = null,
        bannerImage = null,
        siteUrl = null,
        titleLanguage = TitleLanguage.ROMAJI,
        staffNameLanguage = StaffNameLanguage.ROMAJI_WESTERN,
        displayAdultContent = false,
        scoreFormat = ScoreFormat.POINT_10,
        animeCustomLists = emptyList(),
        mangaCustomLists = emptyList(),
        advancedScoringEnabled = false,
        advancedScoringSections = emptyList(),
    )
}
