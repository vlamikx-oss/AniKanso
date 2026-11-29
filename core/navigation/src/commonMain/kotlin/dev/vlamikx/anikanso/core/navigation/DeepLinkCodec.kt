// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.DeserializationStrategy
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.StructureKind
import kotlinx.serialization.encoding.AbstractDecoder
import kotlinx.serialization.encoding.AbstractEncoder
import kotlinx.serialization.encoding.CompositeDecoder
import kotlinx.serialization.modules.EmptySerializersModule
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.SerializersModuleCollector
import kotlin.reflect.KClass

/**
 * Maps a deep link's path to a [NavKey] and back (ADR-0033).
 *
 * It knows every key that [navKeySerializers] registers, the same modules the back stack is saved with. A key's path is
 * its serial name followed by its properties in declaration order, each one a percent-escaped segment:
 *
 * ```
 * @Serializable @SerialName("character") data class CharacterDetailKey(val id: String) : NavKey
 * // ⇄ "/character/42"
 * ```
 *
 * So a key that deep links reach gets a short `@SerialName`, which is then a public contract: renaming it breaks the
 * links already shared. A key's properties must be non-null primitives or enums. Building the codec fails on a key it
 * couldn't put in a path, rather than when a link to it is opened.
 */
class DeepLinkCodec(navKeySerializers: Set<SerializersModule>) {

    private val serializersByClass: Map<KClass<out NavKey>, KSerializer<out NavKey>> =
        navKeySerializers.fold(emptyMap()) { registered, module -> registered + registeredKeys(module) }

    private val serializersByName: Map<String, KSerializer<out NavKey>> =
        serializersByClass.values.associateBy { it.descriptor.serialName }

    init {
        serializersByClass.values.forEach { requireLinkable(it.descriptor) }
        require(serializersByName.size == serializersByClass.size) {
            "Two registered NavKeys share a serial name, so a deep link couldn't tell them apart."
        }
    }

    /** The serial names of every key a deep link can open: each path's first segment. */
    val keyNames: Set<String> get() = serializersByName.keys

    /** The path that [decode] turns back into [key], starting with `/`. Throws if [key] isn't registered. */
    fun encode(key: NavKey): String {
        val serializer = requireNotNull(serializersByClass[key::class]) { "${key::class} isn't a registered NavKey." }
        val encoder = PathEncoder()
        @Suppress("UNCHECKED_CAST")
        (serializer as SerializationStrategy<NavKey>).serialize(encoder, key)
        return (
            listOf(
                serializer.descriptor.serialName,
            ) + encoder.segments
            ).joinToString(separator = "/", prefix = "/") {
            it.percentEncoded()
        }
    }

    /**
     * The key that [path] links to, or null when it links to nothing this app knows. [path] is the part of the URL
     * after the host, still percent-escaped, as `Uri.getEncodedPath()` gives it on Android.
     */
    fun decode(path: String): NavKey? {
        val segments = path.removePrefix("/").removeSuffix("/").split('/').map { it.percentDecoded() ?: return null }
        val serializer = serializersByName[segments.first()] ?: return null
        val arguments = segments.drop(1)
        if (arguments.size != serializer.descriptor.elementsCount) return null
        return try {
            serializer.deserialize(PathDecoder(arguments))
        } catch (_: SerializationException) {
            null
        }
    }
}

@OptIn(ExperimentalSerializationApi::class)
private fun requireLinkable(key: SerialDescriptor) {
    require(key.kind == StructureKind.OBJECT || key.kind == StructureKind.CLASS) {
        "${key.serialName} isn't a class or an object, so a deep link can't name it."
    }
    require(key.serialName.percentEncoded() == key.serialName) {
        "${key.serialName} has characters that a path segment must escape. Give it a plain @SerialName."
    }
    for (index in 0 until key.elementsCount) {
        val element = key.getElementDescriptor(index)
        require(!element.isNullable && (element.kind is PrimitiveKind || element.kind == SerialKind.ENUM)) {
            "${key.serialName}.${key.getElementName(index)} isn't a non-null primitive or enum, so a deep link can't " +
                "carry it."
        }
    }
}

/** Writes each of a key's properties as one segment. */
@OptIn(ExperimentalSerializationApi::class)
private class PathEncoder : AbstractEncoder() {
    val segments = mutableListOf<String>()

    override val serializersModule: SerializersModule = EmptySerializersModule()

    override fun encodeValue(value: Any) {
        segments += value.toString()
    }

    override fun encodeEnum(enumDescriptor: SerialDescriptor, index: Int) {
        segments += enumDescriptor.getElementName(index)
    }
}

