// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews

@FormFactorPreviews
@Composable
internal fun TokenLoginPreview() = TokenLoginPreview(TokenLoginState(), pasted = "")

@FormFactorPreviews
@Composable
internal fun TokenLoginLoggingInPreview() = TokenLoginPreview(TokenLoginState(isLoggingIn = true))

@FormFactorPreviews
@Composable
internal fun TokenLoginNotATokenPreview() = TokenLoginPreview(TokenLoginProblem.NotAToken)

@FormFactorPreviews
@Composable
internal fun TokenLoginRefusedPreview() = TokenLoginPreview(TokenLoginProblem.TokenRefused)

@FormFactorPreviews
@Composable
internal fun TokenLoginOfflinePreview() = TokenLoginPreview(TokenLoginProblem.Offline)

@FormFactorPreviews
@Composable
internal fun TokenLoginNotAnsweringPreview() = TokenLoginPreview(TokenLoginProblem.NotAnswering)

@FormFactorPreviews
@Composable
internal fun TokenLoginKeyringLockedPreview() = TokenLoginPreview(TokenLoginProblem.KeyringLocked)

@FormFactorPreviews
@Composable
internal fun TokenLoginFailedPreview() = TokenLoginPreview(TokenLoginProblem.Other)

@Composable
private fun TokenLoginPreview(problem: TokenLoginProblem) = TokenLoginPreview(TokenLoginState(problem = problem))

@Composable
private fun TokenLoginPreview(state: TokenLoginState, pasted: String = "header.payload.signature") {
    AniKansoPreview {
        TokenLoginScreen(state = state, onEvent = {}, token = remember { TextFieldState(pasted) })
    }
}
