// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.library.api.LibraryEntryActions
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryEntryActions
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryOutbox
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope

/** The Library on the clock of this test: a Guest's, unless the [session] is a Viewer's. */
internal fun TestScope.libraryOf(
    repository: FakeDiscoverRepository,
    session: Session = FakeSession(),
    actions: LibraryEntryActions = FakeLibraryEntryActions(),
    outbox: LibraryOutbox = FakeLibraryOutbox(),
    messages: AppMessages = AppMessages {},
) = DiscoverLibrary(
    session,
    repository,
    actions,
    outbox,
    messages,
    TestDispatcherProvider(StandardTestDispatcher(testScheduler)),
)
