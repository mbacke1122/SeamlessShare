package com.aistudio.seamlessshare.data

import android.content.Context
import com.aistudio.seamlessshare.network.PortalStorage
import java.io.File

/** Sur Android, le portail propose le dossier de réception public et y range les envois. */
class AndroidPortalStorage(private val context: Context) : PortalStorage {
    override fun listFiles(): List<File> = StorageUtils.getAllPublicFiles()
    override fun findFile(name: String): File? = StorageUtils.findPublicFile(name)
    override fun outputDirFor(fileName: String): File = StorageUtils.getPublicOutputDir(fileName)
    override fun onFileReceived(file: File) = StorageUtils.scanSavedFile(context, file)
}
