// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.presentation")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Who is using the app, and the login.
            implementation(project(":features:auth:api"))
            // The "Retry" button.
            implementation(project(":core:resources"))
        }
        commonTest.dependencies {
            implementation(project(":features:auth:testing"))
            implementation(project(":features:settings:testing"))
        }
    }
}

// "Report a problem" fills in this form, and a test compares the two.
tasks.withType<Test>().configureEach {
    val form = isolated.rootProject.projectDirectory.file(".github/ISSUE_TEMPLATE/bug_report.yml")
    inputs.file(form).withPropertyName("bugReportForm").withPathSensitivity(PathSensitivity.RELATIVE)
    systemProperty("anikanso.bugReportForm", form.asFile.absolutePath)
}
