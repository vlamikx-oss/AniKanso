// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso

import android.app.Application
import androidx.work.Configuration
import dev.vlamikx.anikanso.app.shared.AndroidApp
import dev.vlamikx.anikanso.app.shared.AppGraph
import dev.vlamikx.anikanso.app.shared.createAppGraph
import dev.vlamikx.anikanso.app.shared.startBackgroundWork
import dev.vlamikx.anikanso.app.shared.workConfiguration
import dev.vlamikx.anikanso.core.designsystem.adaptive.enableDeviceTraits

class AniKansoApplication :
    Application(),
    Configuration.Provider {

    /** The dependency graph, created once for the whole process. */
    val graph: AppGraph by lazy {
        createAppGraph(
            AndroidApp(
                context = this,
                notificationIcon = R.drawable.ic_notification,
                deepLinkScheme = BuildConfig.DEEP_LINK_SCHEME,
                deepLinkHost = BuildConfig.DEEP_LINK_HOST,
            ),
            offlineSample = BuildConfig.OFFLINE_SAMPLE,
            aniListClientId = BuildConfig.ANILIST_CLIENT_ID,
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
        )
    }

    /** What WorkManager starts with, the first time anything asks for it. */
    override val workManagerConfiguration: Configuration get() = workConfiguration(graph)

    override fun onCreate() {
        super.onCreate()
        enableDeviceTraits()
        startBackgroundWork(graph)
    }
}
