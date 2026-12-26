package ru.chitatelsky.dnevnik.data.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import ru.chitatelsky.dnevnik.BuildConfig
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val sha256: String,
    val sizeBytes: Long?,
    val required: Boolean,
    val minSupportedVersionCode: Int?,
    val notes: Map<String, String>,
)

enum class UpdateFailure { NETWORK, DOWNLOAD, CHECKSUM, INVALID_PACKAGE, WRONG_SIGNATURE, STORAGE, INSTALL_FAILED }

class UpdateException(val failure: UpdateFailure, cause: Throwable? = null) : Exception(failure.name, cause)

private data class UpdateManifestDto(
    val versionCode: Int? = null,
    val versionName: String? = null,
    val apkUrl: String? = null,
    val sha256: String? = null,
    val sizeBytes: Long? = null,
    val required: Boolean? = null,
    val minSupportedVersionCode: Int? = null,
    val notes: Map<String, String?>? = null,
)

/** Pure parser used by the updater and covered by JVM tests. */
internal object AppUpdateManifestParser {
    private val json = Gson()
    private val sha256Pattern = Regex("[0-9a-f]{64}")
    private const val MAX_APK_BYTES = 250L * 1024 * 1024

    fun parse(raw: String, currentVersionCode: Int): AppUpdateInfo? {
        val dto = runCatching { json.fromJson(raw, UpdateManifestDto::class.java) }.getOrNull() ?: return null
        val versionCode = dto.versionCode?.takeIf { it > currentVersionCode } ?: return null
        val versionName = dto.versionName?.trim()?.takeIf { it.isNotEmpty() } ?: versionCode.toString()
        val apkUrl = dto.apkUrl?.trim().orEmpty()
        val uri = runCatching { URI(apkUrl) }.getOrNull()
        if (uri == null || uri.scheme?.lowercase() != "https" || uri.host.isNullOrBlank()) return null
        val sha256 = dto.sha256?.trim()?.lowercase().orEmpty()
        if (!sha256Pattern.matches(sha256)) return null
        val size = dto.sizeBytes
        if (size != null && (size <= 0 || size > MAX_APK_BYTES)) return null
        val minSupported = dto.minSupportedVersionCode?.takeIf { it > 0 }
        val required = dto.required == true || (minSupported != null && currentVersionCode < minSupported)
        val notes = dto.notes.orEmpty().mapNotNull { (language, text) ->
            text?.takeIf { it.isNotBlank() }?.let { language to it }
        }.toMap()
        return AppUpdateInfo(
            versionCode = versionCode,
            versionName = versionName.take(40),
            apkUrl = apkUrl,
            sha256 = sha256,
            sizeBytes = size,
            required = required,
            minSupportedVersionCode = minSupported,
            notes = notes,
        )
    }
}

