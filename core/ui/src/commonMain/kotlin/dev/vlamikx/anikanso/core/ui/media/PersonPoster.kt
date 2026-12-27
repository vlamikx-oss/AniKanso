// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import dev.vlamikx.anikanso.core.designsystem.component.WrappingRow
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.nameIn
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.voiced_by
import org.jetbrains.compose.resources.stringResource

/**
 * A character or a staff member in a row that scrolls sideways: the portrait, the name in [nameLanguage] and their
 * [role]. In a row that [has voice actors][hasVoiceActors], the face and the name of the [voiceActor] are below, or the
 * room for them, so that the posters of a row are all as tall as each other.
 *
 * Without [onClick] it does nothing, but the keyboard still reaches it, so that it can walk along the row.
 */
@Composable
fun PersonPoster(
    person: PersonCard,
    nameLanguage: StaffNameLanguage?,
    role: String?,
    modifier: Modifier = Modifier,
    voiceActor: PersonCard? = null,
    hasVoiceActors: Boolean = voiceActor != null,
    onClick: (() -> Unit)? = null,
) {
    val name = person.nameIn(nameLanguage)
    // On the poster itself: where the window cuts it off, its texts may be outside, and it would have no name.
    val spoken = listOfNotNull(
        name,
        role,
        voiceActor?.let { stringResource(Res.string.voiced_by, it.nameIn(nameLanguage)) },
    ).joinToString()
    OpenableArea(onClick, modifier.semantics { contentDescription = spoken }) {
        PersonPosterLayout(
            portrait = {
                CoverImage(person.portrait(), contentDescription = null, Modifier.fillMaxSize(), PortraitShape)
            },
            texts = {
                PersonPosterName(name)
                role?.let { PersonPosterRole(it) }
            },
            voiceActor = if (hasVoiceActors) {
                { voiceActor?.let { VoiceActor(it, nameLanguage) } }
            } else {
                null
            },
        )
    }
}

/** What a [PersonPoster] leaves room for while its row is loading. */
@Composable
fun PersonPosterPlaceholder(hasVoiceActors: Boolean, modifier: Modifier = Modifier) {
    PersonPosterLayout(
        modifier = modifier,
        portrait = { Placeholder(Modifier.fillMaxSize(), PortraitShape) },
        texts = {
            Placeholder(Modifier.padding(top = AniKansoTheme.spacing.extraSmall).size(width = 80.dp, height = 12.dp))
            Placeholder(Modifier.padding(top = AniKansoTheme.spacing.small).size(width = 48.dp, height = 10.dp))
        },
        voiceActor = if (hasVoiceActors) {
            { Placeholder(Modifier.size(VoiceActorSize)) }
        } else {
            null
        },
    )
}

@Composable
private fun PersonPosterLayout(
    portrait: @Composable () -> Unit,
    texts: @Composable () -> Unit,
    voiceActor: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.width(PersonPosterWidth),
        verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(PORTRAIT_RATIO)) { portrait() }
        Box {
            // The most lines there can be, so that the role follows a short name at once, and nothing below moves.
            Column(Modifier.clearAndSetSemantics {}) {
                PersonPosterName(text = "", minLines = TEXT_LINES)
                PersonPosterRole(text = "", minLines = TEXT_LINES)
            }
            Column { texts() }
        }
        if (voiceActor != null) {
            Box(Modifier.heightIn(min = VoiceActorSize), contentAlignment = Alignment.CenterStart) {
                // As tall as the longest name, so that the faces of a row are level.
                VoiceActorName(text = "", Modifier.clearAndSetSemantics {}, minLines = TEXT_LINES)
                voiceActor()
            }
        }
    }
}

@Composable
private fun PersonPosterName(text: String, minLines: Int = 1) {
    Text(
        text = text,
        overflow = TextOverflow.Ellipsis,
        maxLines = TEXT_LINES,
        minLines = minLines,
        style = MaterialTheme.typography.titleSmall,
    )
}

@Composable
private fun PersonPosterRole(text: String, minLines: Int = 1) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        overflow = TextOverflow.Ellipsis,
        maxLines = TEXT_LINES,
        minLines = minLines,
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
private fun VoiceActor(person: PersonCard, nameLanguage: StaffNameLanguage?) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverImage(person.portrait(), contentDescription = null, Modifier.size(VoiceActorSize), CircleShape)
        VoiceActorName(person.nameIn(nameLanguage))
    }
}

@Composable
private fun VoiceActorName(text: String, modifier: Modifier = Modifier, minLines: Int = 1) {
    Text(
        text = text,
        modifier = modifier,
        overflow = TextOverflow.Ellipsis,
        maxLines = TEXT_LINES,
        minLines = minLines,
        style = MaterialTheme.typography.labelMedium,
    )
}

private val PersonPosterWidth = 104.dp
private val VoiceActorSize = 24.dp
private const val PORTRAIT_RATIO = 3f / 4f
private const val TEXT_LINES = 2

/** Characters with a voice actor, one without, one with a long name, and one still loading; then staff. */
@FormFactorPreviews
@Composable
internal fun PersonPosterPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            WrappingRow(Modifier.padding(AniKansoTheme.spacing.medium)) {
                PreviewPeople.forEachIndexed { index, person ->
                    PersonPoster(
                        person = person,
                        nameLanguage = null,
                        role = "Main",
                        voiceActor = PreviewPeople.first().takeIf { index != 1 },
                        hasVoiceActors = true,
                    )
                }
                PersonPosterPlaceholder(hasVoiceActors = true)
                PersonPoster(PreviewPeople.first(), nameLanguage = null, role = "Key Animation (eps 3, 7, 12)")
                PersonPosterPlaceholder(hasVoiceActors = false)
            }
        }
    }
}
