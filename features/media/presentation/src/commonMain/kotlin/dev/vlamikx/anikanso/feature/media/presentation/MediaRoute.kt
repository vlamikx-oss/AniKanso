// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.not_on_anilist
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.EveryMinuteOnScreen
import dev.vlamikx.anikanso.core.ui.MessageText
import dev.vlamikx.anikanso.core.ui.job
import dev.vlamikx.anikanso.core.ui.logInToSaveMessage
import dev.vlamikx.anikanso.core.ui.media.completedMessage
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.openIfPossible
import dev.vlamikx.anikanso.core.ui.refreshFailedMessage
import dev.vlamikx.anikanso.core.ui.rememberShareLink
import dev.vlamikx.anikanso.core.ui.shareOrCopy
import dev.vlamikx.anikanso.feature.auth.api.LoginKey
import dev.vlamikx.anikanso.feature.credits.api.personKey
import dev.vlamikx.anikanso.feature.discover.api.GenreSearchKey
import dev.vlamikx.anikanso.feature.discover.api.SeasonalKey
import dev.vlamikx.anikanso.feature.discover.api.TagSearchKey
import dev.vlamikx.anikanso.feature.library.api.EditEntryKey
import dev.vlamikx.anikanso.feature.media.api.MediaCharactersKey
import dev.vlamikx.anikanso.feature.media.api.MediaKey
import dev.vlamikx.anikanso.feature.media.api.MediaRecommendationsKey
import dev.vlamikx.anikanso.feature.media.api.MediaRelationsKey
import dev.vlamikx.anikanso.feature.media.api.MediaStaffKey
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import dev.vlamikx.anikanso.feature.settings.api.SettingsKey
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel

/** Connects Media details of [mediaId] to its ViewModel, and does what its side effects ask for. */
@Composable
internal fun MediaRoute(
    messages: AppMessages,
    mediaId: Int,
    onBack: () -> Unit,
    onOpen: (NavKey) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MediaViewModel = assistedMetroViewModel<MediaViewModel, MediaViewModel.Factory> { create(mediaId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboard.current
    val shareLink = rememberShareLink()

    EveryMinuteOnScreen { viewModel.onEvent(MediaEvent.MinutePassed) }
    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            is MediaSideEffect.RefreshFailed ->
                messages.post(
                    refreshFailedMessage(sideEffect.failure, viewModel) {
                        viewModel.onEvent(MediaEvent.Refresh)
                    },
                )

            MediaSideEffect.GoneFromAniList ->
                messages.post(
                    AppMessage(
                        text = MessageText.Plain(Res.string.not_on_anilist),
                        owner = viewModel.job,
                        replacesSameText = true,
                    ),
                )

            is MediaSideEffect.Completed -> messages.post(
                completedMessage(sideEffect.title, sideEffect.scored) { onOpen(EditEntryKey(sideEffect.mediaId)) },
            )

            MediaSideEffect.GoBack -> onBack()

            MediaSideEffect.LogInToSave -> messages.post(logInToSaveMessage(viewModel.job) { onOpen(LoginKey) })

            is MediaSideEffect.OpenPage -> uriHandler.openIfPossible(sideEffect.url)

            is MediaSideEffect.ShareLink -> clipboard.shareOrCopy(sideEffect.url, shareLink, messages)

            is MediaSideEffect.Navigate -> onOpen(sideEffect.key())
        }
    }

    MediaScreen(
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
        canShare = shareLink != null,
    )
}

private fun MediaSideEffect.Navigate.key(): NavKey = when (this) {
    MediaSideEffect.OpenLogin -> LoginKey
    MediaSideEffect.OpenSettings -> SettingsKey
    is MediaSideEffect.OpenGenre -> GenreSearchKey(type, genre)
    is MediaSideEffect.OpenTag -> TagSearchKey(type, tag)
    is MediaSideEffect.OpenSeason -> SeasonalKey(season.season, season.year)
    is MediaSideEffect.OpenMedia -> MediaKey(mediaId)
    is MediaSideEffect.OpenPerson -> personKey(kind, id)
    is MediaSideEffect.OpenEditEntry -> EditEntryKey(mediaId)
    is MediaSideEffect.OpenList -> kind.key(mediaId)
}

private fun MediaListKind.key(mediaId: Int): NavKey = when (this) {
    MediaListKind.CHARACTERS -> MediaCharactersKey(mediaId)
    MediaListKind.STAFF -> MediaStaffKey(mediaId)
    MediaListKind.RELATIONS -> MediaRelationsKey(mediaId)
    MediaListKind.RECOMMENDATIONS -> MediaRecommendationsKey(mediaId)
}
