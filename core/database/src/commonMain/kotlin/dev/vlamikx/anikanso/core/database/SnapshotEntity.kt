// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import kotlin.time.Instant

/** A page or a collection that is only ever shown whole, kept as the JSON its Feature's `data` wrote (ADR-0065). */
@Entity(tableName = "snapshot")
data class SnapshotEntity(
    /** What it is of, such as [VIEWER_STATS_KEY]. */
    @PrimaryKey val key: String,
    val json: String,
    val fetchedAt: Instant,
    val lastOpenedAt: Instant,
)

/** The Viewer's Stats, of both types. It is the one snapshot that is the Viewer's, so logout deletes it. */
const val VIEWER_STATS_KEY = "viewer:stats"
