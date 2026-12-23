// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.domain

import dev.vlamikx.anikanso.core.model.ScoreFormat

/** The Viewer as their Profile shows them. A picture is null when AniList has none. */
data class ProfileViewer(
    val name: String,
    val avatarMedium: String?,
    val avatarLarge: String?,
    val bannerImage: String?,
    /** Their page on anilist.co. */
    val siteUrl: String?,
    val scoreFormat: ScoreFormat,
)
