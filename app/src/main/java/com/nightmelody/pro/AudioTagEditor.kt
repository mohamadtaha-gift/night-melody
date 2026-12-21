package com.nightmelody.pro

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.shabinder.jaudiotagger.audio.AudioFileIO
import com.shabinder.jaudiotagger.tag.FieldKey
import com.shabinder.jaudiotagger.tag.Tag
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale

/**
 * Writes audio tags through a private temporary copy, then copies the verified result
 * back to the original content URI. Call from an IO dispatcher and only after Android
 * has granted write access to the selected URI.
 */
internal object AudioTagEditor {
    data class Edit(
        val title: String,
        val artist: String,
        val album: String,
        val albumArtist: String = "",
        val genre: String = "",
        val year: String = "",
        val track: String = "",
        val disc: String = "",
        val composer: String = "",
        val comment: String = ""
    )

    private val supportedExtensions = setOf(
        "mp3", "flac", "ogg", "oga", "m4a", "mp4", "wma", "wav", "aif", "aiff", "dsf"
    )

    fun isSupportedName(name: String): Boolean =
        name.substringAfterLast('.', "").lowercase(Locale.ROOT) in supportedExtensions

    fun updateContentUri(context: Context, uri: Uri, edit: Edit) {
        val displayName = queryDisplayName(context, uri)
            ?: throw IOException("Unable to determine the selected audio file name")
        val extension = displayName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        require(extension in supportedExtensions) { "This audio format is not supported for tag editing" }

        val working = File.createTempFile("nightmelody-tag-", ".$extension", context.cacheDir)
        val original = File.createTempFile("nightmelody-original-", ".$extension", context.cacheDir)
        val verification = File.createTempFile("nightmelody-verify-", ".$extension", context.cacheDir)
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(original).use { output -> input.copyTo(output) }
            } ?: throw IOException("Unable to read the selected audio file")
            original.copyTo(working, overwrite = true)

            updateFile(working, edit)

            try {
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    working.inputStream().use { input -> input.copyTo(output) }
                    output.flush()
                } ?: throw IOException("The selected provider does not support writing this file")

                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(verification).use { output -> input.copyTo(output) }
                } ?: throw IOException("Unable to verify the updated audio file")
                verifyFile(verification, edit)
            } catch (failure: Exception) {
                // Best-effort rollback: preserve the original bytes if writing or verification fails.
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        original.inputStream().use { input -> input.copyTo(output) }
                        output.flush()
                    }
                }
                throw failure
            }
        } finally {
            working.delete()
            original.delete()
            verification.delete()
        }
    }

    fun readContentUri(context: Context, uri: Uri): Edit {
        val displayName = queryDisplayName(context, uri)
            ?: throw IOException("Unable to determine the selected audio file name")
        val extension = displayName.substringAfterLast('.', "").lowercase()
        require(extension in supportedExtensions) { "This audio format is not supported for tag editing" }
        val temporary = File.createTempFile("nightmelody-read-", ".$extension", context.cacheDir)
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(temporary).use { output -> input.copyTo(output) }
            } ?: throw IOException("Unable to read the selected audio file")
            val tag = AudioFileIO.read(temporary).tag
            return Edit(
                title = tag?.getFirst(FieldKey.TITLE).orEmpty(),
                artist = tag?.getFirst(FieldKey.ARTIST).orEmpty(),
                album = tag?.getFirst(FieldKey.ALBUM).orEmpty(),
                albumArtist = tag?.getFirst(FieldKey.ALBUM_ARTIST).orEmpty(),
                genre = tag?.getFirst(FieldKey.GENRE).orEmpty(),
                year = tag?.getFirst(FieldKey.YEAR).orEmpty(),
                track = tag?.getFirst(FieldKey.TRACK).orEmpty(),
                disc = tag?.getFirst(FieldKey.DISC_NO).orEmpty(),
                composer = tag?.getFirst(FieldKey.COMPOSER).orEmpty(),
                comment = tag?.getFirst(FieldKey.COMMENT).orEmpty()
            )
        } finally {
            temporary.delete()
        }
    }

    internal fun updateFile(file: File, edit: Edit) {
        require(file.isFile && file.length() > 0L) { "Audio file is empty or unavailable" }
        require(isSupportedName(file.name)) { "This audio format is not supported for tag editing" }

        val audio = AudioFileIO.read(file)
        val tag = audio.tag ?: audio.createDefaultTag().also(audio::setTag)
        fields(edit).forEach { (key, value) ->
            if (value.isBlank()) tag.deleteField(key) else tag.setField(key, value.trim())
        }
        audio.commit()
        verifyTag(tagReader = { AudioFileIO.read(file).tag }, edit = edit)
    }

    private fun verifyFile(file: File, edit: Edit) {
        val tag = AudioFileIO.read(file).tag
            ?: throw IOException("The updated audio file contains no readable tags")
        verifyTag({ tag }, edit)
    }

    private fun verifyTag(tagReader: () -> Tag?, edit: Edit) {
        val tag = tagReader() ?: throw IOException("Unable to read back the updated audio tags")
        fields(edit).forEach { (key, expected) ->
            val actual = runCatching { tag.getFirst(key) }.getOrDefault("")
            if (expected.isNotBlank() && !actual.equals(expected.trim(), ignoreCase = false)) {
                throw IOException("Audio tag verification failed for $key")
            }
            if (expected.isBlank() && actual.isNotBlank()) {
                throw IOException("Audio tag clearing could not be verified for $key")
            }
        }
    }

    private fun fields(edit: Edit): List<Pair<FieldKey, String>> = listOf(
        FieldKey.TITLE to edit.title,
        FieldKey.ARTIST to edit.artist,
        FieldKey.ALBUM to edit.album,
        FieldKey.ALBUM_ARTIST to edit.albumArtist,
        FieldKey.GENRE to edit.genre,
        FieldKey.YEAR to edit.year,
        FieldKey.TRACK to edit.track,
        FieldKey.DISC_NO to edit.disc,
        FieldKey.COMPOSER to edit.composer,
        FieldKey.COMMENT to edit.comment
    )

    private fun queryDisplayName(context: Context, uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) cursor.getString(index) else null
                } else null
            }
}
