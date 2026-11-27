package com.shizi.cirrusmusic.data.netease.crypto

import java.io.ByteArrayInputStream
import java.util.zip.GZIPInputStream

/**
 * Decodes NetEase HTTP response bodies: handles plain JSON, gzip-compressed JSON,
 * AES-ECB EAPI encrypted binary, and gzip-wrapped EAPI responses.
 */
object ResponseDecoder {
    fun decodeToJsonString(bytes: ByteArray): String {
        if (bytes.isEmpty()) return "{}"
        val raw = gunzipIfNeeded(bytes)
        val text = String(raw, Charsets.UTF_8).trim()
        if (text.startsWith("{") || text.startsWith("[")) return text
        return runCatching {
            val decrypted = NeteaseCrypto.decryptEapi(raw)
            String(gunzipIfNeeded(decrypted), Charsets.UTF_8).trim()
        }.getOrElse { text }
    }

    private fun gunzipIfNeeded(bytes: ByteArray): ByteArray =
        if (bytes.size >= 2 && bytes[0] == 0x1f.toByte() && bytes[1] == 0x8b.toByte()) {
            GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }
        } else {
            bytes
        }
}
