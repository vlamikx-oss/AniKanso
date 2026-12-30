// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.Country
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.model.progressTotal
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.chapter_count
import dev.vlamikx.anikanso.core.resources.generated.resources.countdown_days
import dev.vlamikx.anikanso.core.resources.generated.resources.countdown_hours
import dev.vlamikx.anikanso.core.resources.generated.resources.countdown_minutes
import dev.vlamikx.anikanso.core.resources.generated.resources.country_china
import dev.vlamikx.anikanso.core.resources.generated.resources.country_japan
import dev.vlamikx.anikanso.core.resources.generated.resources.country_south_korea
import dev.vlamikx.anikanso.core.resources.generated.resources.country_taiwan
import dev.vlamikx.anikanso.core.resources.generated.resources.entry_status_completed
import dev.vlamikx.anikanso.core.resources.generated.resources.entry_status_dropped
import dev.vlamikx.anikanso.core.resources.generated.resources.entry_status_paused
import dev.vlamikx.anikanso.core.resources.generated.resources.entry_status_planning
import dev.vlamikx.anikanso.core.resources.generated.resources.entry_status_reading
import dev.vlamikx.anikanso.core.resources.generated.resources.entry_status_rereading
import dev.vlamikx.anikanso.core.resources.generated.resources.entry_status_rewatching
import dev.vlamikx.anikanso.core.resources.generated.resources.entry_status_watching
import dev.vlamikx.anikanso.core.resources.generated.resources.episode_count
import dev.vlamikx.anikanso.core.resources.generated.resources.format_manga
import dev.vlamikx.anikanso.core.resources.generated.resources.format_movie
import dev.vlamikx.anikanso.core.resources.generated.resources.format_music
import dev.vlamikx.anikanso.core.resources.generated.resources.format_novel
import dev.vlamikx.anikanso.core.resources.generated.resources.format_ona
import dev.vlamikx.anikanso.core.resources.generated.resources.format_one_shot
import dev.vlamikx.anikanso.core.resources.generated.resources.format_ova
import dev.vlamikx.anikanso.core.resources.generated.resources.format_special
import dev.vlamikx.anikanso.core.resources.generated.resources.format_tv
import dev.vlamikx.anikanso.core.resources.generated.resources.format_tv_short
import dev.vlamikx.anikanso.core.resources.generated.resources.language_english
import dev.vlamikx.anikanso.core.resources.generated.resources.language_french
import dev.vlamikx.anikanso.core.resources.generated.resources.language_german
import dev.vlamikx.anikanso.core.resources.generated.resources.language_hebrew
import dev.vlamikx.anikanso.core.resources.generated.resources.language_hungarian
import dev.vlamikx.anikanso.core.resources.generated.resources.language_italian
import dev.vlamikx.anikanso.core.resources.generated.resources.language_japanese
import dev.vlamikx.anikanso.core.resources.generated.resources.language_korean
import dev.vlamikx.anikanso.core.resources.generated.resources.language_portuguese
import dev.vlamikx.anikanso.core.resources.generated.resources.language_spanish
import dev.vlamikx.anikanso.core.resources.generated.resources.release_status_cancelled
import dev.vlamikx.anikanso.core.resources.generated.resources.release_status_finished
import dev.vlamikx.anikanso.core.resources.generated.resources.release_status_hiatus
import dev.vlamikx.anikanso.core.resources.generated.resources.release_status_not_yet_released
import dev.vlamikx.anikanso.core.resources.generated.resources.release_status_releasing
import dev.vlamikx.anikanso.core.resources.generated.resources.role_background
import dev.vlamikx.anikanso.core.resources.generated.resources.role_main
import dev.vlamikx.anikanso.core.resources.generated.resources.role_supporting
import dev.vlamikx.anikanso.core.resources.generated.resources.season_fall
import dev.vlamikx.anikanso.core.resources.generated.resources.season_of_year
import dev.vlamikx.anikanso.core.resources.generated.resources.season_spring
import dev.vlamikx.anikanso.core.resources.generated.resources.season_summer
import dev.vlamikx.anikanso.core.resources.generated.resources.season_winter
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** The word for a format, such as "TV Short". */
val MediaFormat.label: StringResource
    get() = when (this) {
        MediaFormat.TV -> Res.string.format_tv
        MediaFormat.TV_SHORT -> Res.string.format_tv_short
        MediaFormat.MOVIE -> Res.string.format_movie
        MediaFormat.SPECIAL -> Res.string.format_special
        MediaFormat.OVA -> Res.string.format_ova
        MediaFormat.ONA -> Res.string.format_ona
        MediaFormat.MUSIC -> Res.string.format_music
        MediaFormat.MANGA -> Res.string.format_manga
        MediaFormat.NOVEL -> Res.string.format_novel
        MediaFormat.ONE_SHOT -> Res.string.format_one_shot
    }

