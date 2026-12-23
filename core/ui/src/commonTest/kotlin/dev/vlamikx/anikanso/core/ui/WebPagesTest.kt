// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.ui.platform.UriHandler
import kotlin.test.Test
import kotlin.test.assertEquals

class WebPagesTest {

    @Test
    fun aPageOpensAndADeviceWithoutABrowserIsNoCrash() {
        val opened = mutableListOf<String>()
        val browser = object : UriHandler {
            override fun openUri(uri: String) {
                opened += uri
            }
        }
        val noBrowser = object : UriHandler {
            override fun openUri(uri: String): Unit = error("Cannot run program \"xdg-open\"")
        }

        browser.openIfPossible("https://anilist.co")
        noBrowser.openIfPossible("https://anilist.co")

        assertEquals(listOf("https://anilist.co"), opened)
    }
}
