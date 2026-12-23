// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.openIfPossible
import dev.vlamikx.anikanso.core.ui.plainTextClipEntry
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** Connects the desktop's login to its ViewModel, the browser and the clipboard. [onClose] leaves the screen. */
@Composable
internal fun TokenLoginRoute(
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TokenLoginViewModel = metroViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboard.current

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            is TokenLoginSideEffect.OpenPage -> uriHandler.openIfPossible(sideEffect.url)
            is TokenLoginSideEffect.CopyLink -> clipboard.setClipEntry(plainTextClipEntry(sideEffect.url))
            TokenLoginSideEffect.Close -> onClose()
        }
    }

    TokenLoginScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}
