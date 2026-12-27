package com.bd2germany.app.update

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** The server answered, but with an error status such as 403 (GitHub's rate limit) or 404. */
internal class HttpStatusException(val code: Int, url: String) : IOException("HTTP $code for $url")

/** Small helpers around HttpURLConnection, so updates need no extra library. */
internal object Http {
    var userAgent: String = "BD2Germany-Android"

    private fun connect(url: String, accept: String?, noCache: Boolean, method: String, followRedirects: Boolean): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        c.requestMethod = method
        c.instanceFollowRedirects = followRedirects
        c.setRequestProperty("User-Agent", userAgent)
        if (accept != null) c.setRequestProperty("Accept", accept)
        if (noCache) {
            c.useCaches = false
            c.setRequestProperty("Cache-Control", "no-cache")
        }
        return c
    }

    fun open(url: String, accept: String? = null, noCache: Boolean = false): HttpURLConnection {
        val c = connect(url, accept, noCache, "GET", followRedirects = true)
        val code = c.responseCode
        if (code !in 200..299) {
            c.disconnect()
            throw HttpStatusException(code, url)
        }
        return c
    }

    /** Where [url] redirects to (its Location header), without following it; null if it doesn't redirect. */
    fun redirectTarget(url: String): String? {
        val c = connect(url, null, noCache = true, method = "HEAD", followRedirects = false)
        try {
            val code = c.responseCode
            if (code !in 300..399) {
                if (code !in 200..299) throw HttpStatusException(code, url)
                return null
            }
            val location = c.getHeaderField("Location") ?: return null
            return URL(URL(url), location).toString()
        } finally {
            c.disconnect()
        }
    }

    /** Checks that [url] exists (following redirects) and returns its size in bytes, or -1 if unknown. */
    fun contentLength(url: String): Long {
        val c = connect(url, null, noCache = true, method = "HEAD", followRedirects = true)
        try {
            val code = c.responseCode
            if (code !in 200..299) throw HttpStatusException(code, url)
            return c.contentLengthLong
        } finally {
            c.disconnect()
        }
    }

    fun getText(url: String, accept: String? = null, noCache: Boolean = false): String {
        val c = open(url, accept, noCache)
        try {
            return c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    /** Sends [json] and returns the status code with the body, also for error statuses. */
    fun postJson(url: String, json: String, origin: String, readTimeoutMs: Int): Pair<Int, String> {
        val c = connect(url, "application/json", noCache = true, method = "POST", followRedirects = false)
        try {
            c.readTimeout = readTimeoutMs
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Origin", origin)
            c.outputStream.use { it.write(json.toByteArray()) }
            val code = c.responseCode
            val body = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            return code to body
        } finally {
            c.disconnect()
        }
    }

    fun getBytes(url: String, noCache: Boolean = false): ByteArray {
        val c = open(url, noCache = noCache)
        try {
            return c.inputStream.use { it.readBytes() }
        } finally {
            c.disconnect()
        }
    }
}

internal fun ByteArray.sha256(): String =
    MessageDigest.getInstance("SHA-256").digest(this).joinToString("") { "%02x".format(it) }
