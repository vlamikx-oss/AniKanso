// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.core.sample.SampleMedia

/**
 * Invented openings and endings of [title]. The first title has more than its page shows at once, with a spoiler, every
 * fourth one has none, and the others have one of each. Their links lead to the site and to no page of it.
 */
internal fun themeSongsOf(title: SampleMedia): StoredThemeSongs {
    val place = title.card.id - SampleData.FIRST_ID
    if (title.card.type != MediaType.ANIME || place % ANIME_PER_NONE == ANIME_PER_NONE - 1) return StoredThemeSongs()
    val pairs = if (place == 0) LONGEST else 1
    val songs = listOf("OP", "ED").flatMapIndexed { kind, type ->
        List(pairs) { index ->
            val name = place + kind * pairs + index
            StoredThemeSong(
                slug = "$type${index + 1}",
                title = Titles[name % Titles.size],
                performers = listOfNotNull(Performers[name % Performers.size]).map { StoredPerformer(it) },
                entries = listOf(entry(index, isLast = index == pairs - 1, isSpoiler = pairs > 1 && index == 2)),
                url = "https://animethemes.moe/",
            )
        }
    }
    return StoredThemeSongs(songs)
}

/** Each for a dozen episodes, and the last one goes on. */
private fun entry(index: Int, isLast: Boolean, isSpoiler: Boolean): StoredThemeEntry {
    val first = index * EPISODES + 1
    return StoredThemeEntry(
        version = 1,
        episodes = if (isLast) "$first-" else "$first-${first + EPISODES - 1}",
        isSpoiler = isSpoiler,
        isNsfw = false,
    )
}

private val Titles = listOf(
    "Lantern Parade",
    "Harbour of Paper Boats",
    "Ame no Ato de, Mou Ichido Dake Kimi no Namae wo Yobu",
    "Comet Mail",
    "Nemuranai Machi",
    "Salt & Starlight",
    "Tadaima no Uta",
)

/** Nobody knows who performs some songs. */
private val Performers = listOf("The Tidewalkers", "Kohaku Minase", null, "Postbox Orchestra", "Aoi Tomoshibi")

private const val ANIME_PER_NONE = 4
private const val LONGEST = 5
private const val EPISODES = 12
