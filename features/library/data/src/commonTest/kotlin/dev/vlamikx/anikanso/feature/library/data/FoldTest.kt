// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import kotlin.test.Test
import kotlin.test.assertEquals

class FoldTest {

    @Test
    fun ignoresCaseAccentsAndTheFormOfACharacterAndNothingElse() {
        val folded = mapOf(
            "" to "",
            "One Piece" to "one piece",
            "Pokémon" to "pokemon",
            // The accent as a character of its own.
            "Poke\u0301mon" to "pokemon",
            "Příliš žluťoučký kůň" to "prilis zlutoucky kun",
            "Shōjo Kakumei Utena" to "shojo kakumei utena",
            // In Turkish, the lower case of I is another letter. The device's language makes no difference.
            "INITIAL D" to "initial d",
            "İstanbul" to "istanbul",
            "Ångström" to "angstrom",
            "Straße" to "straße",
            // Full-width letters, a half-width katakana with its voicing mark, a ligature and a Roman numeral.
            "ＡＢＣ１２３" to "abc123",
            "ｶﾞﾝﾀﾞﾑ" to "ガンダム",
            "ﬁnal" to "final",
            "Final Fantasy Ⅶ" to "final fantasy vii",
            // The voicing marks stay, as one character with what they are on.
            "ワンピース" to "ワンピース",
            "か\u3099" to "が",
            "鬼滅の刃" to "鬼滅の刃",
            "나 혼자만 레벨업" to "나 혼자만 레벨업",
            "Re:ZERO -Starting Life-" to "re:zero -starting life-",
        )

        for ((text, expected) in folded) assertEquals(expected, fold(text), text)
    }

    @Test
    fun foldingAgainChangesNothing() {
        for (text in listOf("Pokémon", "ｶﾞﾝﾀﾞﾑ", "İstanbul")) assertEquals(fold(text), fold(fold(text)))
    }
}
