// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    // The shared messages and media UI have screenshot tests, on the Android host.
    id("anikanso.screenshots")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `LoadFailure` turns a repository's `AppError` into what the user is told.
            implementation(project(":core:common"))
            // The tooltip of `BackButton`, and the state component behind `LoadFailureMessage`.
            implementation(project(":core:designsystem"))
            // The values the shared media UI shows.
            implementation(project(":core:model"))
            // The strings of the shared components, such as `LoadFailureMessage`.
            implementation(project(":core:resources"))
            // The items of a row's context menu.
            implementation(libs.kotlinx.collections.immutable)
            // `api`, because every ViewModel in a Presentation layer extends `ContractViewModel` and uses its flows
            // and its logger.
            api(libs.lifecycle.viewmodel)
            api(libs.kotlinx.coroutines.core)
            api(libs.kermit)
            implementation(libs.lifecycle.runtime.compose)
            // What a list that comes in pages shows, by Paging's load states.
            implementation(libs.paging.compose)
        }
        androidMain.dependencies {
            // Tells Android when a screen is drawn.
            implementation(libs.androidx.activity.compose)
        }
        commonTest.dependencies {
            // The virtual clock.
            implementation(project(":core:testing"))
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}
