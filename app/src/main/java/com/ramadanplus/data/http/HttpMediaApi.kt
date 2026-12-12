package com.ramadanplus.data.http

import com.ramadanplus.data.DataError
import com.ramadanplus.data.DataResult
import com.ramadanplus.data.api.MediaApi
import com.ramadanplus.data.api.MediaUpload
import com.ramadanplus.data.media.MediaTypes
import com.ramadanplus.data.net.ApiClient
import java.io.ByteArrayOutputStream
import java.util.UUID

/**
 * `POST /media` and `GET /media/{id}`.
 *
 * The upload is `multipart/form-data` because that is what the service parses; the file's bytes go
 * on the wire unchanged, and the declared content type is only a hint - the server sniffs the
 * magic bytes and answers `unsupported_type` when they disagree with the claim.
 */
class HttpMediaApi(private val client: ApiClient) : MediaApi {

    override suspend fun upload(
        kind: String,
        mimeType: String,
        fileName: String,
        bytes: ByteArray,
        purpose: String?,
    ): DataResult<MediaUpload> {
        if (kind !in MediaTypes.KINDS) {
            return DataResult.Failure(DataError.Validation("$kind is not a media kind"))
        }
        // The same rule the server applies, applied before a byte leaves the phone.
        MediaTypes.check(kind, bytes)?.let { return DataResult.Failure(DataError.Validation(it)) }
        val boundary = Multipart.newBoundary()
        val body = Multipart.body(boundary, kind, fileName, mimeType, bytes, purpose)
        return client.postBytes(
            path = "/media",
            contentType = "multipart/form-data; boundary=$boundary",
            bytes = body,
        ) { json -> MediaUpload.read(json) }
    }

    override suspend fun download(url: String): DataResult<ByteArray> = client.getBytes(url)

    override suspend fun delete(mediaId: String): DataResult<Unit> {
        if (mediaId.isBlank()) {
            return DataResult.Failure(DataError.Validation("a media id is required"))
        }
        return client.delete("/media/${mediaId.trim()}")
    }
}

/**
 * The multipart body, built by hand because the app has no HTTP library and one upload does not
 * justify adding one.
 *
 * Two details matter and are both tested: the file's bytes are written exactly (no re-encoding),
 * and the filename is stripped of anything that could end the header it sits in. A file name
 * arrives from a content provider, which is to say from outside this app.
 */
internal object Multipart {

    fun newBoundary(): String = "----ramadanplus" + UUID.randomUUID().toString().replace("-", "")

    fun body(
        boundary: String,
        kind: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray,
        purpose: String? = null,
    ): ByteArray {
        val out = ByteArrayOutputStream(bytes.size + 512)
        val head = buildString {
            append("--").append(boundary).append("\r\n")
            append("Content-Disposition: form-data; name=\"kind\"\r\n\r\n")
            append(kind).append("\r\n")
            // Only sent when there is one: an empty purpose field would read as a purpose the
            // server does not know.
            if (!purpose.isNullOrBlank()) {
                append("--").append(boundary).append("\r\n")
                append("Content-Disposition: form-data; name=\"purpose\"\r\n\r\n")
                append(purpose.trim()).append("\r\n")
            }
            append("--").append(boundary).append("\r\n")
            append("Content-Disposition: form-data; name=\"file\"; filename=\"")
            append(safeFileName(fileName)).append("\"\r\n")
            append("Content-Type: ").append(mimeType).append("\r\n\r\n")
        }
        out.write(head.toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
        return out.toByteArray()
    }

    /** A file name that cannot end the `Content-Disposition` header or the quoted string. */
    fun safeFileName(fileName: String): String {
        val cleaned = fileName
            .replace("\r", "")
            .replace("\n", "")
            .replace("\"", "")
            .replace("\\", "")
            .trim()
        return cleaned.ifEmpty { "file" }
    }
}
