// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Entity
import kotlin.time.Instant

/**
 * One episode of an anime in the Viewer's Library, which airs or has aired at [airingAt]. Only the episodes of the days
 * around the last Sync are here. They outlive the anime's Library entry, which can come back with an undo.
 */
@Entity(tableName = "airing_schedule", primaryKeys = ["mediaId", "episode"])
data class AiringScheduleEntity(val mediaId: Int, val episode: Int, val airingAt: Instant)
