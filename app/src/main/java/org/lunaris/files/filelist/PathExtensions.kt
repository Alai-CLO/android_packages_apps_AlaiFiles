/*
 * Copyright (c) 2020 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package org.lunaris.files.filelist

import java8.nio.file.Path
import org.lunaris.files.file.MimeType
import org.lunaris.files.file.isSupportedArchive
import org.lunaris.files.provider.archive.archiveFile
import org.lunaris.files.provider.archive.isArchivePath
import org.lunaris.files.provider.document.isDocumentPath
import org.lunaris.files.provider.document.resolver.DocumentResolver
import org.lunaris.files.provider.linux.isLinuxPath

val Path.name: String
    get() = fileName?.toString() ?: if (isArchivePath) archiveFile.fileName.toString() else "/"

fun Path.toUserFriendlyString(): String = if (isLinuxPath) toFile().path else toUri().toString()

fun Path.isArchiveFile(mimeType: MimeType): Boolean = !isArchivePath && mimeType.isSupportedArchive

val Path.isLocalPath: Boolean
    get() =
        isLinuxPath || (isDocumentPath && DocumentResolver.isLocal(this as DocumentResolver.Path))

val Path.isRemotePath: Boolean
    get() = !isLocalPath
