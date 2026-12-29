package com.quietbit.purescan.data.local

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.quietbit.purescan.domain.model.ExportedPublicPdf
import com.quietbit.purescan.domain.repository.PublicStorageExporter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaStorePublicStorageExporter @Inject constructor(
    @ApplicationContext private val context: Context
) : PublicStorageExporter {

    override suspend fun exportToPublicDocuments(
        sourcePdfFile: File,
        title: String,
        folderName: String?,
        previousPublicUri: String?
    ): ExportedPublicPdf? = withContext(Dispatchers.IO) {
        if (!sourcePdfFile.exists() || sourcePdfFile.length() <= 0L) {
            return@withContext null
        }

        // Remove superseded public file if updating/renaming/moving
        if (!previousPublicUri.isNullOrBlank()) {
            deletePublicCopy(previousPublicUri)
        }

        val cleanTitle = sanitizeSegment(title).ifBlank { "PureScan_Document" }
        val cleanSubfolder = folderName?.let(::sanitizeSegment)?.takeIf { it.isNotBlank() }
        val fileName = if (cleanTitle.endsWith(".pdf", ignoreCase = true)) {
            cleanTitle
        } else {
            "$cleanTitle.pdf"
        }

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                exportViaMediaStoreQ(sourcePdfFile, fileName, cleanSubfolder)
            } else {
                exportLegacyPreQ(sourcePdfFile, fileName, cleanSubfolder)
            }
        }.getOrNull()
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun exportViaMediaStoreQ(
        sourcePdfFile: File,
        fileName: String,
        cleanSubfolder: String?
    ): ExportedPublicPdf? {
        val resolver = context.contentResolver
        val relativeDir = if (cleanSubfolder != null) {
            "${Environment.DIRECTORY_DOCUMENTS}/$PUBLIC_FOLDER_NAME/$cleanSubfolder"
        } else {
            "${Environment.DIRECTORY_DOCUMENTS}/$PUBLIC_FOLDER_NAME"
        }

        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

        // Delete existing entry owned by PureScan at same path & name to avoid (1) duplicates on re-sync
        runCatching {
            val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
            val selectionArgs = arrayOf(fileName, "$relativeDir/")
            resolver.query(
                collection,
                arrayOf(MediaStore.MediaColumns._ID),
                selection,
                selectionArgs,
                null
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val existingId = cursor.getLong(0)
                    val existingUri = ContentUris.withAppendedId(collection, existingId)
                    runCatching { resolver.delete(existingUri, null, null) }
                }
            }
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val insertedUri = resolver.insert(collection, values) ?: return null
        try {
            resolver.openOutputStream(insertedUri)?.use { output ->
                FileInputStream(sourcePdfFile).use { input ->
                    input.copyTo(output)
                }
            } ?: run {
                resolver.delete(insertedUri, null, null)
                return null
            }

            val publishValues = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(insertedUri, publishValues, null, null)

            val actualDisplayName = resolver.query(
                insertedUri,
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            } ?: fileName

            return ExportedPublicPdf(
                uriString = insertedUri.toString(),
                displayPath = "$relativeDir/$actualDisplayName"
            )
        } catch (e: Exception) {
            runCatching { resolver.delete(insertedUri, null, null) }
            throw e
        }
    }

    @Suppress("DEPRECATION")
    private fun exportLegacyPreQ(
        sourcePdfFile: File,
        fileName: String,
        cleanSubfolder: String?
    ): ExportedPublicPdf? {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasPermission) return null

        val docsRoot = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS)
        val targetDir = if (cleanSubfolder != null) {
            File(File(docsRoot, PUBLIC_FOLDER_NAME), cleanSubfolder)
        } else {
            File(docsRoot, PUBLIC_FOLDER_NAME)
        }
        targetDir.mkdirs()

        val targetFile = File(targetDir, fileName)
        FileInputStream(sourcePdfFile).use { input ->
            FileOutputStream(targetFile).use { output ->
                input.copyTo(output)
            }
        }

        // Notify MediaScanner so Windows USB MTP displays the file immediately
        MediaScannerConnection.scanFile(
            context,
            arrayOf(targetFile.absolutePath),
            arrayOf("application/pdf"),
            null
        )

        val relPath = if (cleanSubfolder != null) {
            "Documents/$PUBLIC_FOLDER_NAME/$cleanSubfolder/${targetFile.name}"
        } else {
            "Documents/$PUBLIC_FOLDER_NAME/${targetFile.name}"
        }
        return ExportedPublicPdf(
            uriString = Uri.fromFile(targetFile).toString(),
            displayPath = relPath
        )
    }

    override suspend fun deletePublicCopy(publicUri: String?) = withContext(Dispatchers.IO) {
        if (publicUri.isNullOrBlank()) return@withContext
        runCatching {
            val uri = Uri.parse(publicUri)
            if (uri.scheme == "file") {
                uri.path?.let { File(it).delete() }
            } else {
                context.contentResolver.delete(uri, null, null)
            }
        }
        Unit
    }

    private fun sanitizeSegment(input: String): String {
        return input
            .replace(ILLEGAL_REGEX, "_")
            .trim()
            .trimEnd('.')
    }

    companion object {
        const val PUBLIC_FOLDER_NAME = "PureScan"
        private val ILLEGAL_REGEX = Regex("""[\\/:*?"<>|\r\n\t]""")
    }
}
