package com.quietbit.purescan.data.local

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@Singleton
class UriFileImporter @Inject constructor(
    @ApplicationContext private val context: Context,
    @Named("pagesDir") private val pagesDir: File
) {
    suspend fun importImagesToPagesDir(uris: List<Uri>): List<File> = withContext(Dispatchers.IO) {
        pagesDir.mkdirs()
        uris.mapNotNull { uri ->
            runCatching {
                val outFile = File(pagesDir, "scan_${UUID.randomUUID()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(outFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: return@runCatching null
                outFile.takeIf { it.exists() && it.length() > 0L }
            }.getOrNull()
        }
    }

    suspend fun importPdfToTempCache(uri: Uri): Pair<File, String>? = withContext(Dispatchers.IO) {
        runCatching {
            val cacheDir = File(context.cacheDir, "imported_pdfs").apply { mkdirs() }
            val displayName = resolveDisplayName(uri)?.removeSuffix(".pdf")?.removeSuffix(".PDF")
                ?: "Document_${System.currentTimeMillis()}"
            val outFile = File(cacheDir, "imp_${UUID.randomUUID()}.pdf")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@runCatching null
            if (outFile.exists() && outFile.length() > 0L) {
                outFile to displayName
            } else {
                null
            }
        }.getOrNull()
    }

    suspend fun exportPdfToTargetUri(sourcePdfFile: File, targetUri: Uri): Boolean =
        withContext(Dispatchers.IO) {
            if (!sourcePdfFile.exists()) return@withContext false
            runCatching {
                context.contentResolver.openOutputStream(targetUri)?.use { output ->
                    sourcePdfFile.inputStream().use { input ->
                        input.copyTo(output)
                    }
                } != null
            }.getOrDefault(false)
        }

    private fun resolveDisplayName(uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }
}
