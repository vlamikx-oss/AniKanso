// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.NativeClipboard
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlinx.coroutines.test.runTest
import org.jetbrains.skia.Image
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The desktop puts a picture into the clipboard. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class PictureShareTest {

    private val clipboard = FakeClipboard()

    @Test
    fun aPictureIsCopiedAsAPicture() = runTest {
        val png = checkNotNull(Image.makeFromBitmap(ImageBitmap(3, 2).asSkiaBitmap()).encodeToData()).bytes

        assertTrue(share().share(png, "picture.png"))

        val copied = (clipboard.entry?.nativeClipEntry as Transferable).getTransferData(DataFlavor.imageFlavor)
        copied as BufferedImage
        assertEquals(3 to 2, copied.width to copied.height)
        assertFalse(copied.colorModel.hasAlpha())
    }

    @Test
    fun whatIsNoPictureIsNotCopied() = runTest {
        assertFalse(share().share("<html>".encodeToByteArray(), "picture.png"))
        assertNull(clipboard.entry)
    }

    private fun share(): PictureShare {
        lateinit var share: PictureShare
        runComposeUiTest {
            setContent {
                CompositionLocalProvider(LocalClipboard provides clipboard) { share = rememberPictureShare() }
            }
        }
        return share
    }
}

private class FakeClipboard : Clipboard {
    var entry: ClipEntry? = null

    @Deprecated("Clipboard deprecates it.")
    override val nativeClipboard: NativeClipboard get() = error("Not needed.")

    override suspend fun getClipEntry(): ClipEntry? = entry

    override suspend fun setClipEntry(clipEntry: ClipEntry?) {
        entry = clipEntry
    }
}
