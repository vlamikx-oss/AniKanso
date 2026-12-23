// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso

import android.app.Application
import dev.vlamikx.anikanso.app.shared.AppGraph
import dev.vlamikx.anikanso.app.shared.createAppGraph
import dev.vlamikx.anikanso.app.shared.startBackgroundWork
import dev.vlamikx.anikanso.core.designsystem.adaptive.enableDeviceTraits

class AniKansoApplication : Application() {

    /** The dependency graph, created once for the whole process. */
    val graph: AppGraph by lazy {
        createAppGraph(
            context = this,
            offlineSample = BuildConfig.OFFLINE_SAMPLE,
            aniListClientId = BuildConfig.ANILIST_CLIENT_ID,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
        )
    }

    override fun onCreate() {
        super.onCreate()
        enableDeviceTraits()
        startBackgroundWork(graph)
    }
}
