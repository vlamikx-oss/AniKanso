// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.CoverImage
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.nameIn

/** The face and the name of who speaks a character, below a poster. */
@Composable
internal fun VoiceActorRow(person: PersonCard, nameLanguage: StaffNameLanguage?) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverImage(person.portrait(), contentDescription = null, Modifier.size(VoiceActorSize), CircleShape)
        VoiceActorName(person.nameIn(nameLanguage))
    }
}

@Composable
internal fun VoiceActorName(text: String, modifier: Modifier = Modifier, minLines: Int = 1) {
    Text(
        text = text,
        modifier = modifier,
        overflow = TextOverflow.Ellipsis,
        maxLines = VOICE_ACTOR_LINES,
        minLines = minLines,
        style = MaterialTheme.typography.labelMedium,
    )
}

internal val VoiceActorSize = 24.dp

/** A name that doesn't fit goes on in a second line before it is cut. */
private const val VOICE_ACTOR_LINES = 2
