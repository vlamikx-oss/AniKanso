// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.domain

import dev.vlamikx.anikanso.core.model.ViewerOptionValues
import kotlinx.coroutines.flow.Flow

/** The Viewer as this device knows them. Asking for them sends no request. */
interface AccountRepository {

    /** Who the Viewer is and what they chose on AniList, now and each time it changes. Null for a Guest. */
    fun account(): Flow<Account?>
}

/** The Viewer as the settings show them. A picture is null when AniList has none. */
data class Account(
    val name: String,
    val avatarMedium: String?,
    val avatarLarge: String?,
    val options: ViewerOptionValues,
)
