// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import org.purejava.secret.api.DBusMessageHandler.DBusResult
import kotlin.test.assertIs

/** The desktop's own keyring, on the test's dispatcher. */
internal fun TestScope.keyring(
    debug: Boolean,
    prompts: KeyringPromptGate = KeyringPromptGate(),
): SecretServiceKeyring = SecretServiceKeyring(
    BuildInfo(
        debug = debug,
        offlineSample = false,
        aniListClientId = "59840",
        versionName = "0.1.0",
        versionCode = 1000,
    ),
    TestDispatcherProvider(StandardTestDispatcher(testScheduler)),
    prompts,
)

/** What the keyring answered, or a failed test. */
internal fun <T> DBusResult<T>.succeeded(): T = assertIs<DBusResult.Success<T>>(this).value()
