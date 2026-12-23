// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.anilist_wait
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * A spinner, centred where the content would be, for a screen with nothing to show yet. While AniList asks the app to
 * wait, the time left counts down under it (ADR-0073). [content] says between the two what the wait is for, where a spinner
 * alone doesn't.
 *
 * In inspection mode, as in a preview, the spinner stands still. Capture a screenshot of it with `inspectionMode = true`:
 * a capture waits for animations to end, and this one never does.
 */
@Composable
fun LoadingMessage(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit = {}) {
    val wait by LocalAniListCountdown.current.collectAsState(initial = null)
    SpinnerWithWait(wait, modifier, content)
}

@Composable
private fun SpinnerWithWait(
    wait: Duration?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    Column(
        modifier = modifier.fillMaxSize().padding(AniKansoTheme.spacing.large),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (LocalInspectionMode.current) {
            CircularProgressIndicator(progress = { STILL_PROGRESS })
        } else {
            CircularProgressIndicator()
        }
        content()
        if (wait != null) {
            Text(
                text = stringResource(Res.string.anilist_wait, wait.minutesAndSeconds()),
                modifier = Modifier.padding(top = AniKansoTheme.spacing.medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

private const val STILL_PROGRESS = 0.7f

/** Such as "0:42". */
private fun Duration.minutesAndSeconds(): String =
    toComponents { minutes, seconds, _ -> "$minutes:${seconds.toString().padStart(2, '0')}" }

@FormFactorPreviews
@Composable
internal fun LoadingMessagePreview() {
    AniKansoPreview {
        Surface { SpinnerWithWait(wait = 42.seconds) }
    }
}
