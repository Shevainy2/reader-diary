package ru.chitatelsky.dnevnik.data.remote

import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import java.util.concurrent.CopyOnWriteArrayList
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Small in-memory cookie jar for public catalogs whose search works through a
 * session cookie and redirect (RoyalLib). Cookies are never persisted to disk.
 */
@Singleton
class MemoryCookieJar @Inject constructor() : CookieJar {
    private val cookies = CopyOnWriteArrayList<Cookie>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        val now = System.currentTimeMillis()
        this.cookies.removeAll { existing -> existing.expiresAt <= now }
        for (cookie in cookies) {
            this.cookies.removeAll { existing ->
                existing.name == cookie.name && existing.domain == cookie.domain && existing.path == cookie.path
            }
            if (cookie.expiresAt > now) this.cookies += cookie
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> =
        cookies.filter { it.matches(url) && it.expiresAt > System.currentTimeMillis() }
}
