// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.MessageText
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.library.api.OutboxEvent
import dev.vlamikx.anikanso.feature.library.api.SetAside
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.add_back
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.already_there
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.deletion_lost
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.edit_rejected
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.newer_kept
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.newer_kept_entries
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.remove_anyway
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.removed_elsewhere
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.use_mine
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryOutbox
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** What the Viewer is told about the Outbox, and what each button does (ADR-0066). */
@OptIn(ExperimentalCoroutinesApi::class) // The virtual time.
class OutboxMessagesTest {

    private val outbox = FakeLibraryOutbox()
    private val repository = FakeLibraryRepository()
    private val session = FakeSession(SessionState.LoggedIn(viewerId = 7))
    private val posted = mutableListOf<AppMessage>()

    private val frieren = MediaTitle(romaji = "Sousou no Frieren", english = "Frieren", native = null)
    private val setAside = object : SetAside {}

    @Test
    fun eachEventHasItsWordsAndAButtonThatBringsBackWhatWasSetAside() = messagesTest {
        val frieren = listOf("Frieren")
        val cases = listOf<Triple<OutboxEvent, MessageText, StringResource>>(
            Triple(
                OutboxEvent.NewerKept(listOf(this@OutboxMessagesTest.frieren), setAside),
                MessageText.Plain(Res.string.newer_kept, frieren),
                Res.string.use_mine,
            ),
            Triple(
                OutboxEvent.NewerKept(List(3) { this@OutboxMessagesTest.frieren }, setAside),
                MessageText.Counted(Res.plurals.newer_kept_entries, 3),
                Res.string.use_mine,
            ),
            Triple(
                OutboxEvent.AlreadyThere(1, this@OutboxMessagesTest.frieren, setAside),
                MessageText.Plain(Res.string.already_there, frieren),
                Res.string.use_mine,
            ),
            Triple(
                OutboxEvent.RemovedElsewhere(1, this@OutboxMessagesTest.frieren, setAside),
                MessageText.Plain(Res.string.removed_elsewhere, frieren),
                Res.string.add_back,
            ),
            Triple(
                OutboxEvent.DeletionLost(1, this@OutboxMessagesTest.frieren, setAside),
                MessageText.Plain(Res.string.deletion_lost, frieren),
                Res.string.remove_anyway,
            ),
        )
        for ((index, case) in cases.withIndex()) {
            val (event, text, button) = case
            outbox.events.emit(event)
            runCurrent()

            assertEquals(text, posted.last().text)
            assertEquals(button, posted.last().action?.label)
            assertEquals(index, outbox.broughtBack.size, "nothing happens by itself")

            posted.last().action?.run()
            runCurrent()
            assertEquals(List(index + 1) { setAside }, outbox.broughtBack)
        }
    }

    @Test
    fun aTitleThatWasThereWithTheSameValuesHasNoButton() = messagesTest {
        outbox.events.emit(OutboxEvent.AlreadyThere(1, frieren, mine = null))
        runCurrent()

        assertEquals(MessageText.Plain(Res.string.already_there, listOf("Frieren")), posted.single().text)
        assertNull(posted.single().action)
    }

    @Test
    fun aRejectedEditHasNoButton() = messagesTest {
        outbox.events.emit(OutboxEvent.Rejected(1, frieren))
        runCurrent()

        assertEquals(MessageText.Plain(Res.string.edit_rejected, listOf("Frieren")), posted.single().text)
        assertNull(posted.single().action)
    }

    @Test
    fun aGuestIsNotToldWhatBecameOfTheEditsOfWhoLoggedOut() = messagesTest {
        session.state.value = SessionState.Guest

        outbox.events.emit(OutboxEvent.NewerKept(listOf(frieren), setAside))
        runCurrent()

        assertEquals(emptyList(), posted)
    }

    @Test
    fun theTitleIsInTheViewersLanguage() = messagesTest {
        repository.titleLanguage.value = TitleLanguage.ROMAJI

        outbox.events.emit(OutboxEvent.Rejected(1, frieren))
        runCurrent()

        assertEquals(MessageText.Plain(Res.string.edit_rejected, listOf("Sousou no Frieren")), posted.single().text)
    }

    private fun messagesTest(test: suspend TestScope.() -> Unit) = runTest {
        backgroundScope.launch { OutboxMessages(outbox, repository, { posted += it }, session).postMessages() }
        runCurrent()
        test()
    }
}
