// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mikepenz.aboutlibraries.entity.Developer
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.entity.License
import dev.vlamikx.anikanso.core.designsystem.component.CenteredPane
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import kotlinx.collections.immutable.persistentListOf

@FormFactorPreviews
@Composable
internal fun LicencesScreenPreview() {
    AniKansoPreview { LicencesScreen(LicencesState(PreviewLibraries), onEvent = {}) }
}

/** What the dialog of a library shows. */
@FormFactorPreviews
@Composable
internal fun LicenceTextPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            CenteredPane(maxWidth = SettingsMaxWidth) {
                LicenceText(PreviewLibraries.first(), Modifier.padding(AniKansoTheme.spacing.medium))
            }
        }
    }
}

/** AniKanso and made-up libraries: one with a long name and no version, one under two licences. */
internal val PreviewLibraries = persistentListOf(
    appEntry(version = "1.2.0", licenceText = PREVIEW_LICENCE),
    previewLibrary("Kasane", "Aoi Tanabe", "3.7.0", listOf("Apache License 2.0")),
    previewLibrary(
        name = "Komorebi Multiplatform Runtime for Adaptive Layouts and Navigation",
        author = "The Komorebi Project and its many contributors around the world",
        version = null,
        licences = listOf("MIT License"),
    ),
    previewLibrary("Shizuku", "Ren Okabe", "0.9.11", listOf("Apache License 2.0", "BSD 3-Clause License")),
)

private fun previewLibrary(name: String, author: String, version: String?, licences: List<String>) = Library(
    uniqueId = "sample:${name.lowercase()}",
    artifactVersion = version,
    name = name,
    description = null,
    website = null,
    developers = listOf(Developer(author, organisationUrl = null)),
    organization = null,
    scm = null,
    licenses = licences.mapTo(LinkedHashSet()) { License(it, url = null, licenseContent = PREVIEW_LICENCE, hash = it) },
)

/** Laid out as the licences are: lines of 80 columns, blank lines between paragraphs, and an address in brackets. */
private const val PREVIEW_LICENCE = """                    EXAMPLE PUBLIC LICENCE
                       Version 3, 29 June 2007

 Copyright (C) 2007 Example Foundation, Inc. <https://example.org/>
 Everyone is permitted to copy and distribute verbatim copies
 of this licence document, but changing it is not allowed.

  The licences for most software and other practical works are designed
to take away your freedom to share and change the works.  By contrast,
this one is intended to guarantee it.
"""
