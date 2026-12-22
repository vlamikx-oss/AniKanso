// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.AppDirs
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.optionValues
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.ViewerOptionValues
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** A Sync of the Offline sample through the app's own dependency graph, with every Feature's steps (ADR-0070). */
class SampleSyncTest {

    private val folder: Path = createTempDirectory("anikanso-sample-sync")

    @AfterTest
    @OptIn(ExperimentalPathApi::class)
    fun deleteFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun `a Sync succeeds and stores the sample Viewer`() = runTest {
        val graph = createGraphFactory<SampleGraph.Factory>().create(
            AppDirs(data = folder.resolve("data"), config = folder.resolve("config"), cache = folder.resolve("cache")),
            BuildInfo(debug = false, offlineSample = true),
        )

        assertEquals(SyncOutcome.Done, graph.syncRunner.syncNow())

        assertEquals(
            ViewerOptionValues(
                titleLanguage = TitleLanguage.ENGLISH,
                staffNameLanguage = StaffNameLanguage.ROMAJI_WESTERN,
                scoreFormat = ScoreFormat.POINT_10_DECIMAL,
                displayAdultContent = true,
            ),
            graph.database.viewerDao().optionValues().first(),
        )
        graph.database.close()
    }
}

/** The desktop's graph, which also gives out its database. */
@DependencyGraph(AppScope::class)
internal interface SampleGraph : AppGraphBase {

    val database: AppDatabase

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(@Provides appDirs: AppDirs, @Provides buildInfo: BuildInfo): SampleGraph
    }
}
