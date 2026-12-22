// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

/** The file that holds the version literals, relative to the root project (ADR-0022). */
internal const val VERSION_PROPERTIES = "version.properties"

/** Three numbers without leading zeros or a suffix. Pre-release names don't fit the formula. */
private val SEMANTIC_VERSION = Regex("""(0|[1-9]\d{0,8})\.(0|[1-9]\d{0,8})\.(0|[1-9]\d{0,8})""")

/** The largest MINOR or PATCH: one more would read as the next MINOR or MAJOR. */
private const val MAX_PART = 999

/** The largest versionCode Google Play and Android accept. */
private const val MAX_VERSION_CODE = 2_100_000_000L

/**
 * The `[AF-RELEASE-01]` message when [versionCode] isn't `MAJOR * 1_000_000 + MINOR * 1_000 + PATCH` of
 * [versionName], or null when it is (ADR-0022).
 */
internal fun releaseVersionViolation(versionName: String, versionCode: String): String? {
    val parts = SEMANTIC_VERSION.matchEntire(versionName)?.destructured?.toList()?.map(String::toInt)
        ?: return AgentRule.RELEASE_01.message(
            what = "versionName '$versionName' isn't MAJOR.MINOR.PATCH",
            where = VERSION_PROPERTIES,
            fix = "set versionName to three numbers, such as 1.2.3, and versionCode to " +
                "MAJOR * 1_000_000 + MINOR * 1_000 + PATCH, such as 1002003",
        )
    val (major, minor, patch) = parts.map(Int::toLong)
    if (minor > MAX_PART || patch > MAX_PART) {
        return AgentRule.RELEASE_01.message(
            what = "versionName $versionName has a MINOR or PATCH above $MAX_PART",
            where = VERSION_PROPERTIES,
            fix = "keep MINOR and PATCH below 1000; raise the next part instead",
        )
    }
    val expected = major * 1_000_000 + minor * 1_000 + patch
    if (expected > MAX_VERSION_CODE) {
        return AgentRule.RELEASE_01.message(
            what = "versionName $versionName gives versionCode $expected, above Android's largest, $MAX_VERSION_CODE",
            where = VERSION_PROPERTIES,
            fix = "keep MAJOR at 2100 or below, with MINOR and PATCH 0 at 2100",
        )
    }
    if (versionCode.toLongOrNull() == expected) return null
    return AgentRule.RELEASE_01.message(
        what = "versionCode $versionCode doesn't match versionName $versionName",
        where = VERSION_PROPERTIES,
        fix = "set versionCode=$expected in $VERSION_PROPERTIES ($major * 1_000_000 + $minor * 1_000 + $patch)",
    )
}

/** The environment variables a release is signed with, in the order the messages name them. */
internal const val SIGNING_STORE_FILE = "SIGNING_STORE_FILE"
internal val SIGNING_VARIABLES =
    listOf(SIGNING_STORE_FILE, "SIGNING_STORE_PASSWORD", "SIGNING_KEY_ALIAS", "SIGNING_KEY_PASSWORD")

private const val RELEASING_DOC = "docs/RELEASING.md"

/**
 * The `[AF-RELEASE-03]` message when a signing variable is [missing][missingVariables] or the keystore at [storeFile]
 * doesn't exist, or null when the release can be signed (ADR-0020).
 */
internal fun releaseSigningViolation(
    missingVariables: List<String>,
    storeFile: String?,
    storeFileExists: Boolean,
): String? {
    if (missingVariables.isNotEmpty()) {
        val names = missingVariables.joinToString()
        return AgentRule.RELEASE_03.message(
            what = "the release can't be signed: $names ${if (missingVariables.size == 1) "isn't" else "aren't"} set",
            where = "the environment",
            fix = "export $names, as $RELEASING_DOC describes",
        )
    }
    if (storeFileExists) return null
    return AgentRule.RELEASE_03.message(
        what = "the release can't be signed: the keystore $storeFile doesn't exist",
        where = SIGNING_STORE_FILE,
        fix = "point $SIGNING_STORE_FILE at the keystore file, as $RELEASING_DOC describes",
    )
}

/** Names the tag of a release that isn't built from a tag push, such as a try-out before tagging. */
internal const val RELEASE_TAG_VARIABLE = "RELEASE_TAG"

/**
 * The `[AF-RELEASE-02]` message when none of the built commit's [tags] is `v` followed by [versionName], or null when
 * one is (ADR-0022). The tags are listed sorted, so the message doesn't change from one build to the next.
 */
internal fun releaseTagViolation(tags: List<String>, versionName: String): String? {
    val expected = "v$versionName"
    if (expected in tags) return null
    if (tags.isEmpty()) {
        return AgentRule.RELEASE_02.message(
            what = "the built commit has no release tag",
            where = "HEAD",
            fix = "tag the release commit $expected (git tag $expected), or set $RELEASE_TAG_VARIABLE=$expected to " +
                "try a release before tagging",
        )
    }
    val sorted = tags.sorted()
    val (what, newVersionName) = when (val single = sorted.singleOrNull()) {
        null -> "tags ${sorted.joinToString()} don't match" to "versionName to the version of one tag"
        else -> "tag $single doesn't match" to "versionName=${single.removePrefix("v")}"
    }
    return AgentRule.RELEASE_02.message(
        what = "$what versionName $versionName",
        where = VERSION_PROPERTIES,
        fix = "set $newVersionName and its versionCode in $VERSION_PROPERTIES, or tag the release commit $expected",
    )
}

/**
 * The `[AF-RELEASE-07]` message when the release would be the Offline sample, or null when it is the live app
 * (ADR-0070).
 */
internal fun releaseSampleViolation(offlineSample: Boolean): String? = if (offlineSample) {
    AgentRule.RELEASE_07.message(
        what = "the release would run on the Offline sample",
        where = "$OFFLINE_SAMPLE_PROPERTY=true",
    )
} else {
    null
}
