// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import dev.vlamikx.anikanso.core.database.CatalogueItem
import dev.vlamikx.anikanso.core.database.CatalogueListStart
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.database.CatalogueStarts
import dev.vlamikx.anikanso.core.database.CharacterEdge
import dev.vlamikx.anikanso.core.database.FetchedStarts
import dev.vlamikx.anikanso.core.database.RecommendationEdge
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
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import dev.vlamikx.anikanso.feature.media.domain.MediaSections
import dev.vlamikx.anikanso.feature.media.domain.MediaStaff
import dev.vlamikx.anikanso.feature.media.domain.RelatedMedia
import dev.vlamikx.anikanso.feature.media.domain.SectionStart

/** The paged lists of one media, as their starts on its page and as whole lists, which share what is stored. */
internal class SectionLists(
    private val mediaId: Int,
    private val showAdult: Boolean,
    private val voiceActors: VoiceActorLanguage,
) {
    val labels: List<String> = MediaListKind.entries.map(::label)

    fun label(kind: MediaListKind): String = when (kind) {
        MediaListKind.CHARACTERS ->
            pagedListLabel("media:$mediaId:characters", showAdult, voiceActors = voiceActors)

        MediaListKind.STAFF -> pagedListLabel("media:$mediaId:staff", showAdult)

        MediaListKind.RELATIONS -> pagedListLabel("media:$mediaId:relations", showAdult)

        MediaListKind.RECOMMENDATIONS -> pagedListLabel("media:$mediaId:recommendations", showAdult)
    }

    fun starts(fetched: FetchedSections) = FetchedStarts(
        lists = mapOf(
            label(MediaListKind.CHARACTERS) to fetched.characters.toCharacterPage(),
            label(MediaListKind.STAFF) to fetched.staff.toStaffPage(),
            label(MediaListKind.RELATIONS) to fetched.relations.toRelationPage(),
            label(MediaListKind.RECOMMENDATIONS) to fetched.recommendations.toRecommendationPage(),
        ),
        section = fetched.stats,
    )

    fun sections(stored: CatalogueStarts<StoredStats>, options: ViewerOptionValues) = MediaSections(
        characters = stored.lists[label(MediaListKind.CHARACTERS)]
            ?.start<CatalogueItem.Person, _> { it.toCharacter() },
        staff = stored.lists[label(MediaListKind.STAFF)]
            ?.start<CatalogueItem.Person, _> { it.toStaff() },
        relations = stored.lists[label(MediaListKind.RELATIONS)]
            ?.start<CatalogueItem.Media, _> { RelatedMedia(it.card, it.relation()) },
        recommendations = stored.lists[label(MediaListKind.RECOMMENDATIONS)]
            ?.start<CatalogueItem.Media, _> { it.card },
        stats = stored.section?.shownIn(options.scoreFormat),
        titleLanguage = options.titleLanguage,
        nameLanguage = options.staffNameLanguage,
    )
}

/** One page of the list [kind] of the media [mediaId], for its `CatalogueList`. AniList gives every relation at once. */
internal suspend fun MediaRemoteDataSource.listPage(
    mediaId: Int,
    kind: MediaListKind,
    voiceActors: VoiceActorLanguage,
    page: Int,
): Result<CataloguePage> = when (kind) {
    MediaListKind.CHARACTERS -> characters(mediaId, voiceActors, page).map { it.toCharacterPage() }
    MediaListKind.STAFF -> staff(mediaId, page).map { it.toStaffPage() }
    MediaListKind.RELATIONS -> relations(mediaId).map { it.items.toRelationPage().copy(owner = it.owner) }
    MediaListKind.RECOMMENDATIONS -> recommendations(mediaId, page).map { it.toRecommendationPage() }
}

private fun FetchedPage<FetchedCharacter>.toCharacterPage() = toPage {
    val edge = CharacterEdge(it.role, it.voiceActor?.toStoredVoiceActor())
    CatalogueItem.Person(it.card, edgeToJson(CharacterEdge.serializer(), edge))
}

private fun FetchedPage<FetchedStaff>.toStaffPage() = toPage {
    CatalogueItem.Person(it.card, edgeToJson(StaffEdge.serializer(), StaffEdge(it.role)))
}

private fun List<FetchedRelation>.toRelationPage() = CataloguePage(
    items = sortedWith(InPageOrder).map {
        CatalogueItem.Media(it.card, edgeToJson(RelationEdge.serializer(), RelationEdge(it.relation)))
    },
    hasNextPage = false,
)

private fun FetchedPage<FetchedRecommendation>.toRecommendationPage() = toPage {
    CatalogueItem.Media(it.card, edgeToJson(RecommendationEdge.serializer(), RecommendationEdge(it.rating)))
}

private fun <T> FetchedPage<T>.toPage(toItem: (T) -> CatalogueItem) =
    CataloguePage(items.map(toItem), hasNextPage, owner)

internal fun CatalogueItem.Person.toCharacter(): MediaCharacter {
    val edge = edge(CharacterEdge.serializer())
    return MediaCharacter(card, edge?.role, edge?.voiceActor?.toCard())
}

internal fun CatalogueItem.Person.toStaff() = MediaStaff(card, edge(StaffEdge.serializer())?.role)

internal fun CatalogueItem.Media.relation(): MediaRelation =
    edge(RelationEdge.serializer())?.relation ?: MediaRelation.OTHER

private inline fun <reified I : CatalogueItem, T> CatalogueListStart.start(toItem: (I) -> T) =
    SectionStart(items.filterIsInstance<I>().map(toItem), hasMore)

/** By what they are to the title, and then the oldest first. One without a date comes last. */
private val InPageOrder: Comparator<FetchedRelation> = compareBy(
    { it.relation },
    { it.startDate.year ?: Int.MAX_VALUE },
    { it.startDate.month ?: Int.MAX_VALUE },
    { it.startDate.day ?: Int.MAX_VALUE },
)
