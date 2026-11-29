// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

/**
 * Gives the dependency graph `platformDatabaseBuilder`: a builder for the database file in the place the platform
 * keeps app data, taken from the input the platform's graph is created with. On Android that is the `Context`, on
 * desktop the per-user data folder in `AppDirs`.
 *
 * This is the only `actual` in this module (ADR-0007). Everything else about the database is common code, in
 * [DatabaseBindings]. The `actual` is a binding container, because the two platforms need different inputs. It is
 * public, because the graph only finds a binding container of another module when it is.
 */
expect object PlatformDatabaseBindings
