package com.samplemanager.saf

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Storage Access Framework helpers: pick a folder, persist read access,
 * recursively enumerate audio files inside it, and read their raw bytes / descriptors.
 */
object SafHelper {

    const val MIME_AUDIO = "audio/*"

    private val AUDIO_EXTENSIONS = setOf(
        "wav", "mp3", "flac", "ogg", "aif", "aiff", "m4a", "aac", "opus", "wma"
    )

    data class WavEntry(
        val uri: Uri,
        val name: String,
        val parentDirUri: String,
        val parentName: String,
        val size: Long,
        val lastModified: Long
    )

    fun takePersistableReadPermission(context: Context, uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun openStream(context: Context, path: String): java.io.InputStream? {
        return runCatching { context.contentResolver.openInputStream(Uri.parse(path)) }.getOrNull()
    }

    fun openFileDescriptor(context: Context, uri: Uri): ParcelFileDescriptor? {
        return runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
    }

    /**
     * Recursively lists audio files (.wav, .mp3, .flac, .ogg, etc.).
     * `onProgress:(scannedDirs,estimatedTotal,wavsFound,currentName)->Unit` is called periodically.
     */
    suspend fun enumerateWavs(
        context: Context,
        rootUri: Uri,
        onProgress: ((scanned: Int, total: Int, found: Int, current: String) -> Unit)? = null
    ): List<WavEntry> = withContext(Dispatchers.IO) {
        val result = ArrayList<WavEntry>()
        val stack = ArrayDeque<Uri>()
        stack.add(rootUri)
        var scanned = 0

        while (stack.isNotEmpty()) {
            val dir = stack.removeLast()
            scanned++
            val children = runCatching { queryChildren(context, rootUri, dir) }.getOrElse { emptyList() }
            for (child in children) {
                if (child.isDir) {
                    stack.add(child.uri)
                } else {
                    val ext = child.name.substringAfterLast('.', "").lowercase()
                    if (AUDIO_EXTENSIONS.contains(ext)) {
                        result.add(
                            WavEntry(
                                uri = child.uri,
                                name = child.name,
                                parentDirUri = dir.toString(),
                                parentName = readableName(dir),
                                size = child.size,
                                lastModified = child.lastModified
                            )
                        )
                    }
                }
            }
            if (scanned % 25 == 0) {
                onProgress?.invoke(scanned, scanned + stack.size, result.size, readableName(dir))
            }
            if (result.size > 250_000) break // safety cap
        }
        onProgress?.invoke(scanned, scanned, result.size, "")
        result
    }

    private data class Child(val uri: Uri, val name: String, val isDir: Boolean, val size: Long, val lastModified: Long)

    private fun queryChildren(context: Context, rootUri: Uri, dirUri: Uri): List<Child> {
        val out = ArrayList<Child>()
        val resolver = context.contentResolver
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )

        val docId = if (dirUri == rootUri) {
            runCatching { DocumentsContract.getTreeDocumentId(rootUri) }.getOrNull()
                ?: runCatching { DocumentsContract.getDocumentId(rootUri) }.getOrNull()
                ?: return emptyList()
        } else {
            runCatching { DocumentsContract.getDocumentId(dirUri) }.getOrNull()
                ?: return emptyList()
        }

        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(rootUri, docId)
        runCatching {
            resolver.query(childrenUri, cols, null, null, null)?.use { c ->
                val idIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = c.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
                val sizeIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                val modIdx = c.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                while (c.moveToNext()) {
                    val childDocId = c.getString(idIdx) ?: continue
                    val name = c.getString(nameIdx) ?: continue
                    val mime = c.getString(mimeIdx) ?: ""
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val uri = DocumentsContract.buildDocumentUriUsingTree(rootUri, childDocId)
                    val size = if (sizeIdx >= 0) c.getLong(sizeIdx) else 0L
                    val mod = if (modIdx >= 0) c.getLong(modIdx) else 0L
                    out.add(Child(uri, name, isDir, size, mod))
                }
            }
        }
        return out
    }

    private fun readableName(uri: Uri): String =
        uri.lastPathSegment?.substringAfterLast(':') ?: uri.toString()

    /** Returns a human-readable display name for a tree uri, e.g. "MySamples". */
    suspend fun displayName(context: Context, treeUri: Uri): String = withContext(Dispatchers.IO) {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return@withContext "Folder"
        val name = runCatching {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val projection = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            context.contentResolver.query(docUri, projection, null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        name?.takeIf { it.isNotBlank() } ?: readableName(treeUri)
    }

    fun asPathKey(uri: Uri): String = uri.toString()
}
