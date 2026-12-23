// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.withType

/** The form that "Report a problem" fills in. */
private const val BUG_REPORT_FORM = ".github/ISSUE_TEMPLATE/bug_report.yml"

/**
 * For the module that links to GitHub's bug form: its tests find the form in the system property
 * `anikanso.bugReportForm`, and run again when it changes.
 */
class BugReportFormConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        val form = isolated.rootProject.projectDirectory.file(BUG_REPORT_FORM)
        tasks.withType<Test>().configureEach {
            inputs.file(form).withPropertyName("bugReportForm").withPathSensitivity(PathSensitivity.RELATIVE)
            systemProperty("anikanso.bugReportForm", form.asFile.absolutePath)
        }
    }
}
