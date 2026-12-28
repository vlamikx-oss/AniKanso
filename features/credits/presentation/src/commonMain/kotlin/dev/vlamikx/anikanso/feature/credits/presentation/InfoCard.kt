// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.LabeledValue
import dev.vlamikx.anikanso.core.designsystem.component.LabeledValues
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
import dev.vlamikx.anikanso.core.designsystem.motion.unfolding
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.ui.description.DescriptionText
import dev.vlamikx.anikanso.core.ui.description.hasDescriptionText
import dev.vlamikx.anikanso.core.ui.inWords
import dev.vlamikx.anikanso.feature.credits.domain.PersonInfo
import dev.vlamikx.anikanso.feature.credits.domain.YearsActive
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.info_age
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.info_birthday
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.info_blood_type
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.info_date_of_death
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.info_empty
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.info_empty_staff
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.info_gender
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.info_home_town
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.info_occupations
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.info_years_active
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.years_between
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.years_since
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What AniList knows of someone of this [kind] in rows, without what it doesn't, and then its description of them. */
@Composable
internal fun InfoCard(
    kind: PersonKind,
    info: PersonInfo,
    unfolded: Unfolded,
    onEvent: (PersonEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rows = rows(info)
    val description = remember(info.description) { info.description?.takeIf(::hasDescriptionText) }
    TonalCard(modifier) {
        if (rows.isNotEmpty()) SelectionContainer { LabeledValues(rows.toImmutableList()) }
        if (rows.isNotEmpty() && description != null) HorizontalDivider()
        if (description != null) {
            DescriptionText(
                html = description,
                revealedSpoilers = unfolded.spoilers,
                onRevealSpoiler = { onEvent(PersonEvent.SpoilerClicked(it)) },
                onOpenLink = { onEvent(PersonEvent.LinkClicked(it)) },
            )
        }
        if (rows.isEmpty() && description == null) {
            val isCharacter = kind == PersonKind.CHARACTER
            Text(
                text = stringResource(if (isCharacter) Res.string.info_empty else Res.string.info_empty_staff),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** What an [InfoCard] leaves room for while it is loading. */
@Composable
internal fun InfoCardPlaceholder(modifier: Modifier = Modifier) {
    TonalCard(modifier.loading()) {
        repeat(ROWS) { Placeholder(Modifier.fillMaxWidth(SHORT_LINE).height(LineHeight)) }
        HorizontalDivider()
        repeat(LINES) { Placeholder(Modifier.fillMaxWidth().height(LineHeight)) }
        Placeholder(Modifier.fillMaxWidth(SHORT_LINE).height(LineHeight))
    }
}

/** A screen reader hears that something is loading in place of what is in this, or nothing at all. */
internal fun Modifier.loading(isSpoken: Boolean = true): Modifier = clearAndSetSemantics {
    if (isSpoken) progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
}

@Composable
private fun TonalCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.unfolding(MaterialTheme.motionScheme).padding(AniKansoTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
            content = content,
        )
    }
}

@Composable
private fun rows(info: PersonInfo): List<LabeledValue> = listOfNotNull(
    row(Res.string.info_birthday, info.birthday?.inWords()),
    row(Res.string.info_date_of_death, info.dateOfDeath?.inWords()),
    row(Res.string.info_age, info.age),
    row(Res.string.info_gender, info.gender),
    row(Res.string.info_blood_type, info.bloodType),
    row(Res.string.info_years_active, info.yearsActive?.inWords()),
    row(Res.string.info_home_town, info.homeTown),
    row(Res.string.info_occupations, info.occupations.joinToString().ifEmpty { null }),
)

@Composable
private fun YearsActive.inWords(): String = when (val end = end) {
    null -> stringResource(Res.string.years_since, start.toString())
    start -> start.toString()
    else -> stringResource(Res.string.years_between, start.toString(), end.toString())
}

@Composable
private fun row(label: StringResource, value: String?): LabeledValue? =
    value?.let { LabeledValue(stringResource(label), it) }

private const val ROWS = 3
private const val LINES = 4
private const val SHORT_LINE = 0.5f
private val LineHeight = 12.dp
