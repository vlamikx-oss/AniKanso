// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.navigation

import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.plus

/**
 * The configuration every back stack is created with: `rememberNavBackStack(navSavedStateConfiguration(…), startKey)`.
 *
 * [navKeySerializers] holds one module per Feature, contributed by its `api` Layer, that registers the Feature's keys
 * as subclasses of `NavKey`. Navigation 3 can find key serializers by reflection on Android only, so desktop crashes
 * on a key that isn't registered here (ADR-0042).
 */
fun navSavedStateConfiguration(navKeySerializers: Set<SerializersModule>): SavedStateConfiguration =
    SavedStateConfiguration {
        serializersModule = navKeySerializers.fold(SerializersModule {}) { merged, module -> merged + module }
    }
