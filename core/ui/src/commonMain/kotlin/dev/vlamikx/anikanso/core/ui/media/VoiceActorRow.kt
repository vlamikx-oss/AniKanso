// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.CoverImage
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.nameIn
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.voiced_by
import org.jetbrains.compose.resources.stringResource

/**
 * The face and the name of who speaks a character, below a poster. It is as tall as a finger needs to [open][onClick] it.
 */
@Composable
internal fun VoiceActorRow(person: PersonCard, nameLanguage: StaffNameLanguage?, onClick: (() -> Unit)?) {
    val name = person.nameIn(nameLanguage)
    val spoken = stringResource(Res.string.voiced_by, name)
    OpenableArea(onClick, Modifier.fillMaxWidth().semantics { contentDescription = spoken }) {
        VoiceActorLayout {
            CoverImage(person.portrait(), contentDescription = null, Modifier.size(FaceSize), CircleShape)
            VoiceActorName(name)
        }
    }
}

@Composable
internal fun VoiceActorPlaceholder() {
    VoiceActorLayout { Placeholder(Modifier.size(FaceSize), CircleShape) }
}

/** The room of the longest name, so that the posters of a row are all as tall as each other. */
@Composable
internal fun VoiceActorRoom() {
    Box(Modifier.clearAndSetSemantics {}) {
        VoiceActorLayout { VoiceActorName(text = "", minLines = NAME_LINES) }
    }
}

@Composable
private fun VoiceActorLayout(content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.heightIn(min = LocalMinimumInteractiveComponentSize.current),
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) { content() }
}

@Composable
private fun VoiceActorName(text: String, minLines: Int = 1) {
    Text(
        text = text,
        overflow = TextOverflow.Ellipsis,
        maxLines = NAME_LINES,
        minLines = minLines,
        style = MaterialTheme.typography.labelMedium,
    )
}

private val FaceSize = 24.dp

/** A name that doesn't fit goes on in a second line before it is cut. */
private const val NAME_LINES = 2
