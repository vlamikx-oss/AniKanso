// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.common

/** How urgent a request to AniList is. The one throttle in `core:network` sends in this order (ADR-0073). */
enum class Lane {
    /** Someone waits for the answer or looks at it: a screen's load, a page, a search. It always goes first. */
    Now,

    /** Automatic work: a background Sync, the Outbox's own flush. It waits while the budget runs low. */
    Later,
}
