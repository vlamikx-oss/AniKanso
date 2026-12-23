// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.InMemorySessionFile
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.auth.domain.ViewerToken
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlin.io.encoding.Base64
import kotlin.time.Clock
import kotlin.time.Instant

/** A token as AniList signs them, with [payload] for its claims. */
internal fun jwt(payload: String): String =
    "header.${Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT).encode(payload.encodeToByteArray())}.signature"

/** The token of [viewerId]'s login. A different [login] of the same Viewer is a different token. */
internal fun token(viewerId: Int, expiresAt: Instant, login: String = "first"): ViewerToken =
    checkNotNull(viewerTokenOf(jwt("""{"jti":"$login","sub":"$viewerId","exp":${expiresAt.epochSeconds}}""")))

/**
 * Starts the app on [file] and runs [block] with its [TokenStore]. [storedViewer] is the Viewer with data on the device:
 * nobody, unless the test says so. There is no
 * [keyring] on Android, as here by default.
 */
internal suspend fun <T> TestScope.withTokenStore(
    file: InMemorySessionFile,
    storedViewer: StoredViewer = StoredViewer { null },
    clock: Clock = testClock(),
    keyring: Keyring = NoKeyringExpected,
    block: suspend (TokenStore) -> T,
): T = file.withStore { store ->
    val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
    block(TokenStore(SavedLogin(store, keyring), storedViewer, clock, dispatchers))
}

/** Runs [block] with an empty database, on the test's own time. */
internal suspend fun <T> TestScope.withDatabase(block: suspend (AppDatabase) -> T): T {
    val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
    return try {
        block(database)
    } finally {
        database.close()
    }
}

/** The Viewer [id] as the database keeps them. */
internal fun viewer(id: Int): ViewerEntity = ViewerEntity(
    id = id,
    name = "Viewer $id",
    avatarMedium = "m",
    avatarLarge = "l",
    bannerImage = null,
    siteUrl = "https://anilist.co/user/$id",
    titleLanguage = TitleLanguage.ENGLISH,
    staffNameLanguage = StaffNameLanguage.ROMAJI,
    displayAdultContent = false,
    scoreFormat = ScoreFormat.POINT_100,
    animeCustomLists = listOf("Second", "First"),
    mangaCustomLists = emptyList(),
    advancedScoringEnabled = false,
    advancedScoringSections = listOf("Story"),
)
