// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.diffplug.gradle.spotless.SpotlessExtension
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/**
 * Formats every Kotlin file and Gradle script in the repository with ktlint, in the style `.editorconfig` sets
 * (ADR-0017), and starts each with the SPDX header [SPDX_HEADER] (ADR-0061). `./gradlew spotlessApply` fixes what it
 * can; `spotlessCheck`, in `ciCheck`, fails on what is left.
 */
internal fun Project.configureFormatting() {
    pluginManager.apply("com.diffplug.spotless")
    val ktlint = libs.version("ktlint")
    // Spotless reads the rest of `.editorconfig` but not the code style, which it has to be given.
    val codeStyle = mapOf("ktlint_code_style" to "intellij_idea")
    extensions.configure<SpotlessExtension> {
        kotlin {
            target("**/*.kt")
            targetExclude(OUTSIDE_THE_SOURCES)
            ktlint(ktlint).editorConfigOverride(codeStyle)
            licenseHeader(SPDX_HEADER, AFTER_THE_HEADER)
        }
        kotlinGradle {
            target("**/*.gradle.kts")
            targetExclude(OUTSIDE_THE_SOURCES)
            ktlint(ktlint).editorConfigOverride(codeStyle)
            licenseHeader(SPDX_HEADER, AFTER_THE_HEADER)
        }
    }
    ciCheck("spotlessCheck")
}

// REUSE-IgnoreStart

/**
 * The license and copyright of every Kotlin file, in the form REUSE reads (ADR-0061). The copyright belongs to the
 * contributors together, as git records them, so a file carries no copyright line of its own: Spotless would replace
 * it. `init-template.sh --license gpl3` rewrites the identifier, here and in every file.
 */
private const val SPDX_HEADER = "// SPDX-FileCopyrightText: The AniKanso contributors\n" +
    "// SPDX-License-Identifier: GPL-3.0-or-later\n\n"
// REUSE-IgnoreEnd

/**
 * Where the header ends: at the first line that is neither an SPDX line nor blank. A comment that opens the file below
 * the header, such as a module's description, stays.
 */
private const val AFTER_THE_HEADER = "^(?!// SPDX-)(?!$)"

/** Build output and hidden folders, such as `.gradle` and `.git`, hold no file of ours. */
private val OUTSIDE_THE_SOURCES = listOf("**/build/**", ".*/**", "**/.*/**")
