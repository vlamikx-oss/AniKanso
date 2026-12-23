// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import dev.vlamikx.anikanso.core.common.Connectivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The [Connectivity] of the Offline sample, which needs no network (ADR-0070). */
internal object AlwaysOnline : Connectivity {
    override val online: StateFlow<Boolean> = MutableStateFlow(true)
}
