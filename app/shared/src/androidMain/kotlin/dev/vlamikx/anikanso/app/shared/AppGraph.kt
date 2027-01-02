// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.annotation.DrawableRes
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.Configuration
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotifier
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.DependencyGraph
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.createGraphFactory

/** The Android dependency graph. */
@DependencyGraph(AppScope::class)
interface AppGraph : AppGraphBase {

    /** The work that [BackgroundWork] starts and stops, which the host tests check. */
    val backgroundJobs: Set<BackgroundJob>

    /** Posts the app's notifications, which the host tests check. */
    val systemNotifier: SystemNotifier

    /** When to ask for the permission to post them. */
    val notificationPermission: NotificationPermission

    /** How WorkManager starts. */
    val workConfiguration: Configuration

    @DependencyGraph.Factory
    fun interface Factory {
        fun create(@Provides app: AndroidApp, @Provides buildInfo: BuildInfo): AppGraph
    }
}

/**
 * What the app's entry point gives to the code that runs without a screen: the application's [context], the
 * [notificationIcon], and the scheme and the host of our deep links, which the manifest's intent filter declares.
 */
class AndroidApp(
    context: Context,
    @param:DrawableRes val notificationIcon: Int,
    val deepLinkScheme: String,
    val deepLinkHost: String,
) {
    val context: Context = context.applicationContext
}

/**
 * Sets up logging and creates the graph. Call it once, from the `Application`. [offlineSample] is the app's
 * `BuildConfig.OFFLINE_SAMPLE`: whether to run on the bundled sample data instead of the live API. The others are its
 * `ANILIST_CLIENT_ID`, `VERSION_NAME` and `VERSION_CODE`.
 */
fun createAppGraph(
    app: AndroidApp,
    offlineSample: Boolean,
    aniListClientId: String,
    versionName: String,
    versionCode: Int,
): AppGraph {
    // The debug build type is the debuggable one, so the entry point doesn't have to pass its `BuildConfig` in.
    val buildInfo = BuildInfo(
        debug = app.context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
        offlineSample = offlineSample,
        aniListClientId = aniListClientId,
        versionName = versionName,
        versionCode = versionCode,
    )
    configureLogging(buildInfo)
    return createGraphFactory<AppGraph.Factory>().create(app, buildInfo)
}

/**
 * Starts the automatic Syncs and the background work. Call it once, from the `Application`, so that it sees the first
 * screen start.
 */
fun startBackgroundWork(graph: AppGraph) {
    graph.syncTriggers.startOnAndroid(ProcessLifecycleOwner.get().lifecycle)
    graph.backgroundWork.start()
}

/** Gives [uri], AniList's redirect at the end of a login, to the login that waits for it, if one does. */
fun loginRedirected(graph: AppGraph, uri: String) = graph.loginRedirects.arrived(uri)

/** What WorkManager starts with, for the `Application` to give it. */
fun workConfiguration(graph: AppGraph): Configuration = graph.workConfiguration
