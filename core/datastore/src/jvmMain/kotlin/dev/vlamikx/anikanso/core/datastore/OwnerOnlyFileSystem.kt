// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.datastore

import co.touchlab.kermit.Logger
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.Path
import okio.Sink
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermission.OWNER_READ
import java.nio.file.attribute.PosixFilePermission.OWNER_WRITE
import java.nio.file.attribute.PosixFilePermissions

/**
 * Writes every file so that only its owner can read it (0600), from before its first byte. DataStore writes a new file
 * beside the old one and moves it there, so each write needs this again.
 *
 * Where files have no POSIX permissions, which on a supported desktop they do, it writes plainly and says so in the log.
 */
internal class OwnerOnlyFileSystem(delegate: FileSystem = SYSTEM) : ForwardingFileSystem(delegate) {

    override fun sink(file: Path, mustCreate: Boolean): Sink {
        val target = file.toNioPath()
        if ("posix" !in target.fileSystem.supportedFileAttributeViews()) {
            log.w { "$file is readable by other users: there are no POSIX permissions here" }
            return super.sink(file, mustCreate)
        }
        if (mustCreate || !Files.exists(target)) {
            Files.createFile(target, PosixFilePermissions.asFileAttribute(OwnerOnly))
        } else {
            Files.setPosixFilePermissions(target, OwnerOnly)
        }
        return super.sink(file, mustCreate = false)
    }
}

private val OwnerOnly = setOf(OWNER_READ, OWNER_WRITE)

private val log = Logger.withTag("Session")
