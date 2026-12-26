package ru.chitatelsky.dnevnik.data.cover

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Covers are stored as ordinary files under filesDir/covers. Room only keeps the file name.
 */
@Singleton
class CoverStorage @Inject constructor(
    @ApplicationContext private val context: Context,
    private val httpClient: OkHttpClient,
) {
    val coversDir: File get() = File(context.filesDir, "covers").also { if (!it.exists()) it.mkdirs() }
    val importCacheDir: File get() = File(context.cacheDir, "imports").also { if (!it.exists()) it.mkdirs() }

    fun resolve(fileName: String?): File? {
        if (fileName.isNullOrBlank()) return null
        val safeName = File(fileName).name
        if (safeName != fileName || safeName.startsWith(".")) return null
        return File(coversDir, safeName).takeIf { it.isFile }
    }

    suspend fun saveFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        val bytes = readLimited(uri, MAX_COVER_BYTES) ?: return@withContext null
        saveFromBytes(bytes)
    }

    suspend fun saveFromUrl(url: String): String? = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://") && !url.startsWith("http://")) return@withContext null
        runCatching {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", USER_AGENT)
                .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.5")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val contentType = response.header("Content-Type").orEmpty()
                if (!contentType.startsWith("image/") && !looksLikeImage(response.peekBody(16).bytes())) {
                    return@use null
                }
                val body = response.body ?: return@use null
                if (body.contentLength() > MAX_COVER_BYTES) return@use null
                val bytes = body.byteStream().readLimited(MAX_COVER_BYTES) ?: return@use null
                saveFromBytes(bytes)
            }
        }.getOrNull()
    }

    suspend fun saveFromBytes(bytes: ByteArray): String? = withContext(Dispatchers.IO) {
        if (bytes.isEmpty() || bytes.size > MAX_COVER_BYTES) return@withContext null
        val extension = detectExtension(bytes) ?: return@withContext null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) return@withContext null
        if (options.outWidth > 8192 || options.outHeight > 8192) return@withContext null
        val hash = sha256(bytes).take(20)
        val target = File(coversDir, "cover_$hash.$extension")
        if (!target.exists()) {
            val temp = File(coversDir, ".tmp_$hash.${System.nanoTime()}")
            temp.writeBytes(bytes)
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        }
        target.name
    }

    suspend fun copySeedCovers(): List<String> = withContext(Dispatchers.IO) {
        val names = context.assets.list("covers").orEmpty().filter { it.endsWith(".png") }
        names.mapNotNull { name ->
            val target = File(coversDir, name)
            if (!target.exists()) {
                runCatching {
                    context.assets.open("covers/$name").use { input ->
                        target.outputStream().use { output -> input.copyTo(output) }
                    }
                }.getOrNull()
            }
            target.name.takeIf { target.exists() }
        }
    }

    suspend fun delete(fileName: String?) = withContext(Dispatchers.IO) {
        resolve(fileName)?.delete()
        Unit
    }

    suspend fun cleanupOrphans(used: Set<String>): Int = withContext(Dispatchers.IO) {
        var removed = 0
        coversDir.listFiles().orEmpty().forEach { file ->
            if (file.name !in used) {
                if (file.delete()) removed++
            }
        }
        removed
    }

    suspend fun clearCache(): Long = withContext(Dispatchers.IO) {
        var freed = 0L
        importCacheDir.listFiles().orEmpty().forEach { file ->
            freed += file.length()
            file.deleteRecursively()
        }
        val coilCache = File(context.cacheDir, "image_cache")
        coilCache.listFiles().orEmpty().forEach { file ->
            freed += file.length()
            file.deleteRecursively()
        }
        freed
    }

    suspend fun deleteAllCovers() = withContext(Dispatchers.IO) {
        coversDir.listFiles().orEmpty().forEach { it.delete() }
    }

    private fun readLimited(uri: Uri, maxBytes: Int): ByteArray? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { it.readLimited(maxBytes) }
        }.getOrNull()
    }

    private fun java.io.InputStream.readLimited(maxBytes: Int): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) return null
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun detectExtension(bytes: ByteArray): String? {
        fun startsWith(vararg prefix: Int): Boolean =
            bytes.size >= prefix.size && prefix.indices.all { (bytes[it].toInt() and 0xFF) == prefix[it] }

        return when {
            startsWith(0xFF, 0xD8, 0xFF) -> "jpg"
            startsWith(0x89, 0x50, 0x4E, 0x47) -> "png"
            startsWith(0x47, 0x49, 0x46, 0x38) -> "gif"
            bytes.size > 12 && startsWith(0x52, 0x49, 0x46, 0x46) &&
                bytes[8].toInt() == 0x57 && bytes[9].toInt() == 0x45 && bytes[10].toInt() == 0x42 && bytes[11].toInt() == 0x50 -> "webp"
            else -> null
        }
    }

    private fun looksLikeImage(bytes: ByteArray): Boolean = detectExtension(bytes) != null

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    companion object {
        const val MAX_COVER_BYTES = 8 * 1024 * 1024
        const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) ReaderDiary/1.0 (personal reading journal)"
    }
}
