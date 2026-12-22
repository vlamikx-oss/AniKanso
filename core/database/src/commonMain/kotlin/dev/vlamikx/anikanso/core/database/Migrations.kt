// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.migration.Migration

/**
 * The hand-written migrations, for a change Room can't infer, such as a rename or a split. An `AutoMigration` goes in
 * `@Database` instead. The app's database and `MigrationTest` both take this list (ADR-0078).
 */
internal object Migrations {
    val all: List<Migration> = emptyList()
}
