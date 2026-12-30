// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.core.model.shownScore
import dev.vlamikx.anikanso.core.model.viewerIdOrNull
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.library.api.LibraryEntryActions
import dev.vlamikx.anikanso.feature.library.domain.EditableTitle
import dev.vlamikx.anikanso.feature.library.domain.EntryListing
import dev.vlamikx.anikanso.feature.library.domain.EntryRepository
import dev.vlamikx.anikanso.feature.library.domain.EntryScore
import dev.vlamikx.anikanso.feature.library.domain.StatusPick
import dev.vlamikx.anikanso.feature.library.domain.TrackedEntry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ManualViewModelAssistedFactoryKey
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.seconds

/** The sheet of the media [mediaId], for one opening. It shows what the device has, and stores each change at once. */
@AssistedInject
internal class EditEntryViewModel(
    @Assisted private val mediaId: Int,
    private val session: Session,
    private val repository: EntryRepository,
    private val actions: LibraryEntryActions,
    private val removal: EntryRemoval,
) : ContractViewModel<EditEntryState, EditEntryEvent, EditEntrySideEffect>(
    if (session.state.value.viewerIdOrNull == null) EditEntryState.Guest else EditEntryState.Loading,
) {
    private val failure = MutableStateFlow<LoadFailure?>(null)

    /** One edit after another, each on what the one before it stored. */
    private val editing = Mutex()

    /** The status that was picked last, which the next pick takes back. Only read and written while [editing]. */
    private var lastPick: StatusPick? = null

    /** The notes that were typed and aren't stored yet, and the pause in typing that they wait for. */
    private var typedNotes: String? = null
    private var notesPause: Job? = null

    /** The entry was hidden at some time while the sheet was open, so hiding it again stays on offer. */
    private var wasHidden = false

    /** The entry was removed here, so the sheet is closing and stays as it is until it is gone. */
    private var isClosing = false

    init {
        viewModelScope.launch {
            session.state.map { it.viewerIdOrNull }.distinctUntilChanged().collectLatest { viewerId ->
                if (viewerId == null) show(EditEntryState.Guest) else followTitle()
            }
        }
    }

    override fun processEvent(event: EditEntryEvent) {
        if (isClosing) return
        when (event) {
            is EditEntryEvent.StatusPicked ->
                edit { lastPick = repository.pickStatus(mediaId, event.status, lastPick) }

            is EditEntryEvent.AddPicked -> add(event.status)

            is EditEntryEvent.ScorePicked -> edit { repository.pickScore(mediaId, event.shown) }

            is EditEntryEvent.SectionScorePicked ->
                edit { repository.pickSectionScore(mediaId, event.section, event.value) }

            is EditEntryEvent.EntryChanged -> edit { repository.change(mediaId, event.change) }

            is EditEntryEvent.ListingChanged -> edit { repository.changeListing(mediaId, event.change) }

            is EditEntryEvent.NotesTyped -> typeNotes(event.notes)

            is EditEntryEvent.NotesLeft -> {
                typedNotes = event.notes
                edit { storeNotes() }
            }

            EditEntryEvent.RemoveClicked -> remove()

            EditEntryEvent.RetryClicked -> retry()

            EditEntryEvent.LogInClicked -> emitSideEffect(EditEntrySideEffect.OpenLogin)

            EditEntryEvent.SettingsClicked -> emitSideEffect(EditEntrySideEffect.OpenSettings)
        }
    }

    private fun add(status: MediaListStatus) = edit {
        if (actions.add(mediaId, status)) {
            val added = repository.title(mediaId).first()?.entry
            lastPick = added?.let { StatusPick(before = TrackedEntry.New, after = it) }
        }
    }

    private fun typeNotes(notes: String) {
        typedNotes = notes
        notesPause?.cancel()
        notesPause = viewModelScope.launch {
            delay(NotesPause)
            edit { storeNotes() }
        }
    }

    private fun retry() {
        // A second click finds it loading already.
        if (failure.getAndUpdate { null } != null) viewModelScope.launch { load() }
    }

    /** Closing the sheet right after a click must not lose the change. */
    private fun edit(change: suspend () -> Unit) {
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(NonCancellable) { editing.withLock { change() } }
        }
    }

    /** Only while [editing]. */
    private suspend fun storeNotes() {
        notesPause?.cancel()
        val notes = typedNotes ?: return
        // More can be typed while these are being stored.
        typedNotes = null
        repository.writeNotes(mediaId, notes)
    }

    private fun remove() {
        val title = currentState as? EditEntryState.Title ?: return
        isClosing = true
        edit {
            // An Undo brings back what was typed just before, too.
            storeNotes()
            removal.remove(mediaId, title.media.title.shownIn(title.titleLanguage))
            emitSideEffect(EditEntrySideEffect.Close)
        }
    }

    private suspend fun followTitle() = coroutineScope {
        launch { if (repository.title(mediaId).first() == null) load() }
        combine(repository.title(mediaId), failure, ::toState).collect(::show)
    }

    private suspend fun load() {
        repository.load(mediaId).onFailure { error ->
            logger.w(error) { "Loading the title failed." }
            failure.value = LoadFailure.of(error)
        }
    }

    private fun toState(title: EditableTitle?, failure: LoadFailure?): EditEntryState = when {
        title == null -> failure?.let(EditEntryState::Failed) ?: EditEntryState.Loading

        title.hidden -> EditEntryState.AdultHidden

        else -> EditEntryState.Title(
            media = title.media,
            titleLanguage = title.titleLanguage,
            entry = title.entry,
            score = title.score?.toState(),
            notes = title.notes,
            listing = title.listing?.let {
                wasHidden = wasHidden || it.hidden
                it.toState(wasHidden)
            },
            today = title.today,
        )
    }

    private fun EntryScore.toState() = ScoreState(format, format.shownScore(raw), sections.toImmutableList())

    private fun show(state: EditEntryState) {
        if (!isClosing) updateState { state }
    }

    /** Makes the ViewModel of one title's sheet. */
    @AssistedFactory
    @ManualViewModelAssistedFactoryKey
    @ContributesIntoMap(AppScope::class)
    fun interface Factory : ManualViewModelAssistedFactory {
        fun create(mediaId: Int): EditEntryViewModel
    }
}

/** With [wasHidden], hiding it is on offer without a Custom list too. */
private fun EntryListing.toState(wasHidden: Boolean) = ListingState(
    customLists = customLists.toImmutableList(),
    canHide = customLists.isNotEmpty() || wasHidden,
    hidden = hidden,
    private = private,
)

/** How long typing notes has to pause before they are stored. */
private val NotesPause = 1.seconds
