// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

/**
 * The day that a character or a staff member was born or died. AniList may know any part of it alone, and of most
 * characters the [month] and the [day] without a [year]. January is 1.
 */
data class PersonDate(val year: Int? = null, val month: Int? = null, val day: Int? = null)
