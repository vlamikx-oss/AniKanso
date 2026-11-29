// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// The settings file: one Preferences DataStore, read and written through typed settings (ADR-0008).
plugins {
    id("anikanso.kmp.library")
    id("anikanso.metro")
}

kotlin {
    // `PlatformDataStoreBindings` is an `expect object`, the same seam as the database's (ADR-0053).
    compilerOptions.freeCompilerArgs.add("-Xexpect-actual-classes")
    sourceSets {
        commonMain.dependencies {
            // `api`, because the bindings take `DispatcherProvider`, and on desktop `AppDirs`.
            api(project(":core:common"))
            // `api`, because a `SettingsStore` is made from a `DataStore`, which a test makes on a fake file system.
            api(libs.datastore.preferences.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
