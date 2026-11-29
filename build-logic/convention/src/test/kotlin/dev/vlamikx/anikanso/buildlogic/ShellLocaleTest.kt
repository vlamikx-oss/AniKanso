// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ShellLocaleTest {
    @Test
    fun `reads the language and the country of a locale name`() {
        assertEquals(JvmLocale(language = "de", country = "DE"), jvmLocaleOf("de_DE.UTF-8"))
        assertEquals(JvmLocale(language = "pt", country = "BR"), jvmLocaleOf("pt_BR"))
        assertEquals(JvmLocale(language = "ca", country = "ES"), jvmLocaleOf("ca_ES.UTF-8@valencia"))
        assertEquals(JvmLocale(language = "de", country = ""), jvmLocaleOf("de"))
    }

    @Test
    fun `has no locale for the C locale or nothing`() {
        assertNull(jvmLocaleOf("C"))
        assertNull(jvmLocaleOf("C.UTF-8"))
        assertNull(jvmLocaleOf("POSIX"))
        assertNull(jvmLocaleOf(""))
    }
}
