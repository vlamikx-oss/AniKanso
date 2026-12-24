// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.testing

import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.vlamikx.anikanso.feature.library.api.PendingEdits
import kotlinx.coroutines.flow.MutableStateFlow

/** An Outbox that a test fills by setting [pending]. */
class FakeLibraryOutbox : LibraryOutbox {

    override val pending = MutableStateFlow<PendingEdits?>(null)
}
