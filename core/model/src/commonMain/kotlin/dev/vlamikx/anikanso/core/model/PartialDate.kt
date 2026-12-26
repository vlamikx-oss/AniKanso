// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

/** A day of which AniList may know the [year] alone, or the [month] too. January is 1. */
data class PartialDate(val year: Int, val month: Int? = null, val day: Int? = null)
