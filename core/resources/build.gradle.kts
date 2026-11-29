// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// The strings and other Compose resources that more than one module shows. A Feature's own strings stay in its
// Presentation layer (ADR-0015).
plugins {
    id("anikanso.kmp.compose")
}

compose.resources {
    // Every other module keeps its `Res` internal. This one exists to be read by others, such as `core:ui`.
    publicResClass = true
}
