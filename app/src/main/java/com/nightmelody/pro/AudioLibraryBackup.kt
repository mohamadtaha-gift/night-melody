package com.nightmelody.pro

import android.content.Context
import android.net.Uri

/**
 * SAF-friendly import/export helpers. Call with a user-selected document Uri;
 * no broad file-system permission is needed.
 */
object AudioLibraryBackup {
    fun export(context: Context, uri: Uri, collections: LibraryCollections): Boolean =
        runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use {
                it.write(collections.exportJson())
            } ?: return false
            true
        }.getOrDefault(false)

    fun import(context: Context, uri: Uri, collections: LibraryCollections): Boolean =
        runCatching {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                val content = StringBuilder()
                val buffer = CharArray(8192)
                var total = 0
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > 2 * 1024 * 1024) return false
                    content.append(buffer, 0, count)
                }
                content.toString()
            } ?: return false
            collections.importJson(text)
        }.getOrDefault(false)
}
