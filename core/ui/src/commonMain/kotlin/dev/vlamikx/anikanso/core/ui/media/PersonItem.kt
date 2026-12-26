// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.CoverImage
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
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
 * A character or a staff member on a card as wide as its column: the portrait, the name in [nameLanguage] and their
 * [role]. The [voiceActor], if there is one, faces them from the other end, with the [language][voiceActorLanguage]
 * they speak under the name. With large text the voice actor is below instead.
 *
 * The two are apart for a click, the keyboard and a screen reader. Without [onClick] or [onVoiceActorClick] that one does
 * nothing, but the keyboard still reaches it, so that it can walk through the list.
 */
@Composable
fun PersonItem(
    person: PersonCard,
    nameLanguage: StaffNameLanguage?,
    role: String?,
    modifier: Modifier = Modifier,
    voiceActor: PersonCard? = null,
    voiceActorLanguage: String? = null,
    onClick: (() -> Unit)? = null,
    onVoiceActorClick: (() -> Unit)? = null,
) {
    val name = person.nameIn(nameLanguage)
    PersonItemLayout(
        modifier = modifier,
        person = { inside ->
            Side(
                person,
                name,
                role,
                listOfNotNull(name, role).joinToString(),
                onClick,
                inside,
                isMirrored = false,
            )
        },
        voiceActor = voiceActor?.let { actor ->
            { inside ->
                val actorName = actor.nameIn(nameLanguage)
                val spoken = listOfNotNull(stringResource(Res.string.voiced_by, actorName), voiceActorLanguage)
                Side(
                    actor,
                    actorName,
                    voiceActorLanguage,
                    spoken.joinToString(),
                    onVoiceActorClick,
                    inside,
                    isMirrored = true,
                )
            }
        },
    )
}

/** What a [PersonItem] leaves room for while its list is loading. */
@Composable
fun PersonItemPlaceholder(hasVoiceActor: Boolean, modifier: Modifier = Modifier) {
    PersonItemLayout(
        modifier = modifier,
        person = { inside -> SidePlaceholder(inside, isMirrored = false) },
        voiceActor = if (hasVoiceActor) {
            { inside -> SidePlaceholder(inside, isMirrored = true) }
        } else {
            null
        },
    )
}

@Composable
private fun PersonItemLayout(
    person: @Composable (Modifier) -> Unit,
    voiceActor: (@Composable (Modifier) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    ItemCard(modifier.fillMaxWidth()) {
        if (LocalDensity.current.fontScale >= LARGE_TEXT) {
            Column {
                person(Modifier.fillMaxWidth())
                voiceActor?.invoke(Modifier.fillMaxWidth())
            }
        } else {
            // Both are as tall as the card, however many lines the names take.
            Row(Modifier.height(IntrinsicSize.Min)) {
                person(Modifier.weight(1f).fillMaxHeight())
                voiceActor?.invoke(Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

/** One of the two people. A [mirrored][isMirrored] one has the portrait at the end of the card. */
@Composable
private fun Side(
    person: PersonCard,
    name: String,
    line: String?,
    spoken: String,
    onClick: (() -> Unit)?,
    modifier: Modifier,
    isMirrored: Boolean,
) {
    // On the area itself: where the window cuts it off, its texts may be outside, and it would have no name.
    OpenableArea(onClick, modifier.semantics { contentDescription = spoken }) {
        SideLayout(
            isMirrored = isMirrored,
            portrait = {
                CoverImage(person.portrait(), contentDescription = null, Modifier.size(PortraitSize), PortraitShape)
            },
            texts = {
                val align = if (isMirrored) TextAlign.End else TextAlign.Start
                Text(
                    text = name,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = TEXT_LINES,
                    textAlign = align,
                    style = MaterialTheme.typography.titleSmall,
                )
                line?.let {
                    Text(
                        text = it,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = TEXT_LINES,
                        textAlign = align,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            },
        )
    }
}

@Composable
private fun SidePlaceholder(modifier: Modifier, isMirrored: Boolean) {
    SideLayout(
        modifier = modifier,
        isMirrored = isMirrored,
        portrait = { Placeholder(Modifier.size(PortraitSize), PortraitShape) },
        texts = {
            Placeholder(Modifier.size(width = 72.dp, height = 12.dp))
            Placeholder(Modifier.padding(top = AniKansoTheme.spacing.small).size(width = 48.dp, height = 10.dp))
        },
    )
}

@Composable
private fun SideLayout(
    isMirrored: Boolean,
    portrait: @Composable () -> Unit,
    texts: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxSize().padding(AniKansoTheme.spacing.small),
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (!isMirrored) portrait()
        Column(
            modifier = Modifier.weight(1f),
            horizontalAlignment = if (isMirrored) Alignment.End else Alignment.Start,
        ) { texts() }
        if (isMirrored) portrait()
    }
}

/** Between the cards of a list of these, which are low and many. */
val PersonItemGap = 8.dp

private val PortraitSize = DpSize(width = 60.dp, height = 80.dp)
private const val TEXT_LINES = 2

/** From this font scale on, two names don't fit beside each other on a phone. */
private const val LARGE_TEXT = 1.5f

/** Characters with a voice actor, with a long name and without a voice actor; staff; and one of each still loading. */
@FormFactorPreviews
@Composable
internal fun PersonItemPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            AdaptiveGrid(
                contentPadding = PaddingValues(AniKansoTheme.spacing.medium),
                lineGap = PersonItemGap,
            ) {
                items(PreviewPeople) { person ->
                    PersonItem(
                        person = person,
                        nameLanguage = null,
                        role = "Supporting",
                        voiceActor = PreviewPeople.first().takeIf { person != PreviewPeople.last() },
                        voiceActorLanguage = "Japanese",
                    )
                }
                item { PersonItemPlaceholder(hasVoiceActor = true) }
                item { PersonItem(PreviewPeople.first(), nameLanguage = null, role = "Key Animation (eps 3, 7, 12)") }
                item { PersonItemPlaceholder(hasVoiceActor = false) }
            }
        }
    }
}
