// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import dev.vlamikx.anikanso.core.common.Connectivity
import dev.vlamikx.anikanso.core.designsystem.component.StoredImage
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.settings.domain.SettingsViewer
import dev.vlamikx.anikanso.feature.settings.domain.SettingsViewerRepository
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Puts together what Account shows from what the device has of the Viewer, their Session and the connection. */
@Inject
internal class ViewerStates(
    private val viewers: SettingsViewerRepository,
    private val session: Session,
    private val connectivity: Connectivity,
) {

    /** The Viewer as the device has them. Null for a Guest. */
    fun shown(): Flow<ViewerState?> =
        combine(viewers.viewer(), session.state, session.keptWithoutKeyring, connectivity.online, ::viewerState)
}

/** The [viewer] as the page shows it, which a Guest's page never does. */
private fun viewerState(
    viewer: SettingsViewer?,
    session: SessionState,
    keptWithoutKeyring: Boolean,
    online: Boolean,
): ViewerState? {
    if (viewer == null || session == SessionState.Guest) return null
    val hasAvatar = viewer.avatarMedium != null || viewer.avatarLarge != null
    return ViewerState(
        name = viewer.name,
        avatar = if (hasAvatar) StoredImage.portrait(viewer.avatarMedium, viewer.avatarLarge) else null,
        keptWithoutKeyring = keptWithoutKeyring,
        options = viewer.options,
        lock = when {
            session is SessionState.Lapsed -> OptionsLock.LoggedOut
            !online -> OptionsLock.Offline
            else -> null
        },
    )
}
