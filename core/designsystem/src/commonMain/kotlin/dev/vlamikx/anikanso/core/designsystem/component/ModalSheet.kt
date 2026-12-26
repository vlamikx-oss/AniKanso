// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// Material's sheet is experimental. Every opt-in is allowed where an API needs it (ADR-0014).
@file:OptIn(ExperimentalMaterial3Api::class)

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme

/**
 * A sheet from the bottom of the window with [content], over everything else: as tall as that, and at most 640 dp wide.
 * Its handle, a click beside it, Escape or back close it, which calls [onDismiss] once it is gone. [state] closes it
 * from the app.
 */
@Composable
fun ModalSheet(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    state: ModalSheetState = rememberModalSheetState(),
    content: @Composable () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = state.material,
        sheetMaxWidth = SheetMaxWidth,
        shape = SheetShape,
    ) { content() }
}

/** Whether a [ModalSheet] is open. */
@Stable
class ModalSheetState internal constructor(internal val material: SheetState) {
    /** Slides the sheet away, and returns once it is gone. */
    suspend fun hide() = material.hide()
}

/** The state of a [ModalSheet]. It opens to its whole height, never halfway. */
@Composable
fun rememberModalSheetState(): ModalSheetState {
    val material = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    return remember(material) { ModalSheetState(material) }
}

private val SheetMaxWidth = 640.dp
private val SheetCorner = 28.dp
private val SheetShape = RoundedCornerShape(topStart = SheetCorner, topEnd = SheetCorner)

/**
 * [content] in what looks like an open [ModalSheet], for a preview: the real one is a window of its own, which a preview
 * and a screenshot leave out.
 */
@Composable
fun ModalSheetPreviewFrame(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    AniKansoPreview {
        Surface(modifier.fillMaxSize()) {
            Box(Modifier.background(BottomSheetDefaults.ScrimColor), contentAlignment = Alignment.BottomCenter) {
                Surface(
                    modifier = Modifier.widthIn(max = SheetMaxWidth).fillMaxWidth(),
                    shape = SheetShape,
                    color = BottomSheetDefaults.ContainerColor,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        BottomSheetDefaults.DragHandle()
                        content()
                    }
                }
            }
        }
    }
}

@FormFactorPreviews
@Composable
internal fun ModalSheetPreview() {
    ModalSheetPreviewFrame {
        Text(
            text = PREVIEW_TEXT,
            modifier = Modifier.fillMaxWidth().padding(AniKansoTheme.spacing.large),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

private const val PREVIEW_TEXT = "A sheet is as tall as what is in it."
