package com.example.data

import android.content.Context
import android.net.Uri
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PosterStorage {
  suspend fun copyUriToInternalStorage(context: Context, sourceUri: Uri): String? =
    withContext(Dispatchers.IO) {
      runCatching {
          val postersDir = File(context.filesDir, "posters").apply { mkdirs() }
          val targetFile = File(postersDir, "poster_${UUID.randomUUID()}.jpg")
          context.contentResolver.openInputStream(sourceUri)?.use { input ->
            targetFile.outputStream().use { output -> input.copyTo(output) }
          } ?: return@withContext null
          Uri.fromFile(targetFile).toString()
        }
        .getOrNull()
    }
}
