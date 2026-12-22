// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.datastore

/**
 * Gives the dependency graph `platformSettingsFile`: the [SettingsFile] in the place the platform keeps settings,
 * taken from the input the platform's graph is created with. On Android that is the `Context`, on desktop the
 * per-user config folder in `AppDirs` (ADR-0008). It also gives `platformSessionFile`: the [SessionFile] beside it,
 * protected the way the platform can (ADR-0069).
 *
 * This is the only `actual` in this module. Everything else about the two files is common code, in
 * [DataStoreBindings], [SettingsStore] and [SessionStore]. It is public, because the graph only finds a binding
 * container of another module when it is.
 */
expect object PlatformDataStoreBindings
