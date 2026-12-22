// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.datastore

import co.touchlab.kermit.Logger
import okio.FileHandle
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
 * Where files have no POSIX permissions, as on Windows, it writes plainly and says so in the log.
 */
internal class OwnerOnlyFileSystem(delegate: FileSystem = SYSTEM) : ForwardingFileSystem(delegate) {

    /** How DataStore writes. */
    override fun openReadWrite(file: Path, mustCreate: Boolean, mustExist: Boolean): FileHandle {
        // A file that must exist and doesn't is the delegate's to refuse.
        val closed = (!mustExist || exists(file)) && closeToOthers(file, mustCreate)
        return super.openReadWrite(file, mustCreate = mustCreate && !closed, mustExist = mustExist)
    }

    override fun sink(file: Path, mustCreate: Boolean): Sink {
        val closed = closeToOthers(file, mustCreate)
        return super.sink(file, mustCreate = mustCreate && !closed)
    }

    /** Makes [file], or takes it from everyone but its owner. False where that can't be done. */
    private fun closeToOthers(file: Path, mustCreate: Boolean): Boolean {
        val target = file.toNioPath()
        if ("posix" !in target.fileSystem.supportedFileAttributeViews()) {
            log.w { "$file isn't protected from other users: files have no POSIX permissions here" }
            return false
        }
        if (mustCreate || !Files.exists(target)) {
            Files.createFile(target, PosixFilePermissions.asFileAttribute(OwnerOnly))
        } else {
            Files.setPosixFilePermissions(target, OwnerOnly)
        }
        return true
    }
}

private val OwnerOnly = setOf(OWNER_READ, OWNER_WRITE)

private val log = Logger.withTag("Session")
