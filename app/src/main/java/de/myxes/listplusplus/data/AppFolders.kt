package de.myxes.listplusplus.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/** Where the app keeps its files. Other apps cannot read them and no storage permission is needed. */
object AppFolders {
    /** The folder keeps its earlier name, so that the app finds the data that is already there. */
    fun lists(context: Context) = File(context.filesDir, "inventory")
    fun photos(context: Context) = File(lists(context), "photos")
}

/** Lets another app read [file], which has to be in one of the folders of `backup_paths.xml`. */
fun Context.shareableUri(file: File): Uri = FileProvider.getUriForFile(this, "$packageName.backups", file)
