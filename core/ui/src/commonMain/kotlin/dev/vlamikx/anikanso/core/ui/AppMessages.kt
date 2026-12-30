// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.runtime.Composable
import kotlinx.coroutines.Job
import org.jetbrains.compose.resources.PluralStringResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The one channel that every snackbar goes through. The Composition root binds it, and draws them one after another over
 * every screen. Only `presentation` and the Composition root post.
 */
fun interface AppMessages {

    /**
     * Shows [message] after the ones that wait. While no window of the app is visible it is dropped at once, as if
     * dismissed. Call it from any thread.
     */
    fun post(message: AppMessage)
}

/** What a snackbar says and offers. It is never stored. */
class AppMessage(
    val text: MessageText,
    val action: MessageAction? = null,
    /** The message goes once this has ended, such as the scope of the ViewModel that its [action] is for. */
    val owner: Job? = null,
    /** Takes the place of one with the same text, for when it says and does the same, such as another failure. */
    val replacesSameText: Boolean = false,
    /** Called once when the message goes without its [action], also when it was never shown. */
    val onDismiss: () -> Unit = {},
)

/** What a snackbar's button is called, and what it does. It does nothing once the Viewer it was for has logged out. */
class MessageAction(val label: StringResource, val run: () -> Unit)

/** The words of a message, which are looked up when it shows. */
sealed interface MessageText {

    /** A string and its arguments. One of those that is a string resource itself is looked up too. */
    data class Plain(val resource: StringResource, val arguments: List<Any> = emptyList()) : MessageText

    /** A plural, with [count] as its only argument. */
    data class Counted(val resource: PluralStringResource, val count: Int) : MessageText
}

suspend fun MessageText.load(): String = when (this) {
    is MessageText.Plain -> {
        val words = arguments.map { if (it is StringResource) getString(it) else it }
        getString(resource, *Array(words.size) { words[it] })
    }

    is MessageText.Counted -> getPluralString(resource, count, count)
}

@Composable
internal fun MessageText.words(): String = when (this) {
    is MessageText.Plain -> {
        val words = arguments.map { if (it is StringResource) stringResource(it) else it }
        stringResource(resource, *Array(words.size) { words[it] })
    }

    is MessageText.Counted -> pluralStringResource(resource, count, count)
}

/**
 * Posts the messages about what a Feature does by itself, with no screen to say it. Contribute one with
 * `@ContributesIntoSet`. The Composition root runs each for as long as the app does.
 */
fun interface MessageSource {
    suspend fun postMessages()
}
