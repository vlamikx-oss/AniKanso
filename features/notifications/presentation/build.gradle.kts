// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// No screen yet: the Inbox comes here with `scripts/new-feature.sh notifications --screen Notifications`.
plugins {
    id("anikanso.feature.presentation")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // What a tap on an Airing notification opens.
            implementation(project(":features:home:api"))
            implementation(project(":features:media:api"))
        }
    }
}
