package com.ryanbarry.questlog.data.photo

import java.io.File
import java.util.UUID

/**
 * Cover photos live in app-private storage (filesDir/covers), so no storage permission is
 * needed and they are removed automatically if the app is uninstalled.
 * It takes a folder rather than a Context so unit tests can point it at a temporary folder.
 */
class PhotoStorage(private val coversDir: File) {

    fun newPhotoFile(): File {
        coversDir.mkdirs()
        return File(coversDir, "cover_${UUID.randomUUID()}.jpg")
    }

    /** Deletes a photo we own. Ignores null paths and paths outside the covers folder. */
    fun delete(path: String?) {
        if (path == null) return
        val file = File(path)
        if (file.parentFile == coversDir) file.delete()
    }
}
