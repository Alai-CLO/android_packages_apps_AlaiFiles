/*
 * Copyright (c) 2026 Lunaris CLO
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */

package org.lunaris.files.provider.saf

import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.CancellationSignal
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsContract.Root
import android.provider.DocumentsProvider
import org.lunaris.files.BuildConfig
import org.lunaris.files.R
import org.lunaris.files.file.MimeType
import org.lunaris.files.file.guessFromPath
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException

/**
 * Storage Access Framework [DocumentsProvider] for Lunaris Files so SAF clients
 * (including `DocumentFile.fromSingleUri` / `fromTreeUri`) can browse and access
 * local storage roots when Lunaris Files serves as the system picker.
 */
class LunarisDocumentsProvider : DocumentsProvider() {
    override fun onCreate(): Boolean = true

    override fun queryRoots(projection: Array<out String>?): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_ROOT_PROJECTION)
        val ctx = context ?: return result
        for (root in getRoots(ctx)) {
            result.newRow().apply {
                add(Root.COLUMN_ROOT_ID, root.rootId)
                add(Root.COLUMN_DOCUMENT_ID, "${root.rootId}:")
                add(Root.COLUMN_TITLE, root.title)
                add(Root.COLUMN_SUMMARY, root.summary)
                add(
                    Root.COLUMN_FLAGS,
                    Root.FLAG_LOCAL_ONLY or
                        Root.FLAG_SUPPORTS_CREATE or
                        Root.FLAG_SUPPORTS_IS_CHILD
                )
                add(Root.COLUMN_ICON, R.mipmap.launcher_icon)
                add(Root.COLUMN_AVAILABLE_BYTES, root.directory.usableSpace)
                add(Root.COLUMN_CAPACITY_BYTES, root.directory.totalSpace)
                add(Root.COLUMN_MIME_TYPES, "*/*")
            }
        }
        return result
    }

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION)
        val file = getFileForDocId(documentId)
        includeFile(result, documentId, file)
        return result
    }

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        val result = MatrixCursor(projection ?: DEFAULT_DOCUMENT_PROJECTION)
        val parent = getFileForDocId(parentDocumentId)
        val children = parent.listFiles() ?: return result
        for (child in children) {
            val childId = getDocIdForFile(parentDocumentId, child)
            includeFile(result, childId, child)
        }
        return result
    }

    override fun openDocument(
        documentId: String,
        mode: String,
        signal: CancellationSignal?
    ): ParcelFileDescriptor {
        val file = getFileForDocId(documentId)
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.parseMode(mode))
    }

    override fun createDocument(
        parentDocumentId: String,
        mimeType: String,
        displayName: String
    ): String {
        val parent = getFileForDocId(parentDocumentId)
        if (!parent.isDirectory) {
            throw FileNotFoundException("Parent is not a directory: $parentDocumentId")
        }
        var target = File(parent, displayName)
        var counter = 1
        while (target.exists()) {
            val dot = displayName.lastIndexOf('.')
            val candidateName = if (dot > 0 && mimeType != Document.MIME_TYPE_DIR) {
                "${displayName.substring(0, dot)} ($counter)${displayName.substring(dot)}"
            } else {
                "$displayName ($counter)"
            }
            target = File(parent, candidateName)
            counter++
        }
        val created = if (mimeType == Document.MIME_TYPE_DIR) {
            target.mkdirs()
        } else {
            try {
                target.createNewFile()
            } catch (e: IOException) {
                throw FileNotFoundException("Failed to create document: ${e.message}")
            }
        }
        if (!created) {
            throw FileNotFoundException("Failed to create document: ${target.name}")
        }
        return getDocIdForFile(parentDocumentId, target)
    }

    override fun deleteDocument(documentId: String) {
        val file = getFileForDocId(documentId)
        if (!file.deleteRecursively()) {
            throw FileNotFoundException("Failed to delete document: $documentId")
        }
    }

    override fun renameDocument(documentId: String, displayName: String): String {
        val file = getFileForDocId(documentId)
        val parent = file.parentFile
            ?: throw FileNotFoundException("Cannot rename root document: $documentId")
        val target = File(parent, displayName)
        if (target.exists() || !file.renameTo(target)) {
            throw FileNotFoundException("Failed to rename document: $documentId")
        }
        val colonIndex = documentId.indexOf(':')
        val rootId = if (colonIndex >= 0) documentId.substring(0, colonIndex) else ROOT_ID_PRIMARY
        val rootDir = getRootDirectory(rootId)
            ?: throw FileNotFoundException("Missing root for document: $documentId")
        return buildDocId(rootId, rootDir, target)
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean {
        val parent = runCatching { getFileForDocId(parentDocumentId).canonicalPath }.getOrNull()
            ?: return false
        val child = runCatching { getFileForDocId(documentId).canonicalPath }.getOrNull()
            ?: return false
        return child == parent || child.startsWith("$parent${File.separator}")
    }

    private fun includeFile(result: MatrixCursor, documentId: String, file: File) {
        val isDir = file.isDirectory
        val mimeType = if (isDir) {
            Document.MIME_TYPE_DIR
        } else {
            MimeType.guessFromPath(file.absolutePath).value
        }
        var flags = 0
        if (file.canWrite()) {
            flags = flags or Document.FLAG_SUPPORTS_DELETE or Document.FLAG_SUPPORTS_RENAME
            if (isDir) {
                flags = flags or Document.FLAG_DIR_SUPPORTS_CREATE
            } else {
                flags = flags or Document.FLAG_SUPPORTS_WRITE
            }
        }
        result.newRow().apply {
            add(Document.COLUMN_DOCUMENT_ID, documentId)
            add(Document.COLUMN_DISPLAY_NAME, if (documentId.endsWith(':')) file.name.ifEmpty { ROOT_ID_PRIMARY } else file.name)
            add(Document.COLUMN_SIZE, if (isDir) 0L else file.length())
            add(Document.COLUMN_MIME_TYPE, mimeType)
            add(Document.COLUMN_LAST_MODIFIED, file.lastModified())
            add(Document.COLUMN_FLAGS, flags)
        }
    }

    private fun getFileForDocId(documentId: String): File {
        val colon = documentId.indexOf(':')
        if (colon <= 0) {
            throw FileNotFoundException("Invalid document ID: $documentId")
        }
        val rootId = documentId.substring(0, colon)
        val relative = documentId.substring(colon + 1)
        val rootDir = getRootDirectory(rootId)
            ?: throw FileNotFoundException("Unknown root ID: $rootId")
        val target = if (relative.isEmpty()) rootDir else File(rootDir, relative)
        val canonicalRoot = rootDir.canonicalPath
        val canonicalTarget = target.canonicalPath
        if (canonicalTarget != canonicalRoot &&
            !canonicalTarget.startsWith("$canonicalRoot${File.separator}")
        ) {
            throw SecurityException("Path escapes root: $documentId")
        }
        if (!target.exists()) {
            throw FileNotFoundException("Missing document: $documentId")
        }
        return target
    }

    private fun getRootDirectory(rootId: String): File? {
        val ctx = context ?: return null
        return getRoots(ctx).firstOrNull { it.rootId == rootId }?.directory
    }

    private fun getDocIdForFile(parentDocId: String, child: File): String {
        val colon = parentDocId.indexOf(':')
        val rootId = if (colon > 0) parentDocId.substring(0, colon) else ROOT_ID_PRIMARY
        val rootDir = getRootDirectory(rootId) ?: return "$rootId:${child.name}"
        return buildDocId(rootId, rootDir, child)
    }

    private data class StorageRoot(
        val rootId: String,
        val directory: File,
        val title: String,
        val summary: String?
    )

    companion object {
        const val ROOT_ID_PRIMARY = "primary"
        const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

        private val DEFAULT_ROOT_PROJECTION = arrayOf(
            Root.COLUMN_ROOT_ID,
            Root.COLUMN_DOCUMENT_ID,
            Root.COLUMN_TITLE,
            Root.COLUMN_SUMMARY,
            Root.COLUMN_FLAGS,
            Root.COLUMN_ICON,
            Root.COLUMN_AVAILABLE_BYTES,
            Root.COLUMN_CAPACITY_BYTES,
            Root.COLUMN_MIME_TYPES
        )

        private val DEFAULT_DOCUMENT_PROJECTION = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_SIZE,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_LAST_MODIFIED,
            Document.COLUMN_FLAGS
        )

        private fun getRoots(context: Context): List<StorageRoot> {
            val roots = mutableListOf<StorageRoot>()
            val storageManager = context.getSystemService(StorageManager::class.java)
            val volumes: List<StorageVolume> = storageManager?.storageVolumes.orEmpty()
            for (volume in volumes) {
                if (volume.state != Environment.MEDIA_MOUNTED &&
                    volume.state != Environment.MEDIA_MOUNTED_READ_ONLY
                ) {
                    continue
                }
                val dir = volume.directory ?: continue
                val rootId = if (volume.isPrimary) ROOT_ID_PRIMARY else volume.uuid ?: continue
                val title = volume.getDescription(context)?.takeIf { it.isNotBlank() }
                    ?: if (volume.isPrimary) context.getString(R.string.app_name) else rootId
                roots += StorageRoot(
                    rootId = rootId,
                    directory = dir,
                    title = title,
                    summary = null
                )
            }
            if (roots.isEmpty()) {
                val primaryDir = Environment.getExternalStorageDirectory()
                roots += StorageRoot(
                    rootId = ROOT_ID_PRIMARY,
                    directory = primaryDir,
                    title = context.getString(R.string.app_name),
                    summary = null
                )
            }
            return roots
        }

        private fun buildDocId(rootId: String, rootDir: File, file: File): String {
            val rootPath = rootDir.canonicalPath
            val filePath = file.canonicalPath
            if (filePath == rootPath) {
                return "$rootId:"
            }
            val rel = filePath.removePrefix(rootPath).trimStart(File.separatorChar)
            return "$rootId:$rel"
        }

        /**
         * Resolves a local [File] to a SAF document ID (e.g. `primary:Download/foo.ttf`) across
         * mounted storage volumes, or returns `null` if it lies outside any volume.
         */
        fun resolveDocId(context: Context, file: File): String? {
            val canonicalTarget = runCatching { file.canonicalPath }.getOrNull() ?: return null
            for (root in getRoots(context)) {
                val canonicalRoot = runCatching { root.directory.canonicalPath }.getOrNull()
                    ?: continue
                if (canonicalTarget == canonicalRoot ||
                    canonicalTarget.startsWith("$canonicalRoot${File.separator}")
                ) {
                    val rel = canonicalTarget.removePrefix(canonicalRoot).trimStart(File.separatorChar)
                    return "${root.rootId}:$rel"
                }
            }
            return null
        }

        /**
         * Resolves a SAF document ID (`primary:Download` or `<uuid>:folder`) back to a local [File].
         */
        fun resolveFile(context: Context, documentId: String): File? {
            val colon = documentId.indexOf(':')
            if (colon <= 0) return null
            val rootId = documentId.substring(0, colon)
            val relative = documentId.substring(colon + 1)
            val root = getRoots(context).firstOrNull { it.rootId == rootId } ?: return null
            val candidate = if (relative.isEmpty()) root.directory else File(root.directory, relative)
            val canonicalRoot = runCatching { root.directory.canonicalPath }.getOrNull() ?: return null
            val canonicalCandidate = runCatching { candidate.canonicalPath }.getOrNull() ?: return null
            if (canonicalCandidate != canonicalRoot &&
                !canonicalCandidate.startsWith("$canonicalRoot${File.separator}")
            ) {
                return null
            }
            return candidate
        }

        fun buildTreeUri(docId: String, useExternalStorageAuthority: Boolean): Uri {
            val authority = if (useExternalStorageAuthority) {
                EXTERNAL_STORAGE_AUTHORITY
            } else {
                BuildConfig.DOCUMENTS_PROVIDER_AUTHORITY
            }
            return DocumentsContract.buildTreeDocumentUri(authority, docId)
        }
    }
}
