package ru.chitatelsky.dnevnik.data.avatar

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/** Stores the profile photo separately from book covers, so cache cleanup cannot remove it. */
@Singleton
class AvatarStorage @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val dir: File get() = File(context.filesDir, DIR_NAME).also { if (!it.exists()) it.mkdirs() }

    fun resolve(fileName: String?): File? = fileFor(context, fileName)

    suspend fun saveFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        val bytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    total += read
                    if (total > MAX_AVATAR_BYTES) return@use null
                    out.write(buffer, 0, read)
                }
                out.toByteArray()
            }
        }.getOrNull() ?: return@withContext null
        saveBytes(bytes)
    }

    suspend fun saveFromBytes(bytes: ByteArray): String? = withContext(Dispatchers.IO) { saveBytes(bytes) }

    private fun saveBytes(bytes: ByteArray): String? {
        if (bytes.isEmpty() || bytes.size > MAX_AVATAR_BYTES) return null
        val extension = detectExtension(bytes) ?: return null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) return null
        if (options.outWidth > 8192 || options.outHeight > 8192) return null
        val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }.take(20)
        val target = File(dir, "avatar_$hash.$extension")
        if (!target.exists()) {
            val temp = File(dir, ".tmp_$hash.${System.nanoTime()}")
            temp.writeBytes(bytes)
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        }
        return target.name
    }

    suspend fun delete(fileName: String?) = withContext(Dispatchers.IO) {
        resolve(fileName)?.delete()
        Unit
    }

    private fun detectExtension(bytes: ByteArray): String? {
        fun startsWith(vararg prefix: Int): Boolean =
            bytes.size >= prefix.size && prefix.indices.all { (bytes[it].toInt() and 0xFF) == prefix[it] }
        return when {
            startsWith(0xFF, 0xD8, 0xFF) -> "jpg"
            startsWith(0x89, 0x50, 0x4E, 0x47) -> "png"
            startsWith(0x47, 0x49, 0x46, 0x38) -> "gif"
            bytes.size > 12 && startsWith(0x52, 0x49, 0x46, 0x46) &&
                bytes[8].toInt() == 0x57 && bytes[9].toInt() == 0x45 &&
                bytes[10].toInt() == 0x42 && bytes[11].toInt() == 0x50 -> "webp"
            else -> null
        }
    }

    companion object {
        const val DIR_NAME = "avatar"
        const val MAX_AVATAR_BYTES = 8 * 1024 * 1024

        fun fileFor(context: Context, fileName: String?): File? {
            if (fileName.isNullOrBlank()) return null
            val safeName = File(fileName).name
            if (safeName != fileName || safeName.startsWith(".")) return null
            return File(File(context.filesDir, DIR_NAME), safeName).takeIf { it.isFile }
        }
    }
}
