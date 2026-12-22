// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ReleaseChecksTest {
    @Test
    fun `passes a versionCode that follows the formula`() {
        assertNull(releaseVersionViolation(versionName = "0.1.0", versionCode = "1000"))
        assertNull(releaseVersionViolation(versionName = "2.13.7", versionCode = "2013007"))
    }

    @Test
    fun `names the versionCode the formula gives when the literal disagrees`() {
        assertEquals(
            "[AF-RELEASE-01] versionCode 1001 doesn't match versionName 0.1.0, at version.properties. " +
                "Fix: set versionCode=1000 in version.properties (0 * 1_000_000 + 1 * 1_000 + 0). " +
                "Why: docs/adr/0022-versioning.md",
            releaseVersionViolation(versionName = "0.1.0", versionCode = "1001"),
        )
    }

    @Test
    fun `rejects a versionName that isn't three numbers`() {
        for (name in listOf("0.1", "1.0.0-rc1", "v1.0.0", "1.0.0.0", "")) {
            assertEquals(
                "[AF-RELEASE-01] versionName '$name' isn't MAJOR.MINOR.PATCH, at version.properties. " +
                    "Fix: set versionName to three numbers, such as 1.2.3, and versionCode to " +
                    "MAJOR * 1_000_000 + MINOR * 1_000 + PATCH, such as 1002003. Why: docs/adr/0022-versioning.md",
                releaseVersionViolation(versionName = name, versionCode = "1000"),
            )
        }
    }

    @Test
    fun `rejects a MINOR or PATCH of 1000 or more, which the formula can't tell from the next MAJOR or MINOR`() {
        assertEquals(
            "[AF-RELEASE-01] versionName 1.1000.0 has a MINOR or PATCH above 999, at version.properties. " +
                "Fix: keep MINOR and PATCH below 1000; raise the next part instead. Why: docs/adr/0022-versioning.md",
            releaseVersionViolation(versionName = "1.1000.0", versionCode = "2000000"),
        )
    }

    @Test
    fun `rejects a version whose code is above the largest versionCode Android accepts`() {
        assertNull(releaseVersionViolation(versionName = "2100.0.0", versionCode = "2100000000"))
        assertEquals(
            "[AF-RELEASE-01] versionName 2100.0.1 gives versionCode 2100000001, above Android's largest, " +
                "2100000000, at version.properties. Fix: keep MAJOR at 2100 or below, with MINOR and PATCH 0 at " +
                "2100. Why: docs/adr/0022-versioning.md",
            releaseVersionViolation(versionName = "2100.0.1", versionCode = "2100000001"),
        )
        assertEquals(
            "[AF-RELEASE-01] versionName 99999.0.0 gives versionCode 99999000000, above Android's largest, " +
                "2100000000, at version.properties. Fix: keep MAJOR at 2100 or below, with MINOR and PATCH 0 at " +
                "2100. Why: docs/adr/0022-versioning.md",
            releaseVersionViolation(versionName = "99999.0.0", versionCode = "1"),
        )
    }

    @Test
    fun `passes when a tag of the built commit is v and the versionName`() {
        assertNull(releaseTagViolation(tags = listOf("v0.1.0"), versionName = "0.1.0"))
        assertNull(releaseTagViolation(tags = listOf("v0.0.9", "v0.1.0"), versionName = "0.1.0"))
    }

    @Test
    fun `fails when the built commit has no release tag`() {
        assertEquals(
            "[AF-RELEASE-02] the built commit has no release tag, at HEAD. Fix: tag the release commit v0.1.0 " +
                "(git tag v0.1.0), or set RELEASE_TAG=v0.1.0 to try a release before tagging. " +
                "Why: docs/adr/0022-versioning.md",
            releaseTagViolation(tags = emptyList(), versionName = "0.1.0"),
        )
    }

    @Test
    fun `fails when no tag of the built commit matches the versionName`() {
        assertEquals(
            "[AF-RELEASE-02] tag v0.2.0 doesn't match versionName 0.1.0, at version.properties. Fix: set " +
                "versionName=0.2.0 and its versionCode in version.properties, or tag the release commit v0.1.0. " +
                "Why: docs/adr/0022-versioning.md",
            releaseTagViolation(tags = listOf("v0.2.0"), versionName = "0.1.0"),
        )
        assertEquals(
            "[AF-RELEASE-02] tags 0.1.0, v0.2.0 don't match versionName 0.1.0, at version.properties. Fix: set " +
                "versionName to the version of one tag and its versionCode in version.properties, or tag the " +
                "release commit v0.1.0. Why: docs/adr/0022-versioning.md",
            releaseTagViolation(tags = listOf("v0.2.0", "0.1.0"), versionName = "0.1.0"),
        )
    }

    @Test
    fun `passes when every signing variable is set and the keystore exists`() {
        assertNull(releaseSigningViolation(missingVariables = emptyList(), storeFile = "/ci/release.jks", true))
    }

    @Test
    fun `names the signing variables that aren't set`() {
        assertEquals(
            "[AF-RELEASE-03] the release can't be signed: SIGNING_STORE_PASSWORD, SIGNING_KEY_PASSWORD aren't set, " +
                "at the environment. Fix: export SIGNING_STORE_PASSWORD, SIGNING_KEY_PASSWORD, as docs/RELEASING.md " +
                "describes. Why: docs/adr/0020-forge-release-no-store-upload.md",
            releaseSigningViolation(
                missingVariables = listOf("SIGNING_STORE_PASSWORD", "SIGNING_KEY_PASSWORD"),
                storeFile = "/ci/release.jks",
                storeFileExists = true,
            ),
        )
    }

    @Test
    fun `fails when the keystore file doesn't exist`() {
        assertEquals(
            "[AF-RELEASE-03] the release can't be signed: the keystore /ci/release.jks doesn't exist, at " +
                "SIGNING_STORE_FILE. Fix: point SIGNING_STORE_FILE at the keystore file, as docs/RELEASING.md " +
                "describes. Why: docs/adr/0020-forge-release-no-store-upload.md",
            releaseSigningViolation(missingVariables = emptyList(), storeFile = "/ci/release.jks", false),
        )
    }

    @Test
    fun `passes a release of the live app`() {
        assertNull(releaseSampleViolation(offlineSample = false))
    }

    @Test
    fun `fails when the release would be the Offline sample`() {
        assertEquals(
            "[AF-RELEASE-07] the release would run on the Offline sample, at anikanso.sample.offline=true. Fix: drop " +
                "-Panikanso.sample.offline=true, or take it out of gradle.properties; `ciSmoke` accepts it. " +
                "Why: docs/adr/0070-offline-sample-on-invented-data.md",
            releaseSampleViolation(offlineSample = true),
        )
    }
}
