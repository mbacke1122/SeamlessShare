package com.aistudio.seamlessshare.data

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import android.util.Log
import java.io.File

object StorageUtils {
    private const val TAG = "StorageUtils"

    fun getPublicOutputDir(fileName: String): File {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val isImage = ext in listOf("jpg", "jpeg", "png", "gif", "webp", "bmp")
        val isVideo = ext in listOf("mp4", "mkv", "avi", "mov", "3gp", "webm")
        
        val publicDir = if (isImage) {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        } else if (isVideo) {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        } else {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        }
        
        val targetDir = File(publicDir, "SeamlessShare")
        if (!targetDir.exists()) {
            val created = targetDir.mkdirs()
            Log.d(TAG, "Creating storage directory $targetDir, success: $created")
        }
        return targetDir
    }

    fun getAllPublicFiles(): List<File> {
        val dirs = listOf(
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "SeamlessShare"),
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "SeamlessShare"),
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "SeamlessShare")
        )
        val fileList = mutableListOf<File>()
        for (dir in dirs) {
            if (dir.exists()) {
                dir.listFiles()?.filter { it.isFile }?.let {
                    fileList.addAll(it)
                }
            }
        }
        return fileList.sortedByDescending { it.lastModified() }
    }

    fun findPublicFile(fileName: String): File? {
        // Le nom vient d'une requête réseau : on n'accepte qu'un nom simple, jamais un chemin
        // (« ../../autre/fichier » permettrait sinon de lire hors des dossiers partagés).
        if (fileName.isBlank() || fileName == "." || fileName == ".." ||
            fileName.contains('/') || fileName.contains('\\') || fileName.contains('\u0000')
        ) {
            return null
        }
        val dirs = listOf(
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), "SeamlessShare"),
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES), "SeamlessShare"),
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "SeamlessShare")
        )
        for (dir in dirs) {
            val file = File(dir, fileName)
            // Seconde barrière : le fichier résolu doit se trouver directement dans le dossier.
            if (file.isFile && file.canonicalFile.parentFile == dir.canonicalFile) {
                return file
            }
        }
        return null
    }

    fun scanSavedFile(context: Context, file: File) {
        try {
            MediaScannerConnection.scanFile(
                context.applicationContext,
                arrayOf(file.absolutePath),
                null
            ) { path, uri ->
                Log.d(TAG, "Scanned file: $path -> Uri: $uri")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error scanning file: ${e.message}")
        }
    }
}
