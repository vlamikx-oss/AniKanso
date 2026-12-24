// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.ui.media.countdownText
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.day_and_time
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.friday
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.monday
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.next_episode
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.saturday
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.sunday
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.thursday
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.tuesday
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.wednesday
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.format.char
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant

/** Such as "Next: Harbour Lights Ep 6 · Thu 18:30". From a week on it counts down instead: "14d 23h". */
@Composable
internal fun NextEpisode.inWords(now: Instant): String =
    stringResource(Res.string.next_episode, title, episode, inWeek?.dayAndTime() ?: countdownText(airingAt - now))

@Composable
private fun LocalDateTime.dayAndTime(): String =
    stringResource(Res.string.day_and_time, stringResource(dayOfWeek.word), HoursAndMinutes.format(time))

private val HoursAndMinutes = LocalTime.Format {
    hour()
    char(':')
    minute()
}

private val DayOfWeek.word: StringResource
    get() = when (this) {
        DayOfWeek.MONDAY -> Res.string.monday
        DayOfWeek.TUESDAY -> Res.string.tuesday
        DayOfWeek.WEDNESDAY -> Res.string.wednesday
        DayOfWeek.THURSDAY -> Res.string.thursday
        DayOfWeek.FRIDAY -> Res.string.friday
        DayOfWeek.SATURDAY -> Res.string.saturday
        DayOfWeek.SUNDAY -> Res.string.sunday
    }
