package com.bd2germany.app.update

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Small helpers around HttpURLConnection, so updates need no extra library. */
internal object Http {
    var userAgent: String = "BD2Germany-Android"

    fun open(url: String, accept: String? = null, noCache: Boolean = false): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 30_000
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", userAgent)
        if (accept != null) c.setRequestProperty("Accept", accept)
        if (noCache) {
            c.useCaches = false
            c.setRequestProperty("Cache-Control", "no-cache")
        }
        val code = c.responseCode
        if (code !in 200..299) {
            c.disconnect()
            throw IOException("HTTP $code for $url")
        }
        return c
    }

    fun getText(url: String, accept: String? = null, noCache: Boolean = false): String {
        val c = open(url, accept, noCache)
        try {
            return c.inputStream.bufferedReader().use { it.readText() }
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
