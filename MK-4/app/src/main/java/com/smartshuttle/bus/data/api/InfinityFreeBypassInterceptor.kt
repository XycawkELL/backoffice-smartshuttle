package com.smartshuttle.bus.data.api

import okhttp3.Cookie
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * InfinityFree hosting injects a JS anti-bot challenge (__test cookie via AES decrypt).
 * OkHttp cannot execute JS, so we detect the challenge page, compute the cookie,
 * store it, and retry the original request.
 */
class InfinityFreeBypassInterceptor(private val cookieJar: PersistentCookieJar) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        var request = chain.request()
        var response = chain.proceed(request)

        repeat(3) {
            val contentType = response.header("Content-Type").orEmpty()
            val body = response.peekBody(256 * 1024).string()
            if (!isChallenge(contentType, body)) return response

            val cookieValue = solveChallenge(body) ?: run {
                response.close()
                throw java.io.IOException(
                    "Server hosting mengirim challenge keamanan yang tidak bisa diproses otomatis. Coba buka https://smartshuttle.infinityfreeapp.com/ di browser lalu coba lagi."
                )
            }
            response.close()

            val url = request.url
            val cookie = Cookie.Builder()
                .name("__test")
                .value(cookieValue)
                .domain(url.host)
                .path("/")
                .expiresAt(System.currentTimeMillis() + 21600L * 1000L)
                .build()
            cookieJar.saveFromResponse(url, listOf(cookie))

            // Some hosts redirect to ?i=1 after setting __test; honor it when present.
            val redirectUrl = Regex("""location\.href\s*=\s*"([^"]+)"""").find(body)?.groupValues?.getOrNull(1)
            val target = when {
                redirectUrl.isNullOrBlank() -> request.url
                redirectUrl.startsWith("http://") || redirectUrl.startsWith("https://") -> redirectUrl.toHttpUrlOrNull() ?: request.url
                else -> request.url.resolve(redirectUrl) ?: request.url
            }

            request = request.newBuilder()
                .url(target)
                .header("Cookie", mergeCookies(request.header("Cookie"), "__test=$cookieValue"))
                .build()
            response = chain.proceed(request)
        }

        val contentType = response.header("Content-Type").orEmpty()
        val body = response.peekBody(256 * 1024).string()
        if (isChallenge(contentType, body)) {
            response.close()
            throw java.io.IOException("Koneksi API diblokir challenge hosting. Pastikan koneksi internet stabil dan coba lagi.")
        }
        return response
    }

    private fun isChallenge(contentType: String, body: String): Boolean {
        if (contentType.contains("application/json", true)) return false
        return body.contains("slowAES.decrypt") && body.contains("__test") && body.contains("toNumbers")
    }

    private fun solveChallenge(body: String): String? {
        return try {
            val a = hexArg(body, "a") ?: return null
            val b = hexArg(body, "b") ?: return null
            val c = hexArg(body, "c") ?: return null
            val key = toNumbers(a)
            val iv = toNumbers(b)
            val cipherBytes = toNumbers(c)
            val cipher = Cipher.getInstance("AES/CBC/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
            val decrypted = cipher.doFinal(cipherBytes)
            toHex(decrypted)
        } catch (_: Exception) {
            null
        }
    }

    private fun hexArg(body: String, name: String): String? {
        // InfinityFree challenge often uses: var a=toNumbers("..."),b=toNumbers("..."),c=toNumbers("...");
        val re = Regex("""(?:^|[^A-Za-z0-9_])$name\s*=\s*toNumbers\(\s*"([0-9a-fA-F]+)"\s*\)""")
        return re.find(body)?.groupValues?.getOrNull(1)
    }

    private fun toNumbers(hex: String): ByteArray {
        val clean = hex.trim()
        val out = ByteArray(clean.length / 2)
        var i = 0
        while (i < clean.length - 1) {
            out[i / 2] = ((Character.digit(clean[i], 16) shl 4) + Character.digit(clean[i + 1], 16)).toByte()
            i += 2
        }
        return out
    }

    private fun toHex(bytes: ByteArray): String {
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xff
            if (v < 16) sb.append('0')
            sb.append(v.toString(16))
        }
        return sb.toString()
    }

    private fun mergeCookies(existing: String?, extra: String): String {
        if (existing.isNullOrBlank()) return extra
        val parts = existing.split(";").map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("__test=") }
        return (parts + extra).joinToString("; ")
    }
}
