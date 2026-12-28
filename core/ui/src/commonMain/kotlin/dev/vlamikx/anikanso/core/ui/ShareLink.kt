// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.Clipboard
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.copy_link
import dev.vlamikx.anikanso.core.resources.generated.resources.link_copied
import dev.vlamikx.anikanso.core.resources.generated.resources.share
import org.jetbrains.compose.resources.stringResource

/** Offers a link to the device's other apps, or null where the system has no way to share, as on the desktop. */
@Composable
expect fun rememberShareLink(): ((url: String) -> Unit)?

/** Shares [url] with [share], which is from [rememberShareLink], or copies it to this and says so where that is null. */
suspend fun Clipboard.shareOrCopy(url: String, share: ((url: String) -> Unit)?, messages: AppMessages) {
    if (share != null) {
        share(url)
    } else if (copyIfPossible(url) && !systemConfirmsCopies) {
        messages.post(AppMessage(MessageText.Plain(Res.string.link_copied), replacesSameText = true))
    }
}

/** Shares the link to a page, or copies it where the system [can't share][canShare]. */
@Composable
fun ShareButton(onClick: () -> Unit, canShare: Boolean, modifier: Modifier = Modifier) {
    ControlHint(stringResource(if (canShare) Res.string.share else Res.string.copy_link)) { label ->
        IconButton(onClick = onClick, modifier = modifier.then(label).pointerHoverIcon(PointerIcon.Hand)) {
            Icon((if (canShare) AppIcons.Share else AppIcons.Copy).painter(), contentDescription = null)
        }
    }
}
