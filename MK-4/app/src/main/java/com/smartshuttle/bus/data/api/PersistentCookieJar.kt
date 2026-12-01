package com.smartshuttle.bus.data.api

import android.content.Context
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl

class PersistentCookieJar(context: Context) : CookieJar {
    private val prefs = context.getSharedPreferences("smartshuttle_cookies", Context.MODE_PRIVATE)
    private val cache = mutableListOf<Cookie>()

    init {
        val stored = prefs.getStringSet("cookies", emptySet()) ?: emptySet()
        stored.forEach { raw ->
            try {
                val parts = raw.split("|")
                if (parts.size >= 8) {
                    val builder = Cookie.Builder()
                        .name(parts[0])
                        .value(parts[1])
                        .domain(parts[2])
                        .path(parts[3])
                        .expiresAt(parts[4].toLong())
                    if (parts[5] == "1") builder.secure()
                    if (parts[6] == "1") builder.httpOnly()
                    if (parts[7] == "1") builder.hostOnlyDomain(parts[2]) else builder.domain(parts[2])
                    cache.add(builder.build())
                }
            } catch (_: Exception) {
            }
        }
    }

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        cookies.forEach { cookie ->
            cache.removeAll { it.name == cookie.name && it.domain == cookie.domain && it.path == cookie.path }
            if (cookie.expiresAt > System.currentTimeMillis()) cache.add(cookie)
        }
        persist()
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val now = System.currentTimeMillis()
        val valid = cache.filter { it.expiresAt > now && it.matches(url) }
        if (valid.size != cache.size) {
            cache.removeAll { it.expiresAt <= now }
            persist()
        }
        return valid
    }

    fun clear() {
        cache.clear()
        prefs.edit().remove("cookies").apply()
    }

    private fun persist() {
        val set = cache.map {
            listOf(
                it.name, it.value, it.domain, it.path, it.expiresAt.toString(),
                if (it.secure) "1" else "0",
                if (it.httpOnly) "1" else "0",
                if (it.hostOnly) "1" else "0"
            ).joinToString("|")
        }.toSet()
        prefs.edit().putStringSet("cookies", set).apply()
    }
}