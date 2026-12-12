package com.ramadanplus.data.api

import com.ramadanplus.data.DataResult
import com.ramadanplus.data.json.JsonValue
import com.ramadanplus.data.json.int
import com.ramadanplus.data.json.requiredString
import com.ramadanplus.data.json.string

/** A file the service now holds, as `POST /media` answers it. */
data class MediaUpload(
    val id: String,
    val kind: String,
    val mimeType: String,
    val byteSize: Int,
    val url: String,
) {
    companion object {
        fun read(json: JsonValue): MediaUpload = MediaUpload(
            id = json.requiredString("id"),
            kind = json.string("kind") ?: "",
            mimeType = json.string("mime_type") ?: "",
            byteSize = json.int("byte_size"),
            url = json.string("url") ?: "",
        )
    }
}

/**
 * Uploading a file and reading one back.
 *
 * Two rules the contract makes and this interface keeps:
 * - an upload is the sender's own file: the service stores it under the uploader and refuses a
 *   `media_id` that belongs to someone else when the message is sent;
 * - a media URL is not public. It is read with the session's header, and the service answers only
 *   a member of a conversation the file was sent in (or the uploader). Handing the URL to an
 *   anonymous image loader would therefore get a 404, not a picture.
 */
interface MediaApi {

    /** `POST /media` as `multipart/form-data` with `kind` and `file`. */
    suspend fun upload(
        kind: String,
        mimeType: String,
        fileName: String,
        bytes: ByteArray,
    ): DataResult<MediaUpload>

    /** `GET /media/{id}` through the session, returning the bytes exactly as stored. */
    suspend fun download(url: String): DataResult<ByteArray>

    /**
     * `DELETE /media/{id}`: 204 when the file is gone, 409 while something still points at it.
     *
     * A profile or group picture is replaced by uploading the new file, patching its id in, and only
     * then deleting the old one - so a failed upload never leaves the account with no picture.
     */
    suspend fun delete(mediaId: String): DataResult<Unit>
}
