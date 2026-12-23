// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// The checks that look across modules, such as `checkLocales`. Each module's own checks come from its convention
// plugin, and `./gradlew ciCheck` runs them all.
plugins {
    id("anikanso.quality")
}
// Temporary: a changed build file, to measure the fallback to the newest cache entry.
