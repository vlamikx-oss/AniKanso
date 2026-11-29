// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MinSdkFloorTest {
    @Test
    fun `names the dependency that needs the highest minSdk`() {
        val requirements = listOf(
            DependencyMinSdk("androidx.core:core:1.18.0", 23),
            DependencyMinSdk("androidx.compose.ui:ui-android:1.12.2", 24),
            DependencyMinSdk("com.squareup.okhttp3:okhttp:5.3.0", 21),
        )

        assertEquals(
            "[AF-BUILD-01] android-minSdk 21 is below the minSdk 24 that androidx.compose.ui:ui-android:1.12.2 " +
                "needs, at gradle/libs.versions.toml. Fix: raise android-minSdk in gradle/libs.versions.toml from " +
                "21 to 24 (required by androidx.compose.ui:ui-android:1.12.2). Why: docs/adr/0004-derived-minsdk.md",
            minSdkFloorViolation(catalogMinSdk = 21, requirements),
        )
    }

    @Test
    fun `reads the minSdk a library manifest declares`() {
        val manifest = """
            <?xml version="1.0" encoding="utf-8"?>
            <manifest xmlns:android="http://schemas.android.com/apk/res/android" package="androidx.core">
                <uses-sdk android:minSdkVersion="23" />
                <application />
            </manifest>
        """.trimIndent()

        assertEquals(23, minSdkOfManifest(manifest))
    }

    @Test
    fun `has no minSdk for a manifest that declares none, which means API 1`() {
        assertNull(minSdkOfManifest("""<manifest package="a.b"><application /></manifest>"""))
        assertNull(
            minSdkOfManifest(
                """<manifest xmlns:android="http://schemas.android.com/apk/res/android"><uses-sdk /></manifest>""",
            ),
        )
    }

    @Test
    fun `passes when the catalog's minSdk meets every dependency`() {
        val requirements = listOf(
            DependencyMinSdk("androidx.core:core:1.18.0", 23),
            DependencyMinSdk("androidx.compose.ui:ui-android:1.12.2", 26),
        )

        assertNull(minSdkFloorViolation(catalogMinSdk = 26, requirements))
        assertNull(minSdkFloorViolation(catalogMinSdk = 26, emptyList()))
    }

    @Test
    fun `names the alphabetically first of several dependencies that need the same highest minSdk`() {
        val requirements = listOf(
            DependencyMinSdk("io.coil-kt.coil3:coil-android:3.6.3", 24),
            DependencyMinSdk("androidx.activity:activity:1.13.0", 24),
        )

        assertEquals(
            "[AF-BUILD-01] android-minSdk 23 is below the minSdk 24 that androidx.activity:activity:1.13.0 needs, " +
                "at gradle/libs.versions.toml. Fix: raise android-minSdk in gradle/libs.versions.toml from 23 to 24 " +
                "(required by androidx.activity:activity:1.13.0). Why: docs/adr/0004-derived-minsdk.md",
            minSdkFloorViolation(catalogMinSdk = 23, requirements),
        )
    }
}
