// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Dialog
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.size.Size
import dev.vlamikx.anikanso.core.designsystem.generated.resources.Res
import dev.vlamikx.anikanso.core.designsystem.generated.resources.close
import dev.vlamikx.anikanso.core.designsystem.generated.resources.copy_picture
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picture_copied
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picture_not_loaded
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picture_not_shared
import dev.vlamikx.anikanso.core.designsystem.generated.resources.share_picture
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import kotlin.math.pow

/**
 * The whole [image] over everything else, in its largest size and never blurred. Two fingers, a double tap or the mouse
 * wheel zoom into it. It can be shared, or copied on the desktop. Its button, back and Escape close it, which calls
 * [onDismiss]. [name] says which picture it is, such as "Cover of Mushishi".
 */
@Composable
fun PictureViewer(image: StoredImage, name: String, onDismiss: () -> Unit) {
    val url = image.largestUrl ?: return
    Dialog(onDismissRequest = onDismiss, properties = WholeWindow) { WholePicture(url, name, onDismiss) }
}

/** What the dialog shows: a preview can't draw a window of its own. */
@Composable
private fun WholePicture(url: String, name: String, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    var state by remember(url) { mutableStateOf<AsyncImagePainter.State>(AsyncImagePainter.State.Empty) }
    Box(
        modifier = modifier.fillMaxSize().background(Color.Black).semantics { paneTitle = name },
        contentAlignment = Alignment.Center,
    ) {
        ZoomedPicture(url, name, onState = { state = it })
        when (state) {
            is AsyncImagePainter.State.Loading -> CircularProgressIndicator(color = Color.White)

            is AsyncImagePainter.State.Error -> Text(
                text = stringResource(Res.string.picture_not_loaded),
                color = Color.White,
                style = MaterialTheme.typography.bodyLarge,
            )

            else -> Unit
        }
        // Where a thumb reaches them.
        Row(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(AniKansoTheme.spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
        ) {
            if (state is AsyncImagePainter.State.Success) ShareButton(url)
            ViewerButton(AppIcons.Clear, stringResource(Res.string.close), onDismiss)
        }
    }
}

@Composable
private fun ZoomedPicture(url: String, name: String, onState: (AsyncImagePainter.State) -> Unit) {
    val context = LocalPlatformContext.current
    val zoom = remember(url) { PictureZoom() }
    AsyncImage(
        model = remember(context, url) { ImageRequest.Builder(context).data(url).size(Size.ORIGINAL).build() },
        contentDescription = name,
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { zoom.window = it.toSize() }
            .pointerInput(zoom) { detectTapGestures(onDoubleTap = zoom::toggle) }
            .pointerInput(zoom) { detectTransformGestures { point, pan, times, _ -> zoom.change(point, pan, times) } }
            .pointerInput(zoom) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type != PointerEventType.Scroll) continue
                        val wheel = event.changes.first()
                        zoom.change(wheel.position, Offset.Zero, WHEEL_STEP.pow(-wheel.scrollDelta.y))
                        wheel.consume()
                    }
                }
            }
            .graphicsLayer {
                scaleX = zoom.scale
                scaleY = zoom.scale
                translationX = zoom.offset.x
                translationY = zoom.offset.y
            },
        onState = { state ->
            if (state is AsyncImagePainter.State.Success) zoom.picture = state.painter.intrinsicSize
            onState(state)
        },
        contentScale = ContentScale.Fit,
    )
}

/** Says for itself how it went, because a message of the app would be behind the picture. */
@Composable
private fun ShareButton(url: String) {
    val context = LocalPlatformContext.current
    val share = rememberPictureShare()
    val scope = rememberCoroutineScope()
    var worked by remember(url) { mutableStateOf<Boolean?>(null) }
    val (icon, label) = when {
        worked == false -> AppIcons.Error to Res.string.picture_not_shared
        !share.copies -> AppIcons.Share to Res.string.share_picture
        worked == true -> AppIcons.Done to Res.string.picture_copied
        else -> AppIcons.Copy to Res.string.copy_picture
    }
    ViewerButton(icon, stringResource(label), onClick = {
        scope.launch { worked = pictureFile(context, url)?.let { share.share(it, fileName(url)) } == true }
    })
}

@Composable
private fun ViewerButton(icon: AppIcons, label: String, onClick: () -> Unit) {
    ControlHint(label) { hint ->
        FilledTonalIconButton(onClick = onClick, modifier = hint.pointerHoverIcon(PointerIcon.Hand)) {
            Icon(icon.painter(), contentDescription = null)
        }
    }
}

/** The file as AniList has it, from Coil's cache, where showing the picture put it. */
private suspend fun pictureFile(
    context: PlatformContext,
    url: String,
    reading: CoroutineDispatcher = Dispatchers.Default,
): ByteArray? = withContext(reading) {
    val cache = SingletonImageLoader.get(context).diskCache ?: return@withContext null
    cache.openSnapshot(url)?.use { snapshot ->
        cache.fileSystem.read(snapshot.data) { readByteArray() }
    }
}

/** The last part of [url], without what a file's name can't have. */
internal fun fileName(url: String): String =
    url.substringBefore('?').substringAfterLast('/').filter { it.isLetterOrDigit() || it in "._-" }.trimStart('.')
        .ifEmpty { "picture" }

private const val WHEEL_STEP = 1.15f

@FormFactorPreviews
@Composable
internal fun PictureViewerPreview() {
    AniKansoPreview {
        WholePicture("https://example.com/cover.png", "Cover of The Lantern Post Office", onDismiss = {})
    }
}
