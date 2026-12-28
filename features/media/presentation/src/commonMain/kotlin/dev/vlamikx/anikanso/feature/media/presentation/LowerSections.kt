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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.motion.Appearing
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.ui.LoadFailureMessage
import dev.vlamikx.anikanso.core.ui.LoadingMessage
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.core.ui.media.MediaPoster
import dev.vlamikx.anikanso.core.ui.media.MediaPosterPlaceholder
import dev.vlamikx.anikanso.core.ui.media.PersonPoster
import dev.vlamikx.anikanso.core.ui.media.PersonPosterPlaceholder
import dev.vlamikx.anikanso.feature.media.domain.MediaSections
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.characters
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_adaptation
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_alternative
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_character
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_compilation
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_contains
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_other
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_parent
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_prequel
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_sequel
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_side_story
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_source
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_spin_off
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relation_summary
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.relations
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.role_background
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.role_main
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.role_supporting
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.staff
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The people and the other titles of the page, which take a request of their own. They ask for it once they are less than
 * a screen below what [scroll] shows, so that they are there when someone arrives. [type] is that of the page's title.
 */
@Composable
internal fun LowerSections(
    content: LowerContent,
    type: MediaType,
    scroll: ScrollState,
    onEvent: (MediaEvent) -> Unit,
    modifier: Modifier = Modifier,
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
        val showsPlaceholders = content.isLoading && !isWaiting
        CharactersCard(content.sections, type, showsPlaceholders)
        StaffCard(content.sections, showsPlaceholders)
        RelationsCard(content.sections, showsPlaceholders, onOpen = { onEvent(MediaEvent.RelationClicked(it)) })
    }
}

@Composable
private fun ColumnScope.CharactersCard(sections: MediaSections?, type: MediaType, showsPlaceholders: Boolean) {
    val characters = sections?.characters
    RowCard(
        title = Res.string.characters,
        items = characters,
        showsPlaceholders = showsPlaceholders,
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
            hasVoiceActors = characters.orEmpty().any { it.voiceActor != null },
        )
    }
}

@Composable
private fun ColumnScope.StaffCard(sections: MediaSections?, showsPlaceholders: Boolean) {
    RowCard(
        title = Res.string.staff,
        items = sections?.staff,
        showsPlaceholders = showsPlaceholders,
        placeholder = { PersonPosterPlaceholder(hasVoiceActors = false) },
    ) { PersonPoster(it.person, sections?.nameLanguage, it.role) }
}

@Composable
private fun ColumnScope.RelationsCard(sections: MediaSections?, showsPlaceholders: Boolean, onOpen: (Int) -> Unit) {
    RowCard(
        title = Res.string.relations,
        items = sections?.relations,
        showsPlaceholders = showsPlaceholders,
        placeholder = { MediaPosterPlaceholder(hasLabel = true) },
    ) { item ->
        MediaPoster(item.media, sections?.titleLanguage, label = stringResource(item.relation.label)) {
            onOpen(item.media.id)
        }
    }
}

/** A row of [items] on a card, or its placeholders while they are null. With none there is no card. */
@Composable
private fun <T : Any> ColumnScope.RowCard(
    title: StringResource,
    items: List<T>?,
    showsPlaceholders: Boolean,
    placeholder: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    item: @Composable (T) -> Unit,
) {
    Appearing(visible = items?.isNotEmpty() ?: showsPlaceholders) {
        SectionCard(title = stringResource(title), modifier = modifier) {
            Swapping(RowContent(items), contentKey = { if (it.items == null) "placeholders" else "items" }) { shown ->
                if (shown.items == null) {
                    PlaceholderRow(placeholder)
                } else {
                    SidewaysRow { items(shown.items) { item(it) } }
                }
            }
        }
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
        modifier = Modifier.toCardEdges(margin).then(modifier),
        contentPadding = PaddingValues(horizontal = margin),
        horizontalArrangement = Arrangement.spacedBy(PosterGap),
        userScrollEnabled = canScroll,
        content = content,
    )
}

private val CharacterRole.label: StringResource
    get() = when (this) {
        CharacterRole.MAIN -> Res.string.role_main
        CharacterRole.SUPPORTING -> Res.string.role_supporting
        CharacterRole.BACKGROUND -> Res.string.role_background
    }

private val MediaRelation.label: StringResource
    get() = when (this) {
        MediaRelation.SOURCE -> Res.string.relation_source
        MediaRelation.ADAPTATION -> Res.string.relation_adaptation
        MediaRelation.PREQUEL -> Res.string.relation_prequel
        MediaRelation.SEQUEL -> Res.string.relation_sequel
        MediaRelation.PARENT -> Res.string.relation_parent
        MediaRelation.SIDE_STORY -> Res.string.relation_side_story
        MediaRelation.SPIN_OFF -> Res.string.relation_spin_off
        MediaRelation.ALTERNATIVE -> Res.string.relation_alternative
        MediaRelation.SUMMARY -> Res.string.relation_summary
        MediaRelation.COMPILATION -> Res.string.relation_compilation
        MediaRelation.CONTAINS -> Res.string.relation_contains
        MediaRelation.CHARACTER -> Res.string.relation_character
        MediaRelation.OTHER -> Res.string.relation_other
    }

private val PosterGap = 12.dp

/** More than fit in the page at its widest. */
private const val PLACEHOLDERS = 10
