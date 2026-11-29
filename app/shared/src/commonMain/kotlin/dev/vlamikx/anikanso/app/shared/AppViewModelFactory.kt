// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.lifecycle.ViewModel
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.MetroViewModelFactory
import kotlin.reflect.KClass

/**
 * Creates the ViewModel a screen asks for.
 *
 * - A ViewModel without arguments comes from [viewModelProviders]. Its Presentation layer adds it with
 *   `@ContributesIntoMap` and `@ViewModelKey`, and the screen asks for it with `metroViewModel()`.
 * - A ViewModel that takes an argument, such as the id of what it shows, comes from a factory in
 *   [manualAssistedFactoryProviders]. Its Presentation layer adds the factory with `@ContributesIntoMap` and
 *   `@ManualViewModelAssistedFactoryKey`, and the screen asks for the ViewModel with
 *   `assistedMetroViewModel<XxxViewModel, XxxViewModel.Factory> { create(id) }`.
 */
@ContributesBinding(AppScope::class)
@SingleIn(AppScope::class)
@Inject
internal class AppViewModelFactory(
    override val viewModelProviders: Map<KClass<out ViewModel>, () -> ViewModel>,
    override val manualAssistedFactoryProviders:
    Map<KClass<out ManualViewModelAssistedFactory>, () -> ManualViewModelAssistedFactory>,
) : MetroViewModelFactory()
