// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.ContextMenuItem
import dev.vlamikx.anikanso.core.designsystem.motion.Appearing
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.resources.generated.resources.edit_entry
import dev.vlamikx.anikanso.core.resources.generated.resources.see_all
import dev.vlamikx.anikanso.core.ui.LoadFailureMessage
import dev.vlamikx.anikanso.core.ui.LoadingMessage
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.core.ui.media.MediaPoster
import dev.vlamikx.anikanso.core.ui.media.MediaPosterPlaceholder
import dev.vlamikx.anikanso.core.ui.media.PersonPoster
import dev.vlamikx.anikanso.core.ui.media.PersonPosterPlaceholder
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import dev.vlamikx.anikanso.feature.media.domain.MediaSections
import dev.vlamikx.anikanso.feature.media.domain.SectionStart
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.see_all_of
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/**
 * The people and the other titles of the page, which take a request of their own. They ask for it once they are less than
 * a screen below what [scroll] shows, so that they are there when someone arrives. [type] is that of the page's title,
 * and [canEdit] is for a Viewer, who has a Library.
 */
@Composable
internal fun LowerSections(
    content: LowerContent,
    type: MediaType,
    scroll: ScrollState,
    onEvent: (MediaEvent) -> Unit,
    modifier: Modifier = Modifier,
    canEdit: Boolean = false,
) {
    var isNear by remember { mutableStateOf(false) }
    Column(
        modifier = modifier.onGloballyPositioned {
            if (!isNear && it.positionInRoot().y <= 2 * scroll.viewportSize) {
                isNear = true
                onEvent(MediaEvent.LowerSectionsNear)
            }
        },
        verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
    ) {
        val wait by LocalAniListCountdown.current.collectAsState(initial = null)
        val isWaiting = content.isLoading && wait != null
        Appearing(visible = content.failure != null) {
            content.failure?.let { LoadFailureMessage(it, onRetry = { onEvent(MediaEvent.LowerSectionsRetry) }) }
        }
        // The time left, while AniList asks the app to wait.
        Appearing(visible = isWaiting) { LoadingMessage() }
        val showsPlaceholders = content.isLoading && !isWaiting
        val open = LowerSectionActions(canEdit, onEvent)
        CharactersCard(content.sections, type, showsPlaceholders, open)
        StaffCard(content.sections, showsPlaceholders, open)
        RelationsCard(content.sections, showsPlaceholders, open)
        RecommendationsCard(content.sections, showsPlaceholders, open)
    }
}

/** What the cards can do. A title's entry in the Library can only be edited by a Viewer, so [canEdit] is false for a Guest. */
private class LowerSectionActions(val canEdit: Boolean, private val onEvent: (MediaEvent) -> Unit) {
    fun seeAll(kind: MediaListKind) = onEvent(MediaEvent.SeeAllClicked(kind))

    fun open(mediaId: Int) = onEvent(MediaEvent.TitleClicked(mediaId))

    fun edit(mediaId: Int) = onEvent(MediaEvent.EditEntryClicked(mediaId))
}

@Composable
private fun ColumnScope.CharactersCard(
    sections: MediaSections?,
    type: MediaType,
    showsPlaceholders: Boolean,
    actions: LowerSectionActions,
) {
    val characters = sections?.characters
    RowCard(
        kind = MediaListKind.CHARACTERS,
        start = characters,
        showsPlaceholders = showsPlaceholders,
        actions = actions,
        // Nobody speaks the characters of a manga.
        placeholder = { PersonPosterPlaceholder(hasVoiceActors = type == MediaType.ANIME) },
        modifier = Modifier.testTag(TestTags.CHARACTERS),
    ) { item ->
        PersonPoster(
            person = item.character,
            nameLanguage = sections?.nameLanguage,
            role = item.role?.let { stringResource(it.label) },
            modifier = Modifier.testTag(TestTags.CHARACTER),
            voiceActor = item.voiceActor,
            hasVoiceActors = characters?.items.orEmpty().any { it.voiceActor != null },
        )
    }
}

@Composable
private fun ColumnScope.StaffCard(
    sections: MediaSections?,
    showsPlaceholders: Boolean,
    actions: LowerSectionActions,
) {
    RowCard(
        kind = MediaListKind.STAFF,
        start = sections?.staff,
        showsPlaceholders = showsPlaceholders,
        actions = actions,
        placeholder = { PersonPosterPlaceholder(hasVoiceActors = false) },
    ) { PersonPoster(it.person, sections?.nameLanguage, it.role) }
}

