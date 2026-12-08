// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalMediaQueryApi::class, ExperimentalComposeUiApi::class)

package dev.vlamikx.anikanso.core.designsystem.adaptive

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.ComposeUiFlags
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ExperimentalMediaQueryApi
import androidx.compose.ui.UiMediaScope
import androidx.compose.ui.mediaQuery

/**
 * Turns on what [rememberDeviceTraits] reads. Call it once in `Application.onCreate`, before any composition: without
 * it `mediaQuery` doesn't follow the device's input devices.
 */
fun enableDeviceTraits() {
    ComposeUiFlags.isMediaQueryIntegrationEnabled = true
}

/**
 * Without [enableDeviceTraits], such as in Android Studio's previews and in the screenshot tests, `mediaQuery` would
 * throw, so these are a phone's traits: a finger and an on-screen keyboard.
 */
@Composable
actual fun rememberDeviceTraits(): DeviceTraits {
    if (!ComposeUiFlags.isMediaQueryIntegrationEnabled) return TouchscreenDeviceTraits
    val traits = mediaQuery { toDeviceTraits() }
    @Suppress("UnnecessaryLaunchedEffect") // Keyed, so it logs once per change; a SideEffect would log every frame.
    LaunchedEffect(traits) {
        // Off unless turned on with `adb shell setprop log.tag.DeviceTraits DEBUG`. Spike S5 reads it.
        if (Log.isLoggable(LOG_TAG, Log.DEBUG)) Log.d(LOG_TAG, traits.toString())
    }
    return traits
}

private const val LOG_TAG = "DeviceTraits"

private val TouchscreenDeviceTraits = DeviceTraits(PointerPrecision.Coarse, KeyboardKind.Virtual, Posture.Flat)

internal fun UiMediaScope.toDeviceTraits(): DeviceTraits = DeviceTraits(
    pointer = when (pointerPrecision) {
        UiMediaScope.PointerPrecision.Fine -> PointerPrecision.Fine

        UiMediaScope.PointerPrecision.None -> PointerPrecision.None

        // A blunt pointer, such as hand tracking in XR, is less precise than a finger, so it needs the same targets.
        else -> PointerPrecision.Coarse
    },
    keyboard = when (keyboardKind) {
        UiMediaScope.KeyboardKind.Physical -> KeyboardKind.Physical
        UiMediaScope.KeyboardKind.None -> KeyboardKind.None
        else -> KeyboardKind.Virtual
    },
    posture = when {
        windowPosture.isTabletop -> Posture.Tabletop
        windowPosture.folds.any { it.isBookFold() } -> Posture.Book
        else -> Posture.Flat
    },
)

/** Jetpack WindowManager's book posture: half opened, with the hinge upright between two side-by-side halves. */
private fun UiMediaScope.WindowFold.isBookFold(): Boolean =
    state == UiMediaScope.FoldState.HalfOpened && orientation == UiMediaScope.FoldOrientation.Vertical