@Singleton
class AppUpdater @Inject constructor(
    @ApplicationContext private val context: Context,
    private val client: OkHttpClient,
) {
    suspend fun checkForUpdate(): AppUpdateInfo? = withContext(Dispatchers.IO) {
        val separator = if ('?' in BuildConfig.UPDATE_MANIFEST_URL) '&' else '?'
        val request = Request.Builder()
            .url("${BuildConfig.UPDATE_MANIFEST_URL}${separator}t=${System.currentTimeMillis()}")
            .header("Accept", "application/json")
            .header("Cache-Control", "no-cache")
            .build()
        client.newCall(request).execute().use { response ->
            if (response.code == 404) return@withContext null
            if (!response.isSuccessful) throw UpdateException(UpdateFailure.NETWORK)
            val body = response.body?.string().orEmpty()
            if (body.length > MAX_MANIFEST_CHARS) return@withContext null
            AppUpdateManifestParser.parse(body, BuildConfig.VERSION_CODE)
        }
    }

    suspend fun download(info: AppUpdateInfo, onProgress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        val directory = File(context.cacheDir, UPDATE_DIR).apply { mkdirs() }
        val target = File(directory, "reader-diary-${info.versionCode}.apk")
        // PackageManager needs an .apk suffix to inspect a downloaded archive.
        val temporary = File(directory, "reader-diary-${info.versionCode}-download.apk")
        temporary.delete()
        try {
            val request = Request.Builder()
                .url(info.apkUrl)
                .header("Accept", "application/vnd.android.package-archive, application/octet-stream")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw UpdateException(UpdateFailure.DOWNLOAD)
                val body = response.body ?: throw UpdateException(UpdateFailure.DOWNLOAD)
                val expected = info.sizeBytes ?: body.contentLength().takeIf { it > 0 }
                if (expected != null && expected > MAX_APK_BYTES) throw UpdateException(UpdateFailure.DOWNLOAD)
                val digest = MessageDigest.getInstance("SHA-256")
                var downloaded = 0L
                var lastProgress = -1
                FileOutputStream(temporary).use { output ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            downloaded += read
                            if (downloaded > MAX_APK_BYTES) throw UpdateException(UpdateFailure.DOWNLOAD)
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            val progress = expected?.let { ((downloaded * 100) / it).toInt().coerceIn(0, 100) } ?: -1
                            if (progress >= 0 && progress != lastProgress) {
                                lastProgress = progress
                                onProgress(progress)
                            }
                        }
                    }
                }
                if (expected != null && downloaded != expected) throw UpdateException(UpdateFailure.DOWNLOAD)
                val actual = digest.digest().joinToString("") { "%02x".format(it) }
                if (!actual.equals(info.sha256, ignoreCase = true)) throw UpdateException(UpdateFailure.CHECKSUM)
            }
            verifyDownloadedPackage(temporary, info)
            if (target.exists()) target.delete()
            if (!temporary.renameTo(target)) {
                temporary.copyTo(target, overwrite = true)
                temporary.delete()
            }
            directory.listFiles()?.filter { it.name != target.name }?.forEach { it.delete() }
            onProgress(100)
            target
        } catch (e: UpdateException) {
            temporary.delete()
            throw e
        } catch (e: IOException) {
            temporary.delete()
            throw UpdateException(UpdateFailure.DOWNLOAD, e)
        } catch (e: SecurityException) {
            temporary.delete()
            throw UpdateException(UpdateFailure.STORAGE)
        }
    }

    fun downloadedFile(info: AppUpdateInfo): File =
        File(File(context.cacheDir, UPDATE_DIR), "reader-diary-${info.versionCode}.apk")

    suspend fun cachedUpdateFile(info: AppUpdateInfo): File? = withContext(Dispatchers.IO) {
        val file = downloadedFile(info)
        if (!file.isFile) return@withContext null
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        val actual = digest.digest().joinToString("") { "%02x".format(it) }
        if (actual.equals(info.sha256, ignoreCase = true)) file else {
            file.delete()
            null
        }
    }

    fun canRequestPackageInstalls(): Boolean = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    /** Opens the system package installer. The user still has to confirm installing the update. */
    fun startInstaller(file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun verifyDownloadedPackage(file: File, info: AppUpdateInfo) {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES
        else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES
        val archive = pm.getPackageArchiveInfo(file.absolutePath, flags)
            ?: throw UpdateException(UpdateFailure.INVALID_PACKAGE)
        val archiveCode = if (Build.VERSION.SDK_INT >= 28) archive.longVersionCode else @Suppress("DEPRECATION") archive.versionCode.toLong()
        if (archive.applicationInfo?.packageName != context.packageName || archiveCode != info.versionCode.toLong()) {
            throw UpdateException(UpdateFailure.INVALID_PACKAGE)
        }
        val current = pm.getPackageInfo(context.packageName, flags)
        if (signerDigests(archive).isEmpty() || signerDigests(archive) != signerDigests(current)) {
            throw UpdateException(UpdateFailure.WRONG_SIGNATURE)
        }
    }

    private fun signerDigests(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        }
        return signatures.orEmpty().map { signature ->
            MessageDigest.getInstance("SHA-256")
                .digest(signature.toByteArray())
                .joinToString("") { "%02x".format(it) }
        }.toSet()
    }

    companion object {
        private const val UPDATE_DIR = "updates"
        private const val MAX_MANIFEST_CHARS = 256 * 1024
        private const val MAX_APK_BYTES = 250L * 1024 * 1024
    }
}
