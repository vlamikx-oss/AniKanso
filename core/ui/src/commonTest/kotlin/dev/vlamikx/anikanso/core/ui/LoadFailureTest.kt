// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import dev.vlamikx.anikanso.core.common.AppError
import kotlin.test.Test
import kotlin.test.assertEquals

class LoadFailureTest {

    @Test
    fun everyErrorIsToldAsOneOfThreeReasons() {
        val reasons = listOf(
            AppError.Network() to LoadFailure.Offline,
            AppError.NotAnswering() to LoadFailure.NotAnswering,
            AppError.TokenRefused() to LoadFailure.Other,
            AppError.Unauthorized() to LoadFailure.Other,
            AppError.Validation.InvalidId() to LoadFailure.Other,
            AppError.Validation.Other(listOf("The page is too high.")) to LoadFailure.Other,
            AppError.Http(code = 500) to LoadFailure.Other,
            AppError.GraphQl(listOf("Internal error")) to LoadFailure.Other,
            AppError.NotFound() to LoadFailure.Other,
            AppError.Unknown() to LoadFailure.Other,
        )

        reasons.forEach { (error, reason) -> assertEquals(reason, LoadFailure.of(error), "$error") }
    }

    @Test
    fun aFailureThatIsNoAppErrorStillGetsAReason() {
        assertEquals(LoadFailure.Other, LoadFailure.of(IllegalStateException("A bug")))
    }
}
