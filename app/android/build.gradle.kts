// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.android.application")
}

// The deep links this app opens: `anikanso://app/<path>`, where `DeepLinkCodec` maps the path to a screen (ADR-0033).
// The manifest's intent filter and `MainActivity` both read them from here.
val deepLinkScheme = "anikanso"
val deepLinkHost = "app"

android {
    defaultConfig {
        manifestPlaceholders["deepLinkScheme"] = deepLinkScheme
        manifestPlaceholders["deepLinkHost"] = deepLinkHost
        buildConfigField("String", "DEEP_LINK_SCHEME", "\"$deepLinkScheme\"")
        buildConfigField("String", "DEEP_LINK_HOST", "\"$deepLinkHost\"")
    }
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