/** Reads a key's properties from [segments], one each, in order. */
@OptIn(ExperimentalSerializationApi::class)
private class PathDecoder(private val segments: List<String>) : AbstractDecoder() {
    private var elementIndex = 0
    private var position = 0

    override val serializersModule: SerializersModule = EmptySerializersModule()

    override fun decodeElementIndex(descriptor: SerialDescriptor): Int =
        if (elementIndex < descriptor.elementsCount) elementIndex++ else CompositeDecoder.DECODE_DONE

    private fun next(): String = segments[position++]

    private fun <T : Any> next(parse: (String) -> T?): T {
        val segment = next()
        return parse(segment) ?: throw SerializationException("'$segment' isn't the value a deep link expects here.")
    }

    override fun decodeString(): String = next()
    override fun decodeBoolean(): Boolean = next(String::toBooleanStrictOrNull)
    override fun decodeByte(): Byte = next(String::toByteOrNull)
    override fun decodeShort(): Short = next(String::toShortOrNull)
    override fun decodeInt(): Int = next(String::toIntOrNull)
    override fun decodeLong(): Long = next(String::toLongOrNull)
    override fun decodeFloat(): Float = next(String::toFloatOrNull)
    override fun decodeDouble(): Double = next(String::toDoubleOrNull)
    override fun decodeChar(): Char = next { it.singleOrNull() }
    override fun decodeEnum(enumDescriptor: SerialDescriptor): Int =
        next { name -> enumDescriptor.getElementIndex(name).takeIf { it != CompositeDecoder.UNKNOWN_NAME } }
}

/** The `NavKey` subclasses that [module] registers. */
@OptIn(ExperimentalSerializationApi::class)
private fun registeredKeys(module: SerializersModule): Map<KClass<out NavKey>, KSerializer<out NavKey>> {
    val keys = mutableMapOf<KClass<out NavKey>, KSerializer<out NavKey>>()
    module.dumpTo(
        object : SerializersModuleCollector {
            override fun <Base : Any, Sub : Base> polymorphic(
                baseClass: KClass<Base>,
                actualClass: KClass<Sub>,
                actualSerializer: KSerializer<Sub>,
            ) {
                @Suppress("UNCHECKED_CAST")
                if (baseClass == NavKey::class) {
                    keys[actualClass as KClass<out NavKey>] = actualSerializer as KSerializer<out NavKey>
                }
            }

            override fun <T : Any> contextual(
                kClass: KClass<T>,
                provider: (typeArgumentsSerializers: List<KSerializer<*>>) -> KSerializer<*>,
            ) = Unit

            override fun <Base : Any> polymorphicDefaultSerializer(
                baseClass: KClass<Base>,
                defaultSerializerProvider: (value: Base) -> SerializationStrategy<Base>?,
            ) = Unit

            override fun <Base : Any> polymorphicDefaultDeserializer(
                baseClass: KClass<Base>,
                defaultDeserializerProvider: (className: String?) -> DeserializationStrategy<Base>?,
            ) = Unit
        },
    )
    return keys
}

/** Every byte but the URL's unreserved characters as `%XX`, so a segment never carries a `/`, `?` or `#`. */
@Suppress("MagicNumber") // The byte arithmetic of RFC 3986 percent-encoding.
private fun String.percentEncoded(): String = buildString {
    for (byte in this@percentEncoded.encodeToByteArray()) {
        val char = (byte.toInt() and 0xFF).toChar()
        if ((char.isLetterOrDigit() && char.code < 0x80) || char in "-._~") {
            append(char)
        } else {
            append('%').append(HEX_DIGITS[byte.toInt() shr 4 and 0xF]).append(HEX_DIGITS[byte.toInt() and 0xF])
        }
    }
}

/** The text that `%XX` escapes stand for, or null when they are malformed or not UTF-8. */
@Suppress("MagicNumber") // The byte arithmetic of RFC 3986 percent-encoding.
private fun String.percentDecoded(): String? {
    val bytes = ArrayList<Byte>(length)
    var index = 0
    while (index < length) {
        val char = this[index]
        if (char == '%') {
            val byte = substring(index + 1, minOf(index + 3, length)).takeIf { it.length == 2 }?.toIntOrNull(16)
                ?: return null
            bytes += byte.toByte()
            index += 3
        } else {
            bytes += char.toString().encodeToByteArray().toList()
            index++
        }
    }
    return try {
        bytes.toByteArray().decodeToString(throwOnInvalidSequence = true)
    } catch (_: CharacterCodingException) {
        null
    }
}

private const val HEX_DIGITS = "0123456789ABCDEF"
