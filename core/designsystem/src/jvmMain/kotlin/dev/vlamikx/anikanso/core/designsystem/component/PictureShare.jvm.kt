// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.Transferable
import java.awt.datatransfer.UnsupportedFlavorException
import java.awt.image.BufferedImage

@Composable
internal actual fun rememberPictureShare(): PictureShare {
    val clipboard = LocalClipboard.current
    return remember(clipboard) { CopiedPictures(clipboard) }
}

@OptIn(ExperimentalComposeUiApi::class)
internal actual val WholeWindow = DialogProperties(usePlatformDefaultWidth = false, usePlatformInsets = false)

/** The desktop has no share sheet, so the picture goes to the clipboard, for any app to paste. */
private class CopiedPictures(
    private val clipboard: Clipboard,
    private val decoding: CoroutineDispatcher = Dispatchers.Default,
) : PictureShare {
    override val copies = true

    // Desktop builds a `ClipEntry` only through an experimental constructor. Every opt-in is allowed where an API needs
    // it (ADR-0014).
    @OptIn(ExperimentalComposeUiApi::class)
    override suspend fun share(picture: ByteArray, fileName: String): Boolean = try {
        val image = withContext(decoding) { picture.toOpaqueImage() }
        clipboard.setClipEntry(ClipEntry(PictureClip(image)))
        true
    } catch (e: CancellationException) {
        throw e
    } catch (_: IllegalArgumentException) {
        // Not a picture.
        false
    } catch (_: IllegalStateException) {
        // Another app holds the clipboard.
        false
    }
}

/** Without transparency, which the clipboard of Windows can't take. */
private fun ByteArray.toOpaqueImage(): BufferedImage {
    val decoded = Image.makeFromEncoded(this).toComposeImageBitmap().toAwtImage()
    val opaque = BufferedImage(decoded.width, decoded.height, BufferedImage.TYPE_INT_RGB)
    val graphics = opaque.createGraphics()
    graphics.drawImage(decoded, 0, 0, null)
    graphics.dispose()
    return opaque
}

private class PictureClip(private val image: BufferedImage) : Transferable {
    override fun getTransferDataFlavors(): Array<DataFlavor> = arrayOf(DataFlavor.imageFlavor)

    override fun isDataFlavorSupported(flavor: DataFlavor): Boolean = flavor == DataFlavor.imageFlavor

    override fun getTransferData(flavor: DataFlavor): Any =
        if (isDataFlavorSupported(flavor)) image else throw UnsupportedFlavorException(flavor)
}
