// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

/**
 * What a search looks for, one kind at a time.
 *
 * Its name is in the links to the search, `/search/{type}`, so renaming one breaks the links already shared.
 */
enum class SearchType { ANIME, MANGA, CHARACTERS, STAFF, STUDIOS }
