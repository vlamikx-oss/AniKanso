// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.domain

import kotlin.test.Test
import kotlin.test.assertEquals

class PastedTokenTest {

    @Test
    fun theTokenIsReadFromWhateverWasCopied() {
        val pastes = listOf(
            "a.b-c_d.e",
            "  a.b-c_d.e\n",
            "#access_token=a.b-c_d.e",
            "access_token=a.b-c_d.e&token_type=Bearer&expires_in=31536000",
            "https://anilist.co/api/v2/oauth/pin#access_token=a.b-c_d.e&token_type=Bearer&expires_in=31536000 ",
            "https://anilist.co/api/v2/oauth/pin#state=nonce&access_token=a.b-c_d.e",
        )
        for (paste in pastes) assertEquals("a.b-c_d.e", tokenIn(paste), paste)
    }

    @Test
    fun anythingElseIsLeftAsItIs() {
        for (paste in listOf("", "hello", "a&b")) assertEquals(paste, tokenIn(paste))
    }
}
