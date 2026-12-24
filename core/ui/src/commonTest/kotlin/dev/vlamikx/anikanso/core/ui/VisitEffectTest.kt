// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class VisitEffectTest {

    @Test
    fun aVisitEndsWhenTheAppOrTheScreenGoesAwayAndNotUnderASheet() = runComposeUiTest {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry.createUnsafe(this)
        }
        var isThere by mutableStateOf(true)
        val calls = mutableListOf<String>()
        fun moveTo(state: Lifecycle.State) {
            runOnIdle { owner.lifecycle.currentState = state }
            waitForIdle()
        }
        setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                if (isThere) VisitEffect(onShown = { calls += "shown" }, onLeft = { calls += "left" })
            }
        }

        moveTo(Lifecycle.State.RESUMED)
        // What is under a sheet or a dialog stays in view.
        moveTo(Lifecycle.State.STARTED)
        moveTo(Lifecycle.State.RESUMED)
        assertEquals(listOf("shown"), calls)

        moveTo(Lifecycle.State.CREATED)
        moveTo(Lifecycle.State.RESUMED)
        assertEquals(listOf("shown", "left", "shown"), calls)

        isThere = false
        waitForIdle()
        assertEquals(listOf("shown", "left", "shown", "left"), calls)
    }
}