@Composable
private fun ColumnScope.RelationsCard(
    sections: MediaSections?,
    showsPlaceholders: Boolean,
    actions: LowerSectionActions,
) {
    RowCard(
        kind = MediaListKind.RELATIONS,
        start = sections?.relations,
        showsPlaceholders = showsPlaceholders,
        actions = actions,
        placeholder = { MediaPosterPlaceholder(hasLabel = true) },
    ) { TitlePoster(it.media, sections?.titleLanguage, it.relation, actions) }
}

@Composable
private fun ColumnScope.RecommendationsCard(
    sections: MediaSections?,
    showsPlaceholders: Boolean,
    actions: LowerSectionActions,
) {
    RowCard(
        kind = MediaListKind.RECOMMENDATIONS,
        start = sections?.recommendations,
        showsPlaceholders = showsPlaceholders,
        actions = actions,
        placeholder = { MediaPosterPlaceholder() },
    ) { TitlePoster(it, sections?.titleLanguage, relation = null, actions) }
}

@Composable
private fun TitlePoster(
    media: MediaCard,
    titleLanguage: TitleLanguage?,
    relation: MediaRelation?,
    actions: LowerSectionActions,
) {
    val edit = editEntry(actions.canEdit) { actions.edit(media.id) }
    MediaPoster(
        media = media,
        titleLanguage = titleLanguage,
        label = relation?.let { stringResource(it.label) },
        contextMenu = listOfNotNull(edit).toImmutableList(),
        longPress = edit,
    ) { actions.open(media.id) }
}

/** Opens the sheet of a title's entry, which only a Viewer has. */
@Composable
internal fun editEntry(canEdit: Boolean, onEdit: () -> Unit): ContextMenuItem? =
    if (canEdit) ContextMenuItem(stringResource(SharedRes.string.edit_entry), onEdit) else null

/**
 * The [start] of the list [kind] in a row on a card, or its placeholders while it is null. With nothing in it there is no
 * card. The title has a button to the whole list when that is longer.
 */
@Composable
private fun <T : Any> ColumnScope.RowCard(
    kind: MediaListKind,
    start: SectionStart<T>?,
    showsPlaceholders: Boolean,
    actions: LowerSectionActions,
    placeholder: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    item: @Composable (T) -> Unit,
) {
    Appearing(visible = start?.items?.isNotEmpty() ?: showsPlaceholders) {
        val title = stringResource(kind.title)
        SectionCard(
            title = title,
            modifier = modifier,
            action = { if (start?.hasMore == true) SeeAllButton(title, onClick = { actions.seeAll(kind) }) },
        ) {
            Swapping(start, contentKey = { if (it == null) "placeholders" else "items" }) { shown ->
                if (shown == null) PlaceholderRow(placeholder) else SidewaysRow { items(shown.items) { item(it) } }
            }
        }
    }
}

/** A page has several of these, so a screen reader also hears of [what]. */
@Composable
private fun SeeAllButton(what: String, onClick: () -> Unit) {
    val spoken = stringResource(Res.string.see_all_of, what)
    TextButton(onClick, Modifier.pointerHoverIcon(PointerIcon.Hand).semantics { contentDescription = spoken }) {
        Text(stringResource(SharedRes.string.see_all), Modifier.clearAndSetSemantics {})
    }
}

@Composable
private fun PlaceholderRow(placeholder: @Composable () -> Unit) {
    SidewaysRow(
        // A screen reader hears that something is loading, once.
        modifier = Modifier.clearAndSetSemantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
        canScroll = false,
    ) { items(PLACEHOLDERS) { placeholder() } }
}

@Composable
private fun SidewaysRow(modifier: Modifier = Modifier, canScroll: Boolean = true, content: LazyListScope.() -> Unit) {
    val margin = AniKansoTheme.spacing.medium
    LazyRow(
        modifier = Modifier.toCardEdges(margin).then(modifier),
        contentPadding = PaddingValues(horizontal = margin),
        horizontalArrangement = Arrangement.spacedBy(PosterGap),
        userScrollEnabled = canScroll,
        content = content,
    )
}

private val PosterGap = 12.dp

/** More than fit in the page at its widest. */
private const val PLACEHOLDERS = 10
