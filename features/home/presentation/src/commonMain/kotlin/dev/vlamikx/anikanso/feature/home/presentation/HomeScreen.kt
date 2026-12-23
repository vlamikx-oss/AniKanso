// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import dev.vlamikx.anikanso.core.designsystem.component.LabeledAction
import dev.vlamikx.anikanso.core.designsystem.component.LoginPage
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.browse_discover
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.guest_line
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.guest_title
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.home_title
import org.jetbrains.compose.resources.stringResource

/** Home: the login card for a Guest. */
// `TopAppBar` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeScreen(state: HomeState, onEvent: (HomeEvent) -> Unit, modifier: Modifier = Modifier) {
    ScreenScaffold(
        modifier = modifier.testTag(TestTags.SCREEN),
        topBar = { TopAppBar(title = { Text(stringResource(Res.string.home_title)) }) },
    ) { contentPadding ->
        when (state) {
            HomeState.Guest -> LoginPage(
                title = stringResource(Res.string.guest_title),
                line = stringResource(Res.string.guest_line),
                onLogIn = { onEvent(HomeEvent.LogInClicked) },
                contentPadding = contentPadding,
                modifier = Modifier.testTag(TestTags.GUEST_CARD),
                secondaryAction = LabeledAction(
                    label = stringResource(Res.string.browse_discover),
                    onClick = { onEvent(HomeEvent.BrowseDiscoverClicked) },
                ),
            )

            HomeState.Viewer -> Unit
        }
    }
}

@FormFactorPreviews
@Composable
internal fun HomeGuestPreview() {
    AniKansoPreview { HomeScreen(state = HomeState.Guest, onEvent = {}) }
}
