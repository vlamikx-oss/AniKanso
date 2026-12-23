// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso

import android.app.Application
import dev.vlamikx.anikanso.app.shared.AppGraph
import dev.vlamikx.anikanso.app.shared.createAppGraph
import dev.vlamikx.anikanso.app.shared.startSyncTriggers
import dev.vlamikx.anikanso.core.designsystem.adaptive.enableDeviceTraits

class AniKansoApplication : Application() {

    /** The dependency graph, created once for the whole process. */
    val graph: AppGraph by lazy { createAppGraph(this, offlineSample = BuildConfig.OFFLINE_SAMPLE) }

    override fun onCreate() {
        super.onCreate()
        enableDeviceTraits()
        graph.startSyncTriggers()
    }
}
