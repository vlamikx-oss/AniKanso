// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vlamikx.anikanso.core.resources.generated.resources.retry
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.MessageAction
import dev.vlamikx.anikanso.core.ui.MessageText
import dev.vlamikx.anikanso.core.ui.copyIfPossible
import dev.vlamikx.anikanso.core.ui.job
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.openIfPossible
import dev.vlamikx.anikanso.core.ui.systemConfirmsCopies
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.change_failed
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.change_failed_logged_out
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.change_failed_not_answering
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.change_failed_offline
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.log_in
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.version_copied
import dev.zacsweers.metrox.viewmodel.metroViewModel
import org.jetbrains.compose.resources.StringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as CoreRes

/** Connects the settings screen to its ViewModel, and does what its side effects ask for. */
@Composable
internal fun SettingsRoute(
    messages: AppMessages,
    onBack: () -> Unit,
    onLogIn: () -> Unit,
    onOpenLicences: () -> Unit,
    onLogOut: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = metroViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboard.current

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            SettingsSideEffect.GoBack -> onBack()

            SettingsSideEffect.OpenLogin -> onLogIn()

            SettingsSideEffect.OpenLicences -> onOpenLicences()

            SettingsSideEffect.OpenLogOut -> onLogOut()

            is SettingsSideEffect.OpenPage -> uriHandler.openIfPossible(sideEffect.url)

            is SettingsSideEffect.CopyVersion ->
                if (clipboard.copyIfPossible(sideEffect.version) && !systemConfirmsCopies) {
                    messages.post(
                        AppMessage(MessageText.Plain(Res.string.version_copied), replacesSameText = true),
                    )
                }

            is SettingsSideEffect.ChangeFailed -> messages.post(
                AppMessage(
                    text = MessageText.Plain(sideEffect.failure.changeMessage),
                    action = MessageAction(CoreRes.string.retry) {
                        viewModel.onEvent(SettingsEvent.OptionPicked(sideEffect.option))
                    },
                    owner = viewModel.job,
                ),
            )

            SettingsSideEffect.ChangeNeedsLogin -> messages.post(
                AppMessage(
                    text = MessageText.Plain(Res.string.change_failed_logged_out),
                    action = MessageAction(Res.string.log_in, onLogIn),
                    owner = viewModel.job,
                ),
            )
        }
    }

    SettingsScreen(
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}

private val LoadFailure.changeMessage: StringResource
    get() = when (this) {
        LoadFailure.Offline -> Res.string.change_failed_offline
        LoadFailure.NotAnswering -> Res.string.change_failed_not_answering
        LoadFailure.Other -> Res.string.change_failed
    }
