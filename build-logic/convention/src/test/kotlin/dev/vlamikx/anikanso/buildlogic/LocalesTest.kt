// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LocalesTest {
    @Test
    fun `reads the locale of a values folder`() {
        assertEquals("de", localeOfValuesFolder("values-de"))
        assertEquals("pt-BR", localeOfValuesFolder("values-pt-rBR"))
        assertEquals("sr-Latn", localeOfValuesFolder("values-b+sr+Latn"))
        assertEquals("fr", localeOfValuesFolder("values-mcc208-fr-night"))
    }

    @Test
    fun `has no locale for the default folder or qualifiers that aren't a locale`() {
        assertNull(localeOfValuesFolder("values"))
        assertNull(localeOfValuesFolder("values-night"))
        assertNull(localeOfValuesFolder("values-v31"))
        assertNull(localeOfValuesFolder("values-car"))
        assertNull(localeOfValuesFolder("drawable-de"))
    }
}
