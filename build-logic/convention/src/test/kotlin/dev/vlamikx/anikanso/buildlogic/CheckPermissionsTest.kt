// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

class CheckPermissionsTest {
    private val manifest = """
        <?xml version="1.0" encoding="utf-8"?>
        <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="a.b">
            <uses-permission android:name="android.permission.WAKE_LOCK" />
            <uses-permission android:name="android.permission.INTERNET" />
            <uses-permission android:name="android.permission.INTERNET" android:maxSdkVersion="32" />
            <uses-permission-sdk-23 android:name="com.example.permission.PUSH" />
            <permission android:name="a.b.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" />
            <uses-permission android:name="a.b.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION" />
            <application />
        </manifest>
    """.trimIndent()

    @Test
    fun `reads what the manifest asks for, without the app's own`() {
        assertEquals(
            listOf("android.permission.INTERNET", "android.permission.WAKE_LOCK", "com.example.permission.PUSH"),
            permissionsOfManifest(manifest),
        )
    }

    @Test
    fun `passes when the section names Android's by the short name and the others in full`() {
        val policy = """
            ## Permissions

            | Permission | Why |
            |---|---|
            | `INTERNET` | A |
            | `WAKE_LOCK` | B |
            | `com.example.permission.PUSH` | C |
        """.trimIndent()

        assertEquals(emptyList(), permissionViolations(permissionsOfManifest(manifest), policy))
    }

    @Test
    fun `a name without backticks or in another section doesn't count`() {
        val policy = """
            ## Network

            `INTERNET`

            ## Permissions

            WAKE_LOCK, `PUSH`

            ## Changes

            `com.example.permission.PUSH`
        """.trimIndent()

        val violations = permissionViolations(permissionsOfManifest(manifest), policy)

        assertEquals(3, violations.size)
        assertContains(
            violations.first(),
            "[AF-RELEASE-09] the release app's permission INTERNET isn't in the Permissions section, at PRIVACY.md. " +
                "Fix: add a row for `INTERNET`",
        )
        assertContains(violations.first(), "Why: docs/adr/0018-no-telemetry.md")
        assertContains(violations[1], "permission WAKE_LOCK isn't")
        assertContains(violations[2], "permission com.example.permission.PUSH isn't")
    }

    @Test
    fun `a policy without the section names none`() {
        assertEquals(1, permissionViolations(listOf("android.permission.INTERNET"), "`INTERNET`").size)
    }
}
