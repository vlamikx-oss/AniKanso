// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.about_anilist
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.about_animethemes
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.about_copy
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.about_licences
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.about_licences_line
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.about_privacy_policy
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.about_report_problem
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.about_source_code
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.about_version
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.settings_about
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Which [version] of the app this is, where it comes from, and whose data it shows. */
@Composable
internal fun AboutSection(version: String, onEvent: (SettingsEvent) -> Unit) {
    SettingsSection(stringResource(Res.string.settings_about)) {
        CopyRow(
            label = stringResource(Res.string.about_version),
            value = version,
            copyLabel = stringResource(Res.string.about_copy),
            onCopy = { onEvent(SettingsEvent.VersionClicked) },
        )
        AboutLink.entries.forEach { link ->
            LinkRow(stringResource(link.label), onClick = { onEvent(SettingsEvent.AboutLinkClicked(link)) })
        }
        PageRow(
            label = stringResource(Res.string.about_licences),
            line = stringResource(Res.string.about_licences_line),
            onClick = { onEvent(SettingsEvent.LicencesClicked) },
            modifier = Modifier.testTag(TestTags.OPEN_LICENCES),
        )
        Column(
            modifier = Modifier.padding(AniKansoTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
        ) {
            QuietLine(stringResource(Res.string.about_anilist))
            QuietLine(stringResource(Res.string.about_animethemes))
        }
    }
}

/** A row that opens another page of the app. [line] says more about it. */
@Composable
private fun PageRow(label: String, line: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ListItem(
        supportingContent = { Text(line) },
        trailingContent = { Icon(AppIcons.Next.painter(), contentDescription = null) },
        modifier = modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick),
    ) { Text(label) }
}

private val AboutLink.label: StringResource
    get() = when (this) {
        AboutLink.SourceCode -> Res.string.about_source_code
        AboutLink.PrivacyPolicy -> Res.string.about_privacy_policy
        AboutLink.ReportProblem -> Res.string.about_report_problem
    }
