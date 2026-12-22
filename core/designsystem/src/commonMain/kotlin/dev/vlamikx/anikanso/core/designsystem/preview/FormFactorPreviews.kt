// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.preview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.ui.tooling.preview.AndroidUiModes.UI_MODE_NIGHT_YES
import androidx.compose.ui.tooling.preview.AndroidUiModes.UI_MODE_TYPE_NORMAL
import androidx.compose.ui.tooling.preview.Preview
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource

// The window sizes every screen is previewed and screenshot-tested at, the ones Android Studio's reference devices
// have (ADR-0016). `@FormFactorPreviews` and `FormFactorMatrix` both read them, so the previews and the screenshot
// goldens show the same windows.
private const val PHONE_WIDTH_DP = 411
private const val PHONE_HEIGHT_DP = 891
private const val FOLDABLE_WIDTH_DP = 673
private const val FOLDABLE_HEIGHT_DP = 841
private const val TABLET_WIDTH_DP = 1280
private const val TABLET_HEIGHT_DP = 800
private const val DESKTOP_WIDTH_DP = 1920
private const val DESKTOP_HEIGHT_DP = 1080
private const val NIGHT = UI_MODE_NIGHT_YES or UI_MODE_TYPE_NORMAL

/** The largest font scale Android offers, which every screen must stay usable at. */
private const val LARGEST_FONT_SCALE = 2f

/**
 * Previews a screen on a phone, an unfolded foldable, a tablet and a desktop window, each light and dark, and on a
 * phone at font scale 2.0: the same windows as [FormFactorMatrix], which the screenshot tests capture. Put it on the
 * preview of every `XxxScreen`, and wrap the preview's content in [AniKansoPreview].
 */
@Preview(name = "Phone", widthDp = PHONE_WIDTH_DP, heightDp = PHONE_HEIGHT_DP)
@Preview(name = "Phone dark", widthDp = PHONE_WIDTH_DP, heightDp = PHONE_HEIGHT_DP, uiMode = NIGHT)
@Preview(name = "Foldable", widthDp = FOLDABLE_WIDTH_DP, heightDp = FOLDABLE_HEIGHT_DP)
@Preview(name = "Foldable dark", widthDp = FOLDABLE_WIDTH_DP, heightDp = FOLDABLE_HEIGHT_DP, uiMode = NIGHT)
@Preview(name = "Tablet", widthDp = TABLET_WIDTH_DP, heightDp = TABLET_HEIGHT_DP)
@Preview(name = "Tablet dark", widthDp = TABLET_WIDTH_DP, heightDp = TABLET_HEIGHT_DP, uiMode = NIGHT)
@Preview(name = "Desktop", widthDp = DESKTOP_WIDTH_DP, heightDp = DESKTOP_HEIGHT_DP)
@Preview(name = "Desktop dark", widthDp = DESKTOP_WIDTH_DP, heightDp = DESKTOP_HEIGHT_DP, uiMode = NIGHT)
@Preview(
    name = "Phone, font 200%",
    widthDp = PHONE_WIDTH_DP,
    heightDp = PHONE_HEIGHT_DP,
    fontScale = LARGEST_FONT_SCALE,
)
@Suppress("PreviewAnnotationNaming") // Named in the blueprint and every screen's previews.
annotation class FormFactorPreviews

/** A window size of [FormFactorPreviews]. */
enum class FormFactor(val widthDp: Int, val heightDp: Int) {
    Phone(PHONE_WIDTH_DP, PHONE_HEIGHT_DP),
    Foldable(FOLDABLE_WIDTH_DP, FOLDABLE_HEIGHT_DP),
    Tablet(TABLET_WIDTH_DP, TABLET_HEIGHT_DP),
    Desktop(DESKTOP_WIDTH_DP, DESKTOP_HEIGHT_DP),
}

/** One window of [FormFactorPreviews]: a [formFactor], light or [dark], at [fontScale]. */
data class FormFactorVariant(val formFactor: FormFactor, val dark: Boolean, val fontScale: Float = 1f) {
    /** A name that tells the variants apart in a file name, such as `Phone_dark` or `Phone_font200`. */
    val name: String
        get() = buildString {
            append(formFactor.name)
            if (dark) append("_dark")
            if (fontScale != 1f) append("_font").append((fontScale * PERCENT).toInt())
        }
}

private const val PERCENT = 100

/** Every window of [FormFactorPreviews], in its order. */
val FormFactorMatrix: List<FormFactorVariant> =
    FormFactor.entries.flatMap { listOf(FormFactorVariant(it, dark = false), FormFactorVariant(it, dark = true)) } +
        FormFactorVariant(FormFactor.Phone, dark = false, fontScale = LARGEST_FONT_SCALE)

/**
 * The app's theme for a preview or a screenshot: the system's light or dark, and the app's own colours rather than
 * the wallpaper's, so every capture looks the same on every machine.
 */
@Composable
@NonRestartableComposable
fun AniKansoPreview(content: @Composable () -> Unit) {
    AniKansoTheme(colorSource = ColorSource.Vermilion, content = content)
}
