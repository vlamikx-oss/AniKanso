// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import dev.vlamikx.anikanso.core.designsystem.component.LoginPage
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.guest_line
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.guest_title
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.library_title
import org.jetbrains.compose.resources.stringResource

/** The Library: the login card for a Guest. */
// `TopAppBar` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LibraryScreen(state: LibraryState, onEvent: (LibraryEvent) -> Unit, modifier: Modifier = Modifier) {
    ScreenScaffold(
        modifier = modifier.testTag(TestTags.SCREEN),
        topBar = { TopAppBar(title = { Text(stringResource(Res.string.library_title)) }) },
    ) { contentPadding ->
        when (state) {
            LibraryState.Guest -> LoginPage(
                title = stringResource(Res.string.guest_title),
                line = stringResource(Res.string.guest_line),
                onLogIn = { onEvent(LibraryEvent.LogInClicked) },
                contentPadding = contentPadding,
            )

            LibraryState.Viewer -> Unit
        }
    }
}

@FormFactorPreviews
@Composable
internal fun LibraryGuestPreview() {
    AniKansoPreview { LibraryScreen(state = LibraryState.Guest, onEvent = {}) }
}
