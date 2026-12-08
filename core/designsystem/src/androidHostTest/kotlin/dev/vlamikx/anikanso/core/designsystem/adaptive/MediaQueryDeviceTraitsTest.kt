// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalMediaQueryApi::class)

package dev.vlamikx.anikanso.core.designsystem.adaptive

import androidx.compose.ui.ExperimentalMediaQueryApi
import androidx.compose.ui.UiMediaScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertEquals

class MediaQueryDeviceTraitsTest {

    @Test
    fun aPhoneHasACoarsePointerAndAnOnScreenKeyboard() {
        val phone = FakeUiMediaScope(
            pointerPrecision = UiMediaScope.PointerPrecision.Coarse,
            keyboardKind = UiMediaScope.KeyboardKind.Virtual,
        )

        assertEquals(
            DeviceTraits(PointerPrecision.Coarse, KeyboardKind.Virtual, Posture.Flat),
            phone.toDeviceTraits(),
        )
    }

    @Test
    fun aLaptopHasAFinePointerAndAPhysicalKeyboard() {
        val laptop = FakeUiMediaScope(
            pointerPrecision = UiMediaScope.PointerPrecision.Fine,
            keyboardKind = UiMediaScope.KeyboardKind.Physical,
        )

        assertEquals(
            DeviceTraits(PointerPrecision.Fine, KeyboardKind.Physical, Posture.Flat),
            laptop.toDeviceTraits(),
        )
    }

    @Test
    fun aHalfFoldedFoldableReportsItsPosture() {
        val halfOpened = UiMediaScope.FoldState.HalfOpened
        val tabletop = UiMediaScope.WindowFold(halfOpened, UiMediaScope.FoldOrientation.Horizontal)
        val book = UiMediaScope.WindowFold(halfOpened, UiMediaScope.FoldOrientation.Vertical)
        val openFlat = UiMediaScope.WindowFold(UiMediaScope.FoldState.Flat, UiMediaScope.FoldOrientation.Vertical)

        assertEquals(Posture.Tabletop, FakeUiMediaScope(tabletop).toDeviceTraits().posture)
        assertEquals(Posture.Book, FakeUiMediaScope(book).toDeviceTraits().posture)
        assertEquals(Posture.Flat, FakeUiMediaScope(openFlat).toDeviceTraits().posture)
    }

    @Test
    fun aBluntPointerNeedsTargetsAsBigAsAFingerDoes() {
        val pointer = FakeUiMediaScope(pointerPrecision = UiMediaScope.PointerPrecision.Blunt).toDeviceTraits().pointer

        assertEquals(PointerPrecision.Coarse, pointer)
    }

    @Test
    fun aDeviceWithoutPointerOrKeyboardSaysSo() {
        val tv = FakeUiMediaScope(
            pointerPrecision = UiMediaScope.PointerPrecision.None,
            keyboardKind = UiMediaScope.KeyboardKind.None,
        )

        assertEquals(DeviceTraits(PointerPrecision.None, KeyboardKind.None, Posture.Flat), tv.toDeviceTraits())
    }
}

private class FakeUiMediaScope(
    override val pointerPrecision: UiMediaScope.PointerPrecision = UiMediaScope.PointerPrecision.Coarse,
    override val keyboardKind: UiMediaScope.KeyboardKind = UiMediaScope.KeyboardKind.Virtual,
    override val windowPosture: UiMediaScope.WindowPosture = UiMediaScope.WindowPosture(emptyList()),
) : UiMediaScope {
    constructor(
        vararg folds: UiMediaScope.WindowFold,
    ) : this(windowPosture = UiMediaScope.WindowPosture(folds.toList()))

    override val windowWidth: Dp = 411.dp
    override val windowHeight: Dp = 914.dp
    override val hasMicrophone: Boolean = true
    override val hasCamera: Boolean = true
    override val viewingDistance: UiMediaScope.ViewingDistance = UiMediaScope.ViewingDistance.Near
}
