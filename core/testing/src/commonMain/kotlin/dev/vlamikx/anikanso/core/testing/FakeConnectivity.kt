// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.testing

import dev.vlamikx.anikanso.core.common.Connectivity
import kotlinx.coroutines.flow.MutableStateFlow

/** A network that a test takes away and gives back by setting [online]. */
class FakeConnectivity : Connectivity {
    override val online = MutableStateFlow(true)
}
