// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.network.TokenSource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

/** Gives the dependency graph a [TokenSource] without a token: nobody can log in yet, so every request is a Guest's. */
@ContributesTo(AppScope::class)
@BindingContainer
object TokenBindings {

    @Provides
    fun provideTokenSource(): TokenSource = NoToken
}

private object NoToken : TokenSource {
    override suspend fun current(): String? = null

    override suspend fun reportRefused(token: String) = Unit

    override suspend fun refresh(): String? = null
}
