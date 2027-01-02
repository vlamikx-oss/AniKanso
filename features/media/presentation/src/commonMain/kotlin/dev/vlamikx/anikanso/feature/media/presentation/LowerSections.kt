// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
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
import dev.vlamikx.anikanso.core.designsystem.motion.Appearing
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.resources.generated.resources.see_all
import dev.vlamikx.anikanso.core.ui.LoadFailureMessage
import dev.vlamikx.anikanso.core.ui.LoadingMessage
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.core.ui.media.MediaPoster
import dev.vlamikx.anikanso.core.ui.media.MediaPosterPlaceholder
import dev.vlamikx.anikanso.core.ui.media.PersonPoster
import dev.vlamikx.anikanso.core.ui.media.PersonPosterPlaceholder
import dev.vlamikx.anikanso.core.ui.media.editEntry
import dev.vlamikx.anikanso.core.ui.media.label
import dev.vlamikx.anikanso.core.ui.withoutMargins
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import dev.vlamikx.anikanso.feature.media.domain.MediaSections
import dev.vlamikx.anikanso.feature.media.domain.SectionStart
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.see_all_of
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/**
 * The people, the other titles and the stats of the page, which take a request of their own. They ask for it once they are less than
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
    unfolded: Unfolded = Unfolded(),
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
        Appearing(content.failure) { failure ->
            LoadFailureMessage(failure, onRetry = { onEvent(MediaEvent.LowerSectionsRetry) })
        }
        // The time left, while AniList asks the app to wait.
        Appearing(visible = isWaiting) { LoadingMessage() }
        val cards = LowerCards(showsPlaceholders = content.isLoading && !isWaiting, canEdit, onEvent)
        CharactersCard(content.sections, type, cards)
        StaffCard(content.sections, cards)
        RelationsCard(content.sections, cards)
        Appearing(content.themeSongs.ifEmpty { null }) { ThemeSongsCard(it, unfolded, onEvent) }
        StatsCard(content.sections?.stats, type, cards.showsPlaceholders)
        RecommendationsCard(content.sections, cards)
    }
}

/**
 * What the cards have in common. [showsPlaceholders] is true while they are loading. Only a Viewer has a Library, so
 * [canEdit] is false for a Guest.
 */
private class LowerCards(
    val showsPlaceholders: Boolean,
    val canEdit: Boolean,
    private val onEvent: (MediaEvent) -> Unit,
) {
    fun seeAll(kind: MediaListKind) = onEvent(MediaEvent.SeeAllClicked(kind))

    fun open(mediaId: Int) = onEvent(MediaEvent.TitleClicked(mediaId))

    fun open(person: PersonCard) = onEvent(MediaEvent.PersonClicked(person.kind, person.id))

    fun edit(mediaId: Int) = onEvent(MediaEvent.EditEntryClicked(mediaId))
}

@Composable
private fun ColumnScope.CharactersCard(sections: MediaSections?, type: MediaType, cards: LowerCards) {
    val characters = sections?.characters
    RowCard(
        kind = MediaListKind.CHARACTERS,
        start = characters,
        cards = cards,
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
            onVoiceActorClick = { item.voiceActor?.let(cards::open) },
            onClick = { cards.open(item.character) },
        )
    }
}

@Composable
private fun ColumnScope.StaffCard(sections: MediaSections?, cards: LowerCards) {
    RowCard(
        kind = MediaListKind.STAFF,
        start = sections?.staff,
        cards = cards,
        placeholder = { PersonPosterPlaceholder(hasVoiceActors = false) },
    ) { PersonPoster(it.person, sections?.nameLanguage, it.role) { cards.open(it.person) } }
}

@Composable
private fun ColumnScope.RelationsCard(sections: MediaSections?, cards: LowerCards) {
    RowCard(
        kind = MediaListKind.RELATIONS,
        start = sections?.relations,
        cards = cards,
        placeholder = { MediaPosterPlaceholder(hasLabel = true) },
    ) { TitlePoster(it.media, sections?.titleLanguage, it.relation, cards) }
}

@Composable
private fun ColumnScope.RecommendationsCard(sections: MediaSections?, cards: LowerCards) {
    RowCard(
        kind = MediaListKind.RECOMMENDATIONS,
        start = sections?.recommendations,
        cards = cards,
        placeholder = { MediaPosterPlaceholder() },
    ) {
        TitlePoster(
            media = it,
            titleLanguage = sections?.titleLanguage,
            relation = null,
            cards = cards,
            modifier = Modifier.testTag(TestTags.RECOMMENDATION),
        )
    }
}

@Composable
private fun TitlePoster(
    media: MediaCard,
    titleLanguage: TitleLanguage?,
    relation: MediaRelation?,
    cards: LowerCards,
    modifier: Modifier = Modifier,
) {
    val edit = editEntry(cards.canEdit) { cards.edit(media.id) }
    MediaPoster(
        media = media,
        titleLanguage = titleLanguage,
        modifier = modifier,
        label = relation?.let { stringResource(it.label) },
        contextMenu = listOfNotNull(edit).toImmutableList(),
        longPress = edit,
    ) { cards.open(media.id) }
}

/**
 * The [start] of the list [kind] in a row on a card, or its placeholders while it is null. With nothing in it there is no
 * card. The title has a button to the whole list when that is longer.
 */
@Composable
private fun <T : Any> ColumnScope.RowCard(
    kind: MediaListKind,
    start: SectionStart<T>?,
    cards: LowerCards,
    placeholder: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    item: @Composable (T) -> Unit,
) {
    Appearing(visible = start?.items?.isNotEmpty() ?: cards.showsPlaceholders) {
        val title = stringResource(kind.title)
        SectionCard(
            title = title,
            modifier = modifier,
            action = {
                if (start?.hasMore == true) {
                    SeeAllButton(title, onClick = { cards.seeAll(kind) })
                } else {
                    // The room of the button, so that nothing moves when it comes.
                    Spacer(Modifier.height(LocalMinimumInteractiveComponentSize.current))
                }
            },
        ) {
            Swapping(
                state = RowContent(start?.items),
                contentKey = { if (it.items == null) "placeholders" else "items" },
            ) { shown ->
                if (shown.items == null) {
                    PlaceholderRow(placeholder)
                } else {
                    SidewaysRow { items(shown.items) { item(it) } }
                }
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

/** The [items] of a row, or null while they are still to come. */
private data class RowContent<T>(val items: List<T>?)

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
        modifier = Modifier.withoutMargins(margin).then(modifier),
        contentPadding = PaddingValues(horizontal = margin),
        horizontalArrangement = Arrangement.spacedBy(PosterGap),
        userScrollEnabled = canScroll,
        content = content,
    )
}

private val PosterGap = 12.dp

/** More than fit in the page at its widest. */
private const val PLACEHOLDERS = 10
