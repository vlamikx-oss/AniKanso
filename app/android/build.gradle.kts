// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.android.application")
}

dependencies {
    implementation(project(":app:shared"))
    // `enableDeviceTraits()`, which the Application calls before any composition.
    implementation(project(":core:designsystem"))
    implementation(libs.androidx.activity.compose)
    // Compiles the baseline profile on devices whose app store doesn't, such as source-built installs (ADR-0034).
    implementation(libs.androidx.profileinstaller)
    // Where `generateBaselineProfile` gets the profiles from.
    baselineProfile(project(":baselineprofile"))
}
