// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import java.text.Normalizer

// Same as on Android: the JDK has it on both, and common code can't see it.
internal actual fun String.toCompatibleParts(): String = Normalizer.normalize(this, Normalizer.Form.NFKD)

internal actual fun String.toComposed(): String = Normalizer.normalize(this, Normalizer.Form.NFC)
