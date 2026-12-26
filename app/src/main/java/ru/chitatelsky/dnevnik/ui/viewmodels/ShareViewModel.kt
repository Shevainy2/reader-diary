package ru.chitatelsky.dnevnik.ui.viewmodels

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import ru.chitatelsky.dnevnik.data.importer.ImportCoordinator
import java.net.URI
import java.util.Locale
import javax.inject.Inject

sealed interface SharedTextDecision {
    data class Search(val query: String) : SharedTextDecision
    data class Unsupported(val message: String) : SharedTextDecision
}

/**
 * Turns text received from another app's Share button into either a direct public
 * book URL (opened as a full book page) or a title/author search query.
 */
object ShareTextParser {
    private val urlRegex = Regex("https?://[^\\s<>\"']+", RegexOption.IGNORE_CASE)
    private val supportedHosts = setOf(
        "author.today", "www.author.today", "searchfloor.org", "www.searchfloor.org",
        "litmir.club", "www.litmir.club", "litnet.com", "www.litnet.com",
        "royallib.com", "www.royallib.com", "flibusta.site", "www.flibusta.site",
        "fantasy-worlds.org", "www.fantasy-worlds.org",
    )

    fun resolve(text: String?, subject: String?): SharedTextDecision? {
        val cleanText = normalize(text)
        val cleanSubject = normalize(subject)
        if (cleanText.isBlank() && cleanSubject.isBlank()) return null

        val urls = extractUrls(cleanText)
        val supported = urls.firstOrNull(::isSupportedUrl)
        if (supported != null) return SharedTextDecision.Search(supported)

        val withoutUrls = normalize(urlRegex.replace(cleanText, " "))
        val query = when {
            withoutUrls.isNotBlank() && cleanSubject.isNotBlank() &&
                !withoutUrls.contains(cleanSubject, ignoreCase = true) -> normalize("$cleanSubject $withoutUrls")
            withoutUrls.isNotBlank() -> withoutUrls
            cleanSubject.isNotBlank() -> cleanSubject
            else -> ""
        }.take(300).trim()
        if (query.isNotBlank()) return SharedTextDecision.Search(query)

        return SharedTextDecision.Unsupported(
            if (urls.isNotEmpty()) "Эта ссылка не поддерживается. Пришлите ссылку Author.Today или Searchfloor, название книги с автором либо файл FB2."
            else "В полученном сообщении нет названия, автора или ссылки на книгу."
        )
    }

    fun extractUrls(text: String): List<String> =
        urlRegex.findAll(text).map { match ->
            match.value.trimEnd('.', ',', ';', ':', ')', ']', '}', '»', '”', '"', '\'')
        }.filter { it.length > 8 }.toList()

    fun isSupportedUrl(url: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase(Locale.ROOT) }.getOrNull() ?: return false
        return host in supportedHosts
    }

    private fun normalize(value: String?): String =
        value.orEmpty().replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim()
}

sealed interface ShareDestination {
    data class Search(val query: String) : ShareDestination
    data object ImportPreview : ShareDestination
    data object BatchImport : ShareDestination
    data class Message(val text: String) : ShareDestination
}

data class ShareEvent(val id: Long, val destination: ShareDestination)

@HiltViewModel
class ShareViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val coordinator: ImportCoordinator,
) : ViewModel() {
    private val _event = MutableStateFlow<ShareEvent?>(null)
    val event: StateFlow<ShareEvent?> = _event.asStateFlow()

    private var nextId = 1L
    private var lastSignature: String? = null
    private var job: Job? = null

    /**
     * Called from MainActivity.onCreate and onNewIntent. allowRepeat=true is used only
     * for a genuinely new intent, so an Activity recreation cannot replay an old share.
     */
    fun handleIntent(intent: Intent?, allowRepeat: Boolean = false) {
        val action = intent?.action
        if (action != Intent.ACTION_SEND && action != Intent.ACTION_SEND_MULTIPLE) return
        val uris = extractStreamUris(intent)
        val rawText = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        val subject = intent.getCharSequenceExtra(Intent.EXTRA_SUBJECT)?.toString()
        val signature = listOf(action, intent.type, uris.joinToString("|"), rawText, subject).joinToString("#")
        if (!allowRepeat && signature == lastSignature) return
        lastSignature = signature
        job?.cancel()
        job = viewModelScope.launch {
            _event.value = ShareEvent(nextId++, resolveDestination(action, intent.type, uris, rawText, subject))
        }
    }

    fun consume(id: Long) {
        if (_event.value?.id == id) _event.value = null
    }

    private suspend fun resolveDestination(
        action: String?, mime: String?, uris: List<Uri>, rawText: String?, subject: String?,
    ): ShareDestination {
        if (uris.isNotEmpty()) {
            if (uris.size > 1 || action == Intent.ACTION_SEND_MULTIPLE) {
                coordinator.startBatch(uris)
                return ShareDestination.BatchImport
            }
            val uri = uris.first()
            val type = (mime ?: runCatching { context.contentResolver.getType(uri) }.getOrNull()).orEmpty().lowercase(Locale.ROOT)
            val fileName = displayName(uri).orEmpty()
            val extension = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val looksLikeBook = extension in setOf("fb2", "zip", "epub") || type in BOOK_MIME_TYPES
            if (looksLikeBook || rawText.isNullOrBlank()) {
                coordinator.prepareFromUri(uri)
                return ShareDestination.ImportPreview
            }
        }
        return when (val decision = ShareTextParser.resolve(rawText, subject)) {
            is SharedTextDecision.Search -> ShareDestination.Search(decision.query)
            is SharedTextDecision.Unsupported -> ShareDestination.Message(decision.message)
            null -> ShareDestination.Message("В полученном сообщении нет названия, автора, ссылки или файла книги.")
        }
    }

    private fun extractStreamUris(intent: Intent): List<Uri> {
        val result = mutableListOf<Uri>()
        if (intent.action == Intent.ACTION_SEND_MULTIPLE) {
            val list: ArrayList<Uri>? = if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
            }
            if (list != null) result += list.filterNotNull()
        } else {
            val single: Uri? = if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            if (single != null) result += single
            if (result.isEmpty()) {
                // A few senders attach an ArrayList even with ACTION_SEND.
                val list: ArrayList<Uri>? = if (Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                if (list != null) result += list.filterNotNull()
            }
        }
        if (result.isEmpty()) {
            val clip = intent.clipData
            if (clip != null) {
                for (index in 0 until clip.itemCount) clip.getItemAt(index).uri?.let(result::add)
            }
        }
        if (result.isEmpty() && intent.data != null) result += intent.data!!
        return result.distinct()
    }

    private fun displayName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment?.substringAfterLast('/')?.substringAfterLast(':')

    companion object {
        private val BOOK_MIME_TYPES = setOf(
            "application/fb2", "application/fb2+xml", "application/x-fictionbook+xml",
            "application/xml", "text/xml", "application/zip", "application/x-zip-compressed",
            "application/epub+zip", "application/octet-stream",
        )
    }
}
