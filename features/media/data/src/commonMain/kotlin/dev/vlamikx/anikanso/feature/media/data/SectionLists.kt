// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import dev.vlamikx.anikanso.core.database.CatalogueItem
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.database.CharacterEdge
import dev.vlamikx.anikanso.core.database.RelationEdge
import dev.vlamikx.anikanso.core.database.StaffEdge
import dev.vlamikx.anikanso.core.database.edge
import dev.vlamikx.anikanso.core.database.edgeToJson
import dev.vlamikx.anikanso.core.database.pagedListLabel
import dev.vlamikx.anikanso.core.database.toStoredVoiceActor
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.ViewerOptionValues
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.feature.media.domain.MediaCharacter
import dev.vlamikx.anikanso.feature.media.domain.MediaSections
import dev.vlamikx.anikanso.feature.media.domain.MediaStaff
import dev.vlamikx.anikanso.feature.media.domain.RelatedMedia

/** The paged lists of one media, and how what was fetched is kept in them and read back. */
internal class SectionLists(mediaId: Int, showAdult: Boolean, voiceActors: VoiceActorLanguage) {

    private val characters = pagedListLabel("media:$mediaId:characters", showAdult, voiceActors = voiceActors)
    private val staff = pagedListLabel("media:$mediaId:staff", showAdult)
    private val relations = pagedListLabel("media:$mediaId:relations", showAdult)

    val labels = listOf(characters, staff, relations)

    fun pages(fetched: FetchedSections): Map<String, CataloguePage> = mapOf(
        characters to fetched.characters.toPage { CatalogueItem.Person(it.card, it.edge()) },
        staff to fetched.staff.toPage {
            CatalogueItem.Person(it.card, edgeToJson(StaffEdge.serializer(), StaffEdge(it.role)))
        },
        relations to CataloguePage(
            items = fetched.relations.sortedWith(InPageOrder).map {
                CatalogueItem.Media(it.card, edgeToJson(RelationEdge.serializer(), RelationEdge(it.relation)))
            },
            hasNextPage = false,
        ),
    )

    fun sections(stored: Map<String, List<CatalogueItem>>, options: ViewerOptionValues) = MediaSections(
        characters = stored[characters]?.filterIsInstance<CatalogueItem.Person>()?.map {
            val edge = it.edge(CharacterEdge.serializer())
            MediaCharacter(it.card, edge?.role, edge?.voiceActor?.toCard())
        },
        staff = stored[staff]?.filterIsInstance<CatalogueItem.Person>()?.map {
            MediaStaff(it.card, it.edge(StaffEdge.serializer())?.role)
        },
        relations = stored[relations]?.filterIsInstance<CatalogueItem.Media>()?.map {
            RelatedMedia(it.card, it.edge(RelationEdge.serializer())?.relation ?: MediaRelation.OTHER)
        },
        titleLanguage = options.titleLanguage,
        nameLanguage = options.staffNameLanguage,
    )
}

private fun <T> FetchedPage<T>.toPage(toItem: (T) -> CatalogueItem) = CataloguePage(items.map(toItem), hasNextPage)

private fun FetchedCharacter.edge(): String =
    edgeToJson(CharacterEdge.serializer(), CharacterEdge(role, voiceActor?.toStoredVoiceActor()))

/** By what they are to the title, and then the oldest first. One without a date comes last. */
private val InPageOrder: Comparator<FetchedRelation> = compareBy(
    { it.relation },
    { it.startDate.year ?: Int.MAX_VALUE },
    { it.startDate.month ?: Int.MAX_VALUE },
    { it.startDate.day ?: Int.MAX_VALUE },
)
