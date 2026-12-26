// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mikepenz.aboutlibraries.Libs
import com.mikepenz.aboutlibraries.entity.Developer
import com.mikepenz.aboutlibraries.entity.Library
import com.mikepenz.aboutlibraries.entity.License
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.settings.domain.LicenceDefinitions
import dev.vlamikx.anikanso.feature.settings.domain.ShippedLicences
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The licences of the app and of every library in it. All of it comes with the app, so it needs no connection. */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
internal class LicencesViewModel(
    private val shippedLicences: ShippedLicences,
    private val buildInfo: BuildInfo,
    private val dispatchers: DispatcherProvider,
) : ContractViewModel<LicencesState, LicencesEvent, LicencesSideEffect>(LicencesState()) {

    init {
        viewModelScope.launch {
            val definitions = shippedLicences.read()
            val libraries = withContext(dispatchers.default) { librariesOf(definitions) }
            updateState { copy(libraries = libraries) }
        }
    }

    override fun processEvent(event: LicencesEvent) {
        when (event) {
            LicencesEvent.BackClicked -> emitSideEffect(LicencesSideEffect.GoBack)

            is LicencesEvent.LibraryClicked -> updateState {
                copy(open = libraries.find { it.uniqueId == event.id })
            }

            LicencesEvent.LicenceClosed -> updateState { copy(open = null) }
        }
    }

    private fun librariesOf(definitions: LicenceDefinitions): ImmutableList<Library> {
        val app = appEntry(buildInfo.versionName, definitions.appLicence)
        // The builder sorts them by name.
        return (listOf(app) + Libs.Builder().withJson(definitions.libraries).build().libraries).toImmutableList()
    }
}

/** AniKanso, as one more entry of the list. */
internal fun appEntry(version: String, licenceText: String) = Library(
    uniqueId = "dev.vlamikx.anikanso",
    artifactVersion = version,
    name = "AniKanso",
    description = null,
    website = null,
    developers = listOf(Developer(name = "The AniKanso contributors", organisationUrl = null)),
    organization = null,
    scm = null,
    licenses = setOf(
        License(
            name = "GNU General Public License v3.0 or later",
            url = null,
            spdxId = APP_LICENCE,
            licenseContent = licenceText,
            hash = APP_LICENCE,
        ),
    ),
)

private const val APP_LICENCE = "GPL-3.0-or-later"
