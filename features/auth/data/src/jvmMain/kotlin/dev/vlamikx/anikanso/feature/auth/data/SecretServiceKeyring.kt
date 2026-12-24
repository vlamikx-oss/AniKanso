// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.withContext
import org.freedesktop.dbus.DBusPath
import org.freedesktop.dbus.errors.NoReply
import org.freedesktop.dbus.errors.ServiceUnknown
import org.freedesktop.dbus.errors.Timeout
import org.freedesktop.dbus.exceptions.DBusExecutionException
import org.freedesktop.dbus.exceptions.NotConnected
import org.freedesktop.dbus.interfaces.DBus
import org.freedesktop.dbus.types.UInt32
import org.freedesktop.dbus.types.Variant
import org.purejava.secret.api.Collection
import org.purejava.secret.api.ConnectionManager
import org.purejava.secret.api.DBusMessageHandler.DBusResult
import org.purejava.secret.api.EncryptedSession
import org.purejava.secret.api.Item
import org.purejava.secret.api.Prompt
import org.purejava.secret.api.Service
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * The keyring of a Linux desktop, such as GNOME's or KDE's, over the Secret Service API on D-Bus (ADR-0069). The token is
 * one item in the default collection. A debug run has an item of its own (ADR-0071).
 */
@ContributesBinding(AppScope::class)
@Inject
internal class SecretServiceKeyring(
    buildInfo: BuildInfo,
    private val dispatchers: DispatcherProvider,
    private val prompts: KeyringPromptGate,
) : Keyring {

    // Users see the label in their keyring app. The attribute is what the item is found by, so it never changes.
    private val label = if (buildInfo.debug) "AniKanso debug – AniList login" else "AniKanso – AniList login"
    private val attributes = mapOf("application" to if (buildInfo.debug) "$BUS_NAME.debug" else BUS_NAME)

    override val isExpected: Boolean = true

    // Asked once a run: a missing bus takes seconds to give up on, and none turns up later. Without one, the library's
    // classes can't even be loaded.
    private val hasSessionBus by lazy {
        runSuspendCatching { ConnectionManager.getInstance().connection != null }
            .onFailure { log.w(it) { "The session bus can't be reached" } }
            .getOrDefault(false)
    }

    override suspend fun unlock(): KeyringAnswer<Unit> = whenOpen { _, _ -> }

    override suspend fun read(): KeyringAnswer<String?> = whenOpen(mayCreate = false) { service, collection ->
        collection.items().firstOrNull()?.let { item ->
            service.encrypted { session ->
                val secret = checkNotNull(Item(item).getSecret(session.session)) { "The keyring kept its secret" }
                String(session.decrypt(secret))
            }
        }
    }

    override suspend fun store(token: String): KeyringAnswer<Unit> = whenOpen { service, collection ->
        val created = service.encrypted { session ->
            collection.createItem(Item.createProperties(label, attributes), session.encrypt(token), true).orThrow()
        }
        if (created.a.isNothing) checkNotNull(created.b.ask()) { "The keyring didn't take the token" }
    }

    override suspend fun delete() {
        whenOpen(mayAsk = false, mayCreate = false) { _, collection ->
            collection.items().forEach { Item(it).delete().orThrow() }
        }
    }

    /** Where the default collection is. If nothing on the bus answers, KDE's wallet may only need a start. */
    private fun defaultCollection(): DBusPath {
        val answer = Service().readAlias(DEFAULT_ALIAS)
        if (answer !is DBusResult.Failure || !answer.error().hasCause { it is ServiceUnknown }) return answer.orThrow()
        startKdeWallet()
        return Service().readAlias(DEFAULT_ALIAS).orThrow()
    }

    private fun Collection.items(): List<DBusPath> = searchItems(attributes).orThrow()

    /**
     * Runs [block] with the default collection once it is open. Unless it [mayAsk] the user, a locked one stays so. Unless
     * it [mayCreate] one, a computer without any counts as locked: there is nothing in it to read or delete.
     */
    private suspend fun <T> whenOpen(
        mayAsk: Boolean = true,
        mayCreate: Boolean = true,
        block: (Service, Collection) -> T,
    ): KeyringAnswer<T> = withContext(dispatchers.io) {
        if (!hasSessionBus) return@withContext KeyringAnswer.Missing
        // Asking for the default collection starts the keyring, if there is one to start.
        val default = runSuspendCatching { defaultCollection() }.getOrElse {
            log.w(it) { "No keyring answers" }
            return@withContext if (it.isPassing) KeyringAnswer.Locked else KeyringAnswer.Missing
        }
        runSuspendCatching {
            val service = Service()
            val open = service.open(default, mayAsk, mayCreate)
            if (open == null) KeyringAnswer.Locked else KeyringAnswer.Opened(block(service, open))
        }.getOrElse {
            log.w(it) { "The keyring failed" }
            KeyringAnswer.Locked
        }
    }

    /**
     * The collection at [path]. Where there is none yet, it is a new default one if this [mayCreate] one. Null when there is
     * none, or the user doesn't open it.
     */
    private suspend fun Service.open(path: DBusPath, mayAsk: Boolean, mayCreate: Boolean): Collection? {
        if (path.isNothing) return if (mayCreate) createDefault() else null
        val collection = Collection(path)
        if (collection.isLocked.orThrow() && mayAsk) {
            val prompt = unlock(listOf(path)).orThrow().b
            if (!prompt.isNothing) askWithPrompt(prompt)
        }
        return collection.takeUnless { it.isLocked.orThrow() }
    }

    private suspend fun Service.createDefault(): Collection? {
        val created = createCollection(Collection.createProperties(DEFAULT_LABEL), DEFAULT_ALIAS).orThrow()
        val path = created.a.takeUnless { it.isNothing } ?: askWithPrompt(created.b) as? DBusPath
        return path?.takeUnless { it.isNothing }?.let(::Collection)
    }

    /** Shows the [prompt] in front of the app's window. Null when the user doesn't go through with it. */
    private suspend fun askWithPrompt(prompt: DBusPath): Any? {
        prompts.awaitWindow()
        return prompt.ask()
    }
}

