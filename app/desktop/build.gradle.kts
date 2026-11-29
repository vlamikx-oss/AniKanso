// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.desktop.application")
}

dependencies {
    implementation(project(":app:shared"))
    implementation(project(":core:common"))
}
