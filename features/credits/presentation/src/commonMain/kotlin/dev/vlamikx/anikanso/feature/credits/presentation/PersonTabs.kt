// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import dev.vlamikx.anikanso.core.designsystem.component.StateMessage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.movingItem
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.core.resources.generated.resources.not_on_anilist
import dev.vlamikx.anikanso.core.ui.LoadFailureMessage
import dev.vlamikx.anikanso.core.ui.LoadingMessage
import dev.vlamikx.anikanso.core.ui.media.MediaPoster
import dev.vlamikx.anikanso.core.ui.media.MediaPosterPlaceholder
import dev.vlamikx.anikanso.core.ui.media.PersonPoster
import dev.vlamikx.anikanso.core.ui.media.PersonPosterPlaceholder
import dev.vlamikx.anikanso.core.ui.media.editEntry
import dev.vlamikx.anikanso.core.ui.media.label
import dev.vlamikx.anikanso.core.ui.paging.PagedContent
import dev.vlamikx.anikanso.core.ui.paging.listEnd
import dev.vlamikx.anikanso.core.ui.paging.toContent
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia.Part
import dev.vlamikx.anikanso.feature.credits.domain.PlayedCharacter
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.characters_empty
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.media_empty
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/** What every tab of a page needs. While AniList asks the app to wait, it [is waiting][isWaiting]. */
internal class TabContext(val state: PersonState, val isWaiting: Boolean, val onEvent: (PersonEvent) -> Unit)

internal fun LazyGridScope.infoTab(tab: TabContext) {
    val state = tab.state
    val info = state.info
    when {
        info != null -> wide("info") {
            InfoCard(state.kind, info, state.unfolded, tab.onEvent, Modifier.testTag(TestTags.INFO))
        }

        state.missing != null -> wide("missing") { MissingMessage(state.missing, tab.onEvent) }

        tab.isWaiting -> wide("waiting") { LoadingMessage() }

        else -> wide("info-placeholder") { InfoCardPlaceholder() }
    }
}

internal fun LazyGridScope.mediaTab(media: LazyPagingItems<PersonMedia>, tab: TabContext) {
    val content = media.loadState.toContent(media.itemCount)
    if (content is PagedContent.Items) {
        items(media.itemCount, key = media.itemKey { it.position }) { index ->
            media[index]?.let { TitlePoster(it, tab.state, tab.onEvent, movingItem(MaterialTheme.motionScheme)) }
        }
        listEnd(content.end, onRetry = media::retry)
    } else {
        withoutItems(content, media::retry, tab) { modifier ->
            MediaPosterPlaceholder(
                modifier,
                hasLabel = true,
                hasVoiceActor = tab.state.kind == PersonKind.CHARACTER,
                fillsWidth = true,
            )
        }
    }
}

internal fun LazyGridScope.charactersTab(characters: LazyPagingItems<PlayedCharacter>, tab: TabContext) {
    val content = characters.loadState.toContent(characters.itemCount)
    if (content is PagedContent.Items) {
        // Not the keys of the titles, which would be taken for the same items.
        items(characters.itemCount, key = characters.itemKey { "character-${it.position}" }) { index ->
            characters[index]?.let {
                CharacterPoster(it, tab.state, tab.onEvent, movingItem(MaterialTheme.motionScheme))
            }
        }
        listEnd(content.end, onRetry = characters::retry)
    } else {
        withoutItems(content, characters::retry, tab) { modifier ->
            PersonPosterPlaceholder(hasVoiceActors = false, modifier, fillsWidth = true)
        }
    }
}

/** Why a list shows none of its items, or its [placeholder]s. */
private fun LazyGridScope.withoutItems(
    content: PagedContent,
    onRetry: () -> Unit,
    tab: TabContext,
    placeholder: @Composable (Modifier) -> Unit,
) {
    val missing = tab.state.missing
    when {
        // The first items come with the Info, so the list itself doesn't know why there are none.
        missing != null -> wide("missing") { MissingMessage(missing, tab.onEvent) }

        content is PagedContent.Failed -> wide("list-failed") { LoadFailureMessage(content.failure, onRetry) }

        content is PagedContent.Empty -> wide("list-empty") {
            val isMedia = tab.state.tab == PersonTab.Media
            val text = if (isMedia) Res.string.media_empty else Res.string.characters_empty
            StateMessage(icon = null, stringResource(text))
        }

        tab.isWaiting -> wide("waiting") { LoadingMessage() }

        else -> items(PLACEHOLDERS, key = { "placeholder-$it" }) {
            placeholder(movingItem(MaterialTheme.motionScheme).loading(isSpoken = it == 0))
        }
    }
}

/** An item as wide as the page. It fades in and out as the tabs change. */
private fun LazyGridScope.wide(key: String, content: @Composable () -> Unit) =
    item(key = key, span = { GridItemSpan(maxLineSpan) }) {
        Box(movingItem(MaterialTheme.motionScheme)) { content() }
    }

@Composable
private fun TitlePoster(
    item: PersonMedia,
    state: PersonState,
    onEvent: (PersonEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val voiceActor = (item.part as? Part.Character)?.voiceActor
    val edit = editEntry(state.canEdit) { onEvent(PersonEvent.EditEntryClicked(item.media.id)) }
    MediaPoster(
        media = item.media,
        titleLanguage = state.titleLanguage,
        modifier = modifier.testTag(TestTags.MEDIA_ITEM),
        label = item.label(),
        labelLines = ROLE_LINES,
        voiceActor = voiceActor,
        nameLanguage = state.nameLanguage,
        contextMenu = listOfNotNull(edit).toImmutableList(),
        longPress = edit,
        fillsWidth = true,
        onVoiceActorClick = { voiceActor?.let { onEvent(PersonEvent.PersonClicked(it.kind, it.id)) } },
        onClick = { onEvent(PersonEvent.TitleClicked(item.media.id)) },
    )
}

/** What the person was there. That a studio made it is no news, so it says what the title is. */
@Composable
private fun PersonMedia.label(): String? = when (val part = part) {
    is Part.Character -> part.role?.let { stringResource(it.label) }
    is Part.Staff -> part.roles.joinToString().ifEmpty { null }
    Part.Studio -> media.format?.let { stringResource(it.label) }
}

@Composable
private fun CharacterPoster(
    item: PlayedCharacter,
    state: PersonState,
    onEvent: (PersonEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    PersonPoster(
        person = item.character,
        nameLanguage = state.nameLanguage,
        role = item.title?.shownIn(state.titleLanguage),
        modifier = modifier.testTag(TestTags.CHARACTER_ITEM),
        fillsWidth = true,
        onClick = { onEvent(PersonEvent.PersonClicked(item.character.kind, item.character.id)) },
    )
}

/** A few lines of them in most windows. */
private const val PLACEHOLDERS = 12

/** Someone may have done several things on a title, and only here are they all named. */
private const val ROLE_LINES = 4

/** Someone that AniList doesn't have comes with no "Retry": it would say the same again. */
@Composable
internal fun MissingMessage(missing: Missing, onEvent: (PersonEvent) -> Unit, modifier: Modifier = Modifier) {
    when (missing) {
        Missing.NotFound ->
            StateMessage(AppIcons.Error, stringResource(SharedRes.string.not_on_anilist), modifier)

        is Missing.Failed ->
            LoadFailureMessage(missing.failure, onRetry = { onEvent(PersonEvent.Retry) }, modifier)
    }
}
