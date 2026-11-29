// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.common

import java.nio.file.Path

/**
 * The per-user folders the desktop app keeps its files in (ADR-0050).
 *
 * The desktop dependency graph receives this the way the Android graph receives its `Context`. Resolving doesn't
 * create the folders: whoever writes a file creates its parent first.
 */
data class AppDirs(
    /** Files the user would miss, such as the database. */
    val data: Path,
    /** Settings. */
    val config: Path,
    /** Files that can be deleted at any time. */
    val cache: Path,
) {
    companion object {
        /**
         * Resolves the folders. Each one is a folder called [folderName] inside the place the system keeps that kind
         * of file.
         *
         * Linux follows the XDG Base Directory specification. Windows and macOS follow their own conventions, but
         * nobody has run the app there (ADR-0041).
         *
         * The result depends only on [env] and [systemProperty], which default to the real environment.
         */
        fun resolve(
            folderName: String,
            env: (String) -> String? = System::getenv,
            systemProperty: (String) -> String? = System::getProperty,
        ): AppDirs {
            val home = Path.of(
                checkNotNull(systemProperty("user.home")) {
                    "The user.home system property is not set."
                },
            )
            val osName = systemProperty("os.name").orEmpty()
            return when {
                osName.startsWith("Windows") -> windows(folderName, env, home)
                osName.startsWith("Mac") -> macOs(folderName, home)
                else -> xdg(folderName, env, home)
            }
        }

        private fun xdg(folderName: String, env: (String) -> String?, home: Path) = AppDirs(
            data = xdgDir(env("XDG_DATA_HOME"), default = home.resolve(".local/share")).resolve(folderName),
            config = xdgDir(env("XDG_CONFIG_HOME"), default = home.resolve(".config")).resolve(folderName),
            cache = xdgDir(env("XDG_CACHE_HOME"), default = home.resolve(".cache")).resolve(folderName),
        )

        /** The XDG specification says a value that isn't an absolute path is invalid and must be ignored. */
        private fun xdgDir(value: String?, default: Path): Path =
            value?.takeIf { it.startsWith("/") }?.let(Path::of) ?: default

        // macOS and Windows have one folder for both data and settings, so each gets a subfolder.

        private fun macOs(folderName: String, home: Path): AppDirs {
            val library = home.resolve("Library")
            val support = library.resolve("Application Support").resolve(folderName)
            return AppDirs(
                data = support.resolve("data"),
                config = support.resolve("config"),
                cache = library.resolve("Caches").resolve(folderName),
            )
        }

        private fun windows(folderName: String, env: (String) -> String?, home: Path): AppDirs {
            val appData = home.resolve("AppData")
            val roaming = (env("APPDATA").toPathOrNull() ?: appData.resolve("Roaming")).resolve(folderName)
            val local = (env("LOCALAPPDATA").toPathOrNull() ?: appData.resolve("Local")).resolve(folderName)
            return AppDirs(
                data = roaming.resolve("data"),
                config = roaming.resolve("config"),
                cache = local.resolve("cache"),
            )
        }

        /** An empty value would become a path relative to the working directory, so it counts as unset. */
        private fun String?.toPathOrNull(): Path? = this?.takeIf { it.isNotBlank() }?.let(Path::of)
    }
}
