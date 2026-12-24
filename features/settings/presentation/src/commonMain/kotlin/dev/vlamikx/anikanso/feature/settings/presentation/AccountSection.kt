// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.CoverImage
import dev.vlamikx.anikanso.core.designsystem.component.LapsedBanner
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.blur_adult_covers
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.kept_without_keyring
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.log_out
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.logged_in_as
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.more_on_anilist
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.name_family_first
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.name_given_first
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.name_native
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.name_order
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.options_logged_out
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.options_offline
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.score_format
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.score_format_line
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.score_out_of_10
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.score_out_of_100
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.score_out_of_10_decimal
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.score_smileys
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.score_stars
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.settings_account
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.show_adult_content
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.title_english
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.title_language
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.title_native
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.title_romaji
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Who is logged in, and what they chose on AniList. "Blur adult covers" is a Setting of this device, so it can be changed
 * at any time. It is here because it only matters while adult content shows.
 */
@Composable
internal fun AccountSection(viewer: ViewerState, blurAdultCovers: Boolean, onEvent: (SettingsEvent) -> Unit) {
    val options = viewer.options
    val enabled = viewer.lock == null
    val pick = { option: ViewerOption -> onEvent(SettingsEvent.OptionPicked(option)) }
    SettingsSection(stringResource(Res.string.settings_account)) {
        LoggedInAs(viewer)
        viewer.lock?.let { OptionsLockLine(it, onLogIn = { onEvent(SettingsEvent.LogInClicked) }) }
        InlineChoices(
            label = stringResource(Res.string.title_language),
            choices = TitleLanguage.entries.filter { it.plain == it }
                .map { Choice(it, stringResource(it.label)) }.toImmutableList(),
            picked = options.titleLanguage.plain,
            onPick = { pick(ViewerOption.Titles(it)) },
            enabled = enabled,
        )
        InlineChoices(
            label = stringResource(Res.string.name_order),
            choices = StaffNameLanguage.entries.map { Choice(it, stringResource(it.label)) }.toImmutableList(),
            picked = options.staffNameLanguage,
            onPick = { pick(ViewerOption.Names(it)) },
            enabled = enabled,
        )
        MenuChoices(
            label = stringResource(Res.string.score_format),
            choices = ScoreFormat.entries.map { Choice(it, stringResource(it.label)) }.toImmutableList(),
            picked = options.scoreFormat,
            onPick = { pick(ViewerOption.Scores(it)) },
            line = stringResource(Res.string.score_format_line),
            enabled = enabled,
        )
        SwitchRow(
            label = stringResource(Res.string.show_adult_content),
            checked = options.displayAdultContent,
            onCheckedChange = { pick(ViewerOption.AdultContent(it)) },
            enabled = enabled,
        )
        if (options.displayAdultContent) {
            SwitchRow(
                label = stringResource(Res.string.blur_adult_covers),
                checked = blurAdultCovers,
                onCheckedChange = { onEvent(SettingsEvent.BlurAdultCoversSwitched(it)) },
            )
        }
        LinkRow(
            label = stringResource(Res.string.more_on_anilist),
            onClick = { onEvent(SettingsEvent.MoreOnAniListClicked) },
        )
        // Also offline and in a lapsed Session: it needs nothing from AniList.
        ActionRow(label = stringResource(Res.string.log_out), onClick = { onEvent(SettingsEvent.LogOutClicked) })
    }
}

@Composable
private fun LoggedInAs(viewer: ViewerState) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .padding(horizontal = AniKansoTheme.spacing.medium, vertical = AniKansoTheme.spacing.small)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(viewer)
        Column {
            Text(stringResource(Res.string.logged_in_as, viewer.name), style = MaterialTheme.typography.bodyLarge)
            if (viewer.keptWithoutKeyring) QuietLine(stringResource(Res.string.kept_without_keyring))
        }
    }
}

/** The avatar, or the first letter of the name for someone without one. The name beside it says whose it is. */
@Composable
private fun Avatar(viewer: ViewerState) {
    if (viewer.avatar == null) {
        Surface(
            modifier = Modifier.size(AvatarSize).clearAndSetSemantics {},
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(viewer.name.take(1).uppercase(), style = MaterialTheme.typography.titleMedium)
            }
        }
    } else {
        CoverImage(
            image = viewer.avatar,
            contentDescription = null,
            modifier = Modifier.size(AvatarSize),
            shape = CircleShape,
        )
    }
}

/** Why the options below can't be changed. */
@Composable
private fun OptionsLockLine(lock: OptionsLock, onLogIn: () -> Unit) {
    val padding = Modifier.padding(horizontal = AniKansoTheme.spacing.medium, vertical = AniKansoTheme.spacing.small)
    when (lock) {
        OptionsLock.Offline -> QuietLine(stringResource(Res.string.options_offline), padding)
        OptionsLock.LoggedOut -> LapsedBanner(onLogIn, padding, line = stringResource(Res.string.options_logged_out))
    }
}

@Composable
private fun QuietLine(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

private val AvatarSize = 40.dp

private val TitleLanguage.label: StringResource
    get() = when (plain) {
        TitleLanguage.ENGLISH -> Res.string.title_english
        TitleLanguage.NATIVE -> Res.string.title_native
        else -> Res.string.title_romaji
    }

private val StaffNameLanguage.label: StringResource
    get() = when (this) {
        StaffNameLanguage.ROMAJI_WESTERN -> Res.string.name_given_first
        StaffNameLanguage.ROMAJI -> Res.string.name_family_first
        StaffNameLanguage.NATIVE -> Res.string.name_native
    }

private val ScoreFormat.label: StringResource
    get() = when (this) {
        ScoreFormat.POINT_100 -> Res.string.score_out_of_100
        ScoreFormat.POINT_10_DECIMAL -> Res.string.score_out_of_10_decimal
        ScoreFormat.POINT_10 -> Res.string.score_out_of_10
        ScoreFormat.POINT_5 -> Res.string.score_stars
        ScoreFormat.POINT_3 -> Res.string.score_smileys
    }