/** What identifies the app on the session bus. */
private const val BUS_NAME = "dev.vlamikx.anikanso"

/** The Secret Service's name for the collection that takes whatever names no other. */
private const val DEFAULT_ALIAS = "default"

/** What a new default collection is called, as `libsecret` calls the one it makes. */
private const val DEFAULT_LABEL = "Default keyring"

/** How long a prompt waits for the user, who may be away. Every request for the token waits with it. */
private const val PROMPT_MINUTES = 5L

/**
 * The name the bus starts KDE's wallet by. KDE has no file that lets the bus start it as the Secret Service, so before
 * something else in the session has started the wallet, there seems to be no keyring.
 */
private const val KDE_WALLET = "org.kde.secretservicecompat"

/** The Secret Service writes "/" for no object. */
private val DBusPath.isNothing: Boolean get() = path == "/"

/** Starts KDE's wallet, which then answers as the Secret Service. It does nothing where there is none that starts. */
private fun startKdeWallet() {
    try {
        ConnectionManager.getInstance().connection
            .getRemoteObject("org.freedesktop.DBus", "/org/freedesktop/DBus", DBus::class.java)
            .StartServiceByName(KDE_WALLET, UInt32(0))
    } catch (e: DBusExecutionException) {
        if (e.isPassing) throw e
        log.i { "No wallet of KDE's starts: ${e.message}" }
    }
}

/** Runs [block] with a session that encrypts secrets on their way over the bus. */
private fun <T> Service.encrypted(block: (EncryptedSession) -> T): T {
    val session = EncryptedSession(this)
    check(session.setupEncryptedSession()) { "The keyring opened no session" }
    return try {
        block(session)
    } finally {
        session.clear()
    }
}

/** Shows the prompt at this path, and gives its result. Null when the user dismisses it or doesn't answer it. */
private fun DBusPath.ask(): Any? {
    val answer = CompletableFuture<Variant<*>?>()
    val prompt = Prompt(this)
    prompt.addCompletedHandler { dismissed, result -> answer.complete(result.takeUnless { dismissed }) }
    // The ID of the app's window, which Compose doesn't give. "0" is none.
    prompt.prompt("0")
    return try {
        answer.get(PROMPT_MINUTES, TimeUnit.MINUTES)?.value
    } catch (_: TimeoutException) {
        prompt.dismiss()
        null
    }
}

/** Whether another try may find the keyring: it didn't answer in time, or the connection dropped. */
private val Throwable.isPassing: Boolean
    get() = hasCause { it is NoReply || it is Timeout || it is NotConnected }

private fun Throwable.hasCause(matches: (Throwable) -> Boolean): Boolean =
    generateSequence(this) { it.cause }.any(matches)

private fun <T> DBusResult<T>.orThrow(): T = when (this) {
    is DBusResult.Success -> value()
    is DBusResult.Failure -> throw error()
}

private val log = Logger.withTag("Keyring")
