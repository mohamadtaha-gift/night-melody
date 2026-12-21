package com.nightmelody.pro

import android.content.Context
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts
import java.io.BufferedReader
import java.io.InputStreamReader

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
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: return false
            collections.importJson(text)
        }.getOrDefault(false)
}
