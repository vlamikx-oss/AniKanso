// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.NativeClipboard
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.load
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What the desktop does with the version. Android confirms a copy itself. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class SettingsRouteTest {

    private val clipboard = FakeClipboard()
    private val messages = mutableListOf<AppMessage>()

    @Test
    fun aTapOnTheVersionCopiesItAndSaysSo() = runComposeUiTest {
        clickVersion()

        waitUntil { messages.isNotEmpty() }
        assertEquals("Version copied", messages.single().text.load())
        val copied = clipboard.entry?.nativeClipEntry as Transferable
        assertEquals("1.2.0 (1002000)", copied.getTransferData(DataFlavor.stringFlavor))
    }

    @Test
    fun aClipboardThatRefusesIsNoCrashAndNothingIsSaid() = runComposeUiTest {
        clipboard.busy = true
        clickVersion()

        waitUntil { clipboard.asked }
        waitForIdle()
        assertTrue(messages.isEmpty())
        onNodeWithText("Version").assertExists()
    }

    private fun ComposeUiTest.clickVersion() {
        val viewModel = settingsViewModel()
        setContent {
            CompositionLocalProvider(LocalClipboard provides clipboard) {
                AniKansoTheme(colorSource = ColorSource.Vermilion) {
                    SettingsRoute(
                        messages = { messages += it },
                        onBack = {},
                        onLogIn = {},
                        onOpenLicences = {},
                        onLogOut = {},
                        viewModel = viewModel,
                    )
                }
            }
        }
        waitUntilExactlyOneExists(hasText("Version"))
        onNodeWithText("Version").performScrollTo().performClick()
    }
}

/** Keeps the last [entry]. While [busy] it refuses one, as when another app holds the clipboard. */
private class FakeClipboard : Clipboard {
    var entry: ClipEntry? = null
    var busy = false
    var asked = false

    @Deprecated("Clipboard deprecates it.")
    override val nativeClipboard: NativeClipboard get() = error("Only entries are kept.")

    override suspend fun getClipEntry(): ClipEntry? = entry

    override suspend fun setClipEntry(clipEntry: ClipEntry?) {
        asked = true
        check(!busy) { "cannot open system clipboard" }
        entry = clipEntry
    }
}
