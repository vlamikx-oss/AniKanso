// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class DeepLinkCodecTest {

    @Serializable
    @SerialName("things")
    private data object ListKey : NavKey

    @Serializable
    @SerialName("thing")
    private data class DetailKey(val id: String) : NavKey

    private enum class Sort { Name, Date }

    @Serializable
    @SerialName("page")
    private data class PageKey(val number: Int, val sort: Sort, val descending: Boolean) : NavKey

    @Serializable
    @SerialName("maybe")
    private data class NullableKey(val id: String?) : NavKey

    @Serializable
    private data class Nested(val id: String)

    @Serializable
    @SerialName("nested")
    private data class NestedKey(val nested: Nested) : NavKey

    private val codec = DeepLinkCodec(
        navKeySerializers = setOf(
            SerializersModule { polymorphic(NavKey::class) { subclass(ListKey::class, ListKey.serializer()) } },
            SerializersModule {
                polymorphic(NavKey::class) {
                    subclass(DetailKey::class, DetailKey.serializer())
                    subclass(PageKey::class, PageKey.serializer())
                }
            },
        ),
    )

    @Test
    fun keyWithoutArgumentsIsItsSerialName() {
        assertEquals("/things", codec.encode(ListKey))
        assertEquals(ListKey, codec.decode("/things"))
    }

    @Test
    fun keyArgumentsFollowItsNameAsSegments() {
        assertEquals("/thing/42", codec.encode(DetailKey(id = "42")))
        assertEquals(DetailKey(id = "42"), codec.decode("/thing/42"))
    }

    @Test
    fun argumentsThatAreNotStringsRoundTrip() {
        val key = PageKey(number = 3, sort = Sort.Date, descending = true)

        assertEquals("/page/3/Date/true", codec.encode(key))
        assertEquals(key, codec.decode("/page/3/Date/true"))
    }

    @Test
    fun argumentWithCharactersAPathCannotCarryIsEscaped() {
        val key = DetailKey(id = "a/b c?d#é")

        assertEquals("/thing/a%2Fb%20c%3Fd%23%C3%A9", codec.encode(key))
        assertEquals(key, codec.decode(codec.encode(key)))
    }

    @Test
    fun trailingSlashIsIgnored() {
        assertEquals(DetailKey(id = "42"), codec.decode("/thing/42/"))
    }

    @Test
    fun pathThatLinksToNothingDecodesToNull() {
        assertNull(codec.decode("/unknown/42"), "unknown key")
        assertNull(codec.decode("/"), "no key")
        assertNull(codec.decode("/thing"), "argument missing")
        assertNull(codec.decode("/thing/42/43"), "argument too many")
        assertNull(codec.decode("/page/three/Date/true"), "not a number")
        assertNull(codec.decode("/page/3/Size/true"), "not an enum value")
        assertNull(codec.decode("/page/3/Date/yes"), "not a boolean")
        assertNull(codec.decode("/thing/%2"), "escape cut short")
        assertNull(codec.decode("/thing/%C3"), "escape that isn't UTF-8")
    }

    @Test
    fun keyNamesAreEveryRegisteredKey() {
        assertEquals(setOf("things", "thing", "page"), codec.keyNames)
    }

    @Test
    fun keyThatIsNotRegisteredCannotBeEncoded() {
        assertFailsWith<IllegalArgumentException> { codec.encode(NullableKey(id = "1")) }
    }

    @Test
    fun keyWithAnArgumentAPathCannotCarryFailsWhenTheCodecIsBuilt() {
        assertFailsWith<IllegalArgumentException> { codecFor(NullableKey::class, NullableKey.serializer()) }
        assertFailsWith<IllegalArgumentException> { codecFor(NestedKey::class, NestedKey.serializer()) }
    }

    private fun <T : NavKey> codecFor(keyClass: KClass<T>, serializer: KSerializer<T>) =
        DeepLinkCodec(setOf(SerializersModule { polymorphic(NavKey::class) { subclass(keyClass, serializer) } }))
}
