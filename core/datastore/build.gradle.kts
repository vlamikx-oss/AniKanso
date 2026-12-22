// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// The settings file: one Preferences DataStore, read and written through typed settings (ADR-0008). And the session
// file, a second one, encrypted on Android and readable by its owner alone on desktop (ADR-0069).
plugins {
    id("anikanso.kmp.library")
    // The encryption is Android code.
    id("anikanso.android.hosttest")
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
        androidMain.dependencies {
            implementation(libs.datastore.tink)
            // Called directly for the key in the Android Keystore, and newer than the one `datastore-tink` brings.
            implementation(appLibs.tink.android)
        }
        jvmMain.dependencies {
            implementation(libs.kermit)
        }
        named("androidHostTest") {
            dependencies {
                implementation(libs.robolectric)
                implementation(libs.kotlinx.coroutines.test)
            }
        }
    }
}
