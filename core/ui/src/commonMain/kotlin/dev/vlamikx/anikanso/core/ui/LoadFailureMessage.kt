// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.load_failure_network
import dev.vlamikx.anikanso.core.resources.generated.resources.load_failure_not_found
import dev.vlamikx.anikanso.core.resources.generated.resources.load_failure_retry
import dev.vlamikx.anikanso.core.resources.generated.resources.load_failure_server
import dev.vlamikx.anikanso.core.resources.generated.resources.load_failure_unknown
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Tells the user that loading failed and lets them try again. [title] says what couldn't be loaded, and the line
 * under it says why, from [failure].
 */
@Composable
fun LoadFailureMessage(title: String, failure: LoadFailure, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(
            text = stringResource(failure.reason),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onRetry) {
            Text(stringResource(Res.string.load_failure_retry))
        }
    }
}

private val LoadFailure.reason: StringResource
    get() = when (this) {
        LoadFailure.Network -> Res.string.load_failure_network
        LoadFailure.Server -> Res.string.load_failure_server
        LoadFailure.NotFound -> Res.string.load_failure_not_found
        LoadFailure.Unknown -> Res.string.load_failure_unknown
    }
