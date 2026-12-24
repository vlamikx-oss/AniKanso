// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.StringReader
import javax.xml.parsers.DocumentBuilderFactory

/** The minSdk that the library [coordinates] (`group:name:version`) declares in its manifest. */
internal data class DependencyMinSdk(val coordinates: String, val minSdk: Int)

/**
 * Parses an Android manifest. It needs no DTD or external entity, and a library's manifest is not ours to trust.
 */
internal fun parseManifest(manifest: String): Document = DocumentBuilderFactory.newInstance().apply {
    isNamespaceAware = true
    setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
}.newDocumentBuilder().parse(InputSource(StringReader(manifest)))

/**
 * The `android:minSdkVersion` of a library manifest's `<uses-sdk>`, or null when it declares none, which Android reads
 * as API 1.
 */
internal fun minSdkOfManifest(manifest: String): Int? {
    val usesSdk = parseManifest(manifest).getElementsByTagName("uses-sdk").item(0) as? Element ?: return null
    return usesSdk.getAttributeNS(ANDROID_NAMESPACE, "minSdkVersion").toIntOrNull()
}

private const val CATALOG = "gradle/libs.versions.toml"

internal const val ANDROID_NAMESPACE = "http://schemas.android.com/apk/res/android"

/**
 * The `[AF-BUILD-01]` message when [catalogMinSdk] is below what a dependency needs, or null when it isn't
 * (ADR-0004). It names the dependency that needs the most; of several that need the same, the first by name, so the
 * message doesn't change from one build to the next.
 */
internal fun minSdkFloorViolation(catalogMinSdk: Int, requirements: List<DependencyMinSdk>): String? {
    val highest = requirements
        .sortedBy { it.coordinates }
        .maxByOrNull { it.minSdk }
        ?.takeIf { it.minSdk > catalogMinSdk }
        ?: return null
    return AgentRule.BUILD_01.message(
        what = "android-minSdk $catalogMinSdk is below the minSdk ${highest.minSdk} that ${highest.coordinates} needs",
        where = CATALOG,
        fix = "raise android-minSdk in $CATALOG from $catalogMinSdk to ${highest.minSdk} " +
            "(required by ${highest.coordinates})",
    )
}
