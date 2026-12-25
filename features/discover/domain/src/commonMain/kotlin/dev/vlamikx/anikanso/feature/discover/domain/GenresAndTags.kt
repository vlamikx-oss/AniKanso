// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.domain

/** Every genre and tag that a search can filter by, by AniList's English names, from A to Z. */
data class GenresAndTags(val genres: List<String>, val tags: List<TagCategory>)

/** The [tags] of one of AniList's categories, whose [name] is such as "Theme-Sci-Fi", or empty for those without one. */
data class TagCategory(val name: String, val tags: List<String>)
