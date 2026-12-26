// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.sample

/** The tag of the titles of each genre. */
internal val TagOfGenre = mapOf(
    "Action" to SampleTag("Swordplay", "Theme-Action"),
    "Adventure" to SampleTag("Travel", "Theme-Other"),
    "Comedy" to SampleTag("Slapstick", "Theme-Comedy"),
    "Drama" to SampleTag("Tragedy", "Theme-Drama"),
    "Fantasy" to SampleTag("Magic", "Theme-Fantasy"),
    "Horror" to SampleTag("Ghost", "Cast-Traits"),
    "Mahou Shoujo" to SampleTag("Henshin", "Theme-Fantasy"),
    "Mecha" to SampleTag("Robots", "Cast-Traits"),
    "Music" to SampleTag("Band", "Theme-Arts-Music"),
    "Mystery" to SampleTag("Detective", "Cast-Traits"),
    "Psychological" to SampleTag("Philosophy", "Theme-Other"),
    "Romance" to SampleTag("Love Triangle", "Theme-Romance"),
    "Sci-Fi" to SampleTag("Space", "Setting-Universe"),
    "Slice of Life" to SampleTag("Iyashikei", "Theme-Slice of Life"),
    "Sports" to SampleTag("School Club", "Setting-Scene"),
    "Supernatural" to SampleTag("Youkai", "Theme-Fantasy"),
    "Thriller" to SampleTag("Conspiracy", "Theme-Drama"),
)

/** Every title has one of these. */
internal val Protagonists =
    listOf("Female Protagonist", "Male Protagonist", "Ensemble Cast").map { SampleTag(it, "Cast-Main Cast") }

/** The tag of the adult titles. */
internal val AdultTag = SampleTag("Omegaverse", "Setting-Universe", isAdult = true)
