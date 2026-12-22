// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import com.apollographql.apollo.api.Adapter
import com.apollographql.apollo.api.CompiledField
import com.apollographql.apollo.api.CustomScalarAdapters
import com.apollographql.apollo.api.Mutation
import com.apollographql.apollo.api.ObjectType
import com.apollographql.apollo.api.Operation
import com.apollographql.apollo.api.Query
import com.apollographql.apollo.api.json.JsonReader
import com.apollographql.apollo.api.json.JsonWriter

/**
 * A query written by hand, because this module holds the schema but no operations. Its only variable is [label], which
 * tells a test which request is which. Its data is whatever object the server answers with.
 */
internal class TestQuery(val label: String) : Query<TestQuery.Data> {

    object Data : Query.Data, Mutation.Data

    override fun id(): String = "test-query"

    override fun name(): String = "TestQuery"

    override fun document(): String = "query TestQuery($label: String) { Media(search: $label) { id } }"

    override fun serializeVariables(
        writer: JsonWriter,
        customScalarAdapters: CustomScalarAdapters,
        withDefaultValues: Boolean,
    ) {
        writer.name("label").value(label)
    }

    override fun adapter(): Adapter<Data> = object : Adapter<Data> {
        override fun fromJson(reader: JsonReader, customScalarAdapters: CustomScalarAdapters): Data {
            reader.skipValue()
            return Data
        }

        override fun toJson(writer: JsonWriter, customScalarAdapters: CustomScalarAdapters, value: Data) {
            writer.beginObject().endObject()
        }
    }

    override fun rootField(): CompiledField = CompiledField.Builder("data", ObjectType.Builder("Query").build()).build()
}

/** [TestQuery] as a mutation. It looks the same to the server, and only the client treats it differently. */
internal class TestMutation(label: String) :
    Mutation<TestQuery.Data>,
    Operation<TestQuery.Data> by TestQuery(label)