/** The word for whether a media is out yet, such as "Releasing". */
val MediaStatus.label: StringResource
    get() = when (this) {
        MediaStatus.FINISHED -> Res.string.release_status_finished
        MediaStatus.RELEASING -> Res.string.release_status_releasing
        MediaStatus.NOT_YET_RELEASED -> Res.string.release_status_not_yet_released
        MediaStatus.CANCELLED -> Res.string.release_status_cancelled
        MediaStatus.HIATUS -> Res.string.release_status_hiatus
    }

/** Such as "Fall 2026". */
@Composable
fun Season.inWords(): String = stringResource(Res.string.season_of_year, stringResource(season.label), year)

/** Such as "Fall". */
val MediaSeason.label: StringResource
    get() = when (this) {
        MediaSeason.WINTER -> Res.string.season_winter
        MediaSeason.SPRING -> Res.string.season_spring
        MediaSeason.SUMMER -> Res.string.season_summer
        MediaSeason.FALL -> Res.string.season_fall
    }

/** The word for a Library entry's status: a manga is read where an anime is watched. */
fun MediaListStatus.label(type: MediaType): StringResource = when (this) {
    MediaListStatus.CURRENT ->
        if (type == MediaType.ANIME) Res.string.entry_status_watching else Res.string.entry_status_reading

    MediaListStatus.REPEATING ->
        if (type == MediaType.ANIME) Res.string.entry_status_rewatching else Res.string.entry_status_rereading

    MediaListStatus.PLANNING -> Res.string.entry_status_planning

    MediaListStatus.COMPLETED -> Res.string.entry_status_completed

    MediaListStatus.PAUSED -> Res.string.entry_status_paused

    MediaListStatus.DROPPED -> Res.string.entry_status_dropped
}

/** The icon of a Library entry's status. */
val MediaListStatus.icon: AppIcons
    get() = when (this) {
        MediaListStatus.CURRENT -> AppIcons.Watching
        MediaListStatus.REPEATING -> AppIcons.Rewatching
        MediaListStatus.PLANNING -> AppIcons.Planning
        MediaListStatus.COMPLETED -> AppIcons.Completed
        MediaListStatus.PAUSED -> AppIcons.Paused
        MediaListStatus.DROPPED -> AppIcons.Dropped
    }

/** What this media is and how long, such as "TV · 12 episodes". What AniList doesn't know is left out. */
@Composable
fun MediaCard.formatAndLength(): String = listOfNotNull(formatName(), lengthInWords()).joinedByDots()

/** Facts on one line. The space before a dot doesn't break, so that no line starts with one. */
fun List<String>.joinedByDots(): String = joinToString("\u00A0· ")

@Composable
internal fun MediaCard.formatName(): String? = format?.let { stringResource(it.label) }

/** Such as "25 episodes" or "120 chapters". */
@Composable
fun MediaCard.lengthInWords(): String? = progressTotal?.let { total ->
    val words = if (type == MediaType.ANIME) Res.plurals.episode_count else Res.plurals.chapter_count
    pluralStringResource(words, total, total)
}

/** The two largest units of a wait, such as "2d 4h" or "3h 20m", or "47m". The last minute counts as one. */
@Composable
fun countdownText(left: Duration): String = maxOf(left, 1.minutes).toComponents { days, hours, minutes, _, _ ->
    when {
        days > 0 -> stringResource(Res.string.countdown_days, days, hours)
        hours > 0 -> stringResource(Res.string.countdown_hours, hours, minutes)
        else -> stringResource(Res.string.countdown_minutes, minutes)
    }
}

/** Such as "Japanese". */
val VoiceActorLanguage.label: StringResource
    get() = when (this) {
        VoiceActorLanguage.JAPANESE -> Res.string.language_japanese
        VoiceActorLanguage.ENGLISH -> Res.string.language_english
        VoiceActorLanguage.KOREAN -> Res.string.language_korean
        VoiceActorLanguage.ITALIAN -> Res.string.language_italian
        VoiceActorLanguage.SPANISH -> Res.string.language_spanish
        VoiceActorLanguage.PORTUGUESE -> Res.string.language_portuguese
        VoiceActorLanguage.FRENCH -> Res.string.language_french
        VoiceActorLanguage.GERMAN -> Res.string.language_german
        VoiceActorLanguage.HEBREW -> Res.string.language_hebrew
        VoiceActorLanguage.HUNGARIAN -> Res.string.language_hungarian
    }

/** How much of a title a character is in. */
val CharacterRole.label: StringResource
    get() = when (this) {
        CharacterRole.MAIN -> Res.string.role_main
        CharacterRole.SUPPORTING -> Res.string.role_supporting
        CharacterRole.BACKGROUND -> Res.string.role_background
    }

/** Where a title comes from. */
val Country.label: StringResource
    get() = when (this) {
        Country.JAPAN -> Res.string.country_japan
        Country.SOUTH_KOREA -> Res.string.country_south_korea
        Country.CHINA -> Res.string.country_china
        Country.TAIWAN -> Res.string.country_taiwan
    }
