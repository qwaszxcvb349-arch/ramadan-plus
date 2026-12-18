package com.ramadanplus.web

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File
import java.io.FileNotFoundException

/**
 * The chosen adhan recording, for the notification service to read.
 *
 * A notification channel's sound has to be a URI the system can open, and the recording is a file
 * inside the app, so the app publishes that one directory and nothing else: a name that is not a
 * plain file name is refused, and so is any path that leaves the folder.
 */
class SoundsProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val name = uri.lastPathSegment ?: throw FileNotFoundException("no name")
        if (!name.matches(Regex("[A-Za-z0-9._-]{1,80}"))) throw FileNotFoundException("bad name")
        val context = context ?: throw FileNotFoundException("no context")
        val file = AdhanVoice.fileFor(context, name)
        if (!file.exists()) throw FileNotFoundException("no such sound: " + name)
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = "audio/mpeg"

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0
}
