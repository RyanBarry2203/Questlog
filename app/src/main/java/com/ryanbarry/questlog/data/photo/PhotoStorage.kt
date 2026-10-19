package com.ryanbarry.questlog.data.photo

import android.content.Context
import java.io.File
import java.util.UUID

/**
 * Cover photos live in app-private storage (filesDir/covers), so no storage permission is
 * needed and they are removed automatically if the app is uninstalled.
 */
class PhotoStorage(context: Context) {

    private val coversDir = File(context.filesDir, "covers").apply { mkdirs() }

    fun newPhotoFile(): File = File(coversDir, "cover_${UUID.randomUUID()}.jpg")

    /** Deletes a photo we own. Ignores null paths and paths outside the covers folder. */
    fun delete(path: String?) {
        if (path == null) return
        val file = File(path)
        if (file.parentFile == coversDir) file.delete()
    }
}
