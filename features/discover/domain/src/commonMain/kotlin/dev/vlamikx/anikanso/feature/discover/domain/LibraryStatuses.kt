// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.domain

import dev.vlamikx.anikanso.core.model.MediaListStatus

/**
 * The status of each title in the Viewer's Library, by the id of its media. Until the Library [isFetched] for the first
 * time after a login, a title that isn't here may still be in it on AniList.
 */
data class LibraryStatuses(val byMedia: Map<Int, MediaListStatus>, val isFetched: Boolean)
