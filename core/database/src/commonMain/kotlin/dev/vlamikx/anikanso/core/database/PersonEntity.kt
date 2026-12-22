// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Entity
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonImage
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName

/**
 * A character, a staff member or a studio as lists and cards show it. AniList's ids overlap between the kinds, so the
 * key is both. A studio fills [nameFull] alone. Only [CatalogueDao.upsert] writes the table, always all of its columns.
 */
@Entity(tableName = "person", primaryKeys = ["kind", "id"])
data class PersonEntity(
    val kind: PersonKind,
    val id: Int,
    val nameFirst: String?,
    /** Never "", which AniList often sends for a name without one. */
    val nameMiddle: String?,
    val nameLast: String?,
    val nameFull: String?,
    val nameNative: String?,
    val imageMedium: String?,
    val imageLarge: String?,
)

fun PersonEntity.toCard(): PersonCard = PersonCard(
    kind = kind,
    id = id,
    name = PersonName(first = nameFirst, middle = nameMiddle, last = nameLast, full = nameFull, native = nameNative),
    image = if (imageMedium == null && imageLarge == null) null else PersonImage(imageMedium, imageLarge),
)

internal fun PersonCard.toEntity(): PersonEntity {
    val person = kind != PersonKind.STUDIO
    return PersonEntity(
        kind = kind,
        id = id,
        nameFirst = name.first.takeIf { person },
        nameMiddle = name.middle?.ifEmpty { null }.takeIf { person },
        nameLast = name.last.takeIf { person },
        nameFull = name.full,
        nameNative = name.native.takeIf { person },
        imageMedium = image?.medium.takeIf { person },
        imageLarge = image?.large.takeIf { person },
    )
}
