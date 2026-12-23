// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.about_anihyou
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.about_anilist
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.about_animethemes
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.about_copy
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.about_privacy_policy
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.about_report_problem
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.about_source_code
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.about_version
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.settings_about
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Which [version] of the app this is, where it comes from, and whose data and ideas it uses. */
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
        Column(
            modifier = Modifier.padding(AniKansoTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
        ) {
            QuietLine(stringResource(Res.string.about_anilist))
            QuietLine(stringResource(Res.string.about_animethemes))
            QuietLine(stringResource(Res.string.about_anihyou))
        }
    }
}

private val AboutLink.label: StringResource
    get() = when (this) {
        AboutLink.SourceCode -> Res.string.about_source_code
        AboutLink.PrivacyPolicy -> Res.string.about_privacy_policy
        AboutLink.ReportProblem -> Res.string.about_report_problem
    }
