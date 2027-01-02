// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.content.Context

/** What a test's entry point gives the graph. Its links start with [SCHEME] and [HOST]. */
internal fun testApp(context: Context) =
    AndroidApp(context, notificationIcon = android.R.drawable.star_on, deepLinkScheme = SCHEME, deepLinkHost = HOST)

internal const val SCHEME = "anikanso-test"
internal const val HOST = "app"
