// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.common

import kotlinx.coroutines.flow.StateFlow

/** Whether the device has a working network, as far as the app can tell. */
interface Connectivity {

    /** Going from false to true is the network returning. The Offline sample is always online (ADR-0070). */
    val online: StateFlow<Boolean>
}
