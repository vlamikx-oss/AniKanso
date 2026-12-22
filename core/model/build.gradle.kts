// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// The values the Features and the other core modules share. Pure Kotlin: no Compose artifact and no project dependency
// (ADR-0058). Compose takes these types as stable through `config/compose/stability.conf` (ADR-0077).
plugins {
    id("anikanso.kmp.library")
}
