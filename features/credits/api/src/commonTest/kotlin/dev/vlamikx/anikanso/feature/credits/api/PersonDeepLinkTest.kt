// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.api

import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.navigation.DeepLinkCodec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PersonDeepLinkTest {

    private val codec = DeepLinkCodec(setOf(PersonNavKeySerializers.provideSerializers()))

    private val paths = mapOf(
        PersonKind.CHARACTER to "/character/1",
        PersonKind.STAFF to "/staff/1",
        PersonKind.STUDIO to "/studio/1",
    )

    @Test
    fun eachKeyEncodesToItsPublishedPath() {
        for ((kind, path) in paths) assertEquals(path, codec.encode(personKey(kind, 1)))
    }

    @Test
    fun eachPathDecodesToItsKey() {
        for ((kind, path) in paths) assertEquals(personKey(kind, 1), codec.decode(path))
    }

    @Test
    fun aPathWithoutANumberOpensNothing() {
        for (path in listOf("/character", "/character/spike", "/staff", "/studio/madhouse")) {
            assertNull(codec.decode(path), path)
        }
    }
}
