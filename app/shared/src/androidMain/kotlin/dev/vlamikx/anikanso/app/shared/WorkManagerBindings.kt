// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.content.Context
import android.util.Log
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.MapKey
import dev.zacsweers.metro.Provides
import kotlin.reflect.KClass

/** Makes one kind of worker. Its assisted factory implements this, with `@ContributesIntoMap` and [WorkerKey]. */
interface WorkerCreator {
    fun create(context: Context, parameters: WorkerParameters): ListenableWorker
}

/** The worker that a [WorkerCreator] makes. */
@MapKey
annotation class WorkerKey(val value: KClass<out ListenableWorker>)

/** Makes WorkManager's workers with what the dependency graph has for them (ADR-0072). */
@Inject
class GraphWorkerFactory(private val creators: Map<KClass<out ListenableWorker>, WorkerCreator>) : WorkerFactory() {

    /** Null for a worker that isn't the app's, which WorkManager then makes itself. */
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? = creators.entries.firstOrNull {
        it.key.java.name == workerClassName
    }?.value?.create(appContext, workerParameters)
}

/**
 * How WorkManager starts. The manifest removes its own initializer, so it starts when it is first asked for, with what
 * the `Application` gives it.
 */
@ContributesTo(AppScope::class)
@BindingContainer
object WorkManagerBindings {

    @Provides
    fun provideWorkConfiguration(workers: GraphWorkerFactory, buildInfo: BuildInfo): Configuration =
        Configuration.Builder()
            .setWorkerFactory(workers)
            // As `configureLogging` does for the app's own log (ADR-0018).
            .setMinimumLoggingLevel(if (buildInfo.debug) Log.INFO else Log.WARN)
            .build()
}
