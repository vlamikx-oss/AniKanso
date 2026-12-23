// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.android.build.api.dsl.ApplicationBuildType
import com.android.build.api.dsl.ApplicationDefaultConfig
import org.gradle.api.Project

// Which links open the Android app, and which AniList client each build logs in with (ADR-0033, ADR-0069). A client has
// one redirect, so each build that takes one has a client of its own.

/** The Gradle properties with the clients' public IDs, which `gradle.properties` describes. */
internal const val ANDROID_CLIENT_ID_PROPERTY = "anikanso.anilist.androidClientId"
internal const val ANDROID_DEBUG_CLIENT_ID_PROPERTY = "anikanso.anilist.androidDebugClientId"

/** The desktop app reads a system property of the same name. */
internal const val DESKTOP_CLIENT_ID_PROPERTY = "anikanso.anilist.desktopClientId"

/** The public ID of the AniList client in [property]. */
internal fun Project.aniListClientId(property: String): String {
    val id = providers.gradleProperty(property).orNull.orEmpty()
    require(id.isNotEmpty() && id.all(Char::isDigit)) {
        "The Gradle property $property is '$id', which isn't the ID of an AniList client. Fix: set it in " +
            "gradle.properties or with -P$property=<ID>, from anilist.co/settings/developer."
    }
    return id
}

/**
 * The hosts of the app's links, which are the same in every build: `<scheme>://app/<path>`, where `DeepLinkCodec` maps the
 * path to a screen, and `<scheme>://auth`, where AniList redirects a login.
 */
internal fun ApplicationDefaultConfig.configureLinkHosts() {
    val deepLinkHost = "app"
    manifestPlaceholders["deepLinkHost"] = deepLinkHost
    manifestPlaceholders["loginHost"] = "auth"
    buildConfigField("String", "DEEP_LINK_HOST", "\"$deepLinkHost\"")
}

/** Opens [scheme]'s links with this build type, and logs in with the AniList client [clientId], which redirects to them. */
internal fun ApplicationBuildType.configureLinks(scheme: String, clientId: String) {
    manifestPlaceholders["deepLinkScheme"] = scheme
    buildConfigField("String", "DEEP_LINK_SCHEME", "\"$scheme\"")
    buildConfigField("String", "ANILIST_CLIENT_ID", "\"$clientId\"")
}
