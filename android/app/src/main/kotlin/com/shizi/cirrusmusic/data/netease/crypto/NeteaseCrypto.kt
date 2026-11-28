package com.shizi.cirrusmusic.data.netease.crypto

import org.json.JSONObject
import java.math.BigInteger
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.interfaces.RSAPublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pure-Kotlin implementation of NetEase Cloud Music EAPI and WEAPI protocol cryptography,
 * adapted from upstream CirrusMusic `protocol_crypto.cpp` & `eapi_request_profile.cpp` (ecafb883).
 */
object NeteaseCrypto {
    private const val PRESET_KEY = "0CoJUm6Qyw8W8jud"
    private const val EAPI_KEY = "e82ckenh8dichen8"
    private const val IV = "0102030405060708"
    private const val ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    private const val RSA_PUBKEY_BASE64 =
        "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQDgtQn2JZ34ZC28NWYpAUd98iZ37BUrX/" +
            "aKzmFbt7clFSs6sXqHauqKWqdtLkF2KexO40H1YTX8z2lSgBBOAxLsvaklV8k4cBFK9snQXE9/" +
            "DDaFt6Rr7iVZMldczhC0JNgTz+SHXT6CBHuX3e9SdB1Ua44oncaTWz7OBGLbCiK45wIDAQAB"

    private val secureRandom = SecureRandom()
    private val eapiKeySpec = SecretKeySpec(EAPI_KEY.toByteArray(StandardCharsets.US_ASCII), "AES")
    private val presetKeySpec = SecretKeySpec(PRESET_KEY.toByteArray(StandardCharsets.US_ASCII), "AES")
    private val weapiIvSpec = IvParameterSpec(IV.toByteArray(StandardCharsets.US_ASCII))
    private val rsaPublicKey: RSAPublicKey by lazy {
        val der = Base64.getDecoder().decode(RSA_PUBKEY_BASE64)
        KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(der)) as RSAPublicKey
    }
    private val HEX_LOWER = "0123456789abcdef".toCharArray()
    private val HEX_UPPER = "0123456789ABCDEF".toCharArray()

    data class EapiMetadata(
        val deviceId: String,
        val timestampMs: Long = System.currentTimeMillis(),
        val requestSuffix: Int = (0..999).random(),
        val csrf: String = "",
        val musicU: String = "",
        val musicA: String = "",
        val nmtid: String = "",
    )

    data class PreparedRequest(
        val formBody: String,
        val cookieHeader: String,
        val userAgent: String,
    )

    fun encodeEapi(logicalPath: String, payloadJson: String): String {
        val message = "nobody${logicalPath}use${payloadJson}md5forencrypt"
        val md5Hex = md5HexLower(message.toByteArray(StandardCharsets.UTF_8))
        val plain = "${logicalPath}-36cd479b6b5-${payloadJson}-36cd479b6b5-${md5Hex}"
        val cipherBytes = aesEcb(plain.toByteArray(StandardCharsets.UTF_8), EAPI_KEY, encrypt = true)
        return bytesToHexUpper(cipherBytes)
    }

    fun decryptEapi(cipherBytes: ByteArray): ByteArray =
        aesEcb(cipherBytes, EAPI_KEY, encrypt = false)

    fun encryptEapiRaw(plainBytes: ByteArray): ByteArray =
        aesEcb(plainBytes, EAPI_KEY, encrypt = true)

    fun encodeWeapi(payloadJson: String, fixedSecret: String? = null): Pair<String, String> {
        val secret = fixedSecret ?: randomSecret16()
        val first = aesCbc(payloadJson.toByteArray(StandardCharsets.UTF_8), PRESET_KEY, IV)
        val firstB64 = Base64.getEncoder().encode(first)
        val second = aesCbc(firstB64, secret, IV)
        val params = Base64.getEncoder().encodeToString(second)
        val encSecKey = rsaEncryptNoPadding(secret.reversed().toByteArray(StandardCharsets.US_ASCII))
        return params to encSecKey
    }

    fun prepareEapiRequest(
        logicalPath: String,
        payload: JSONObject,
        meta: EapiMetadata,
    ): PreparedRequest {
        val header = JSONObject().apply {
            put("osver", "Microsoft-Windows-10-Professional-build-19045-64bit")
            put("deviceId", meta.deviceId)
            put("os", "pc")
            put("appver", "3.1.17.204416")
            put("versioncode", "140")
            put("mobilename", "")
            put("buildver", (meta.timestampMs / 1000L).toString())
            put("resolution", "1920x1080")
            put("__csrf", meta.csrf)
            put("channel", "netease")
            put("requestId", "${meta.timestampMs}_${meta.requestSuffix.toString().padStart(4, '0')}")
            if (meta.musicU.isNotEmpty()) put("MUSIC_U", meta.musicU)
            if (meta.musicA.isNotEmpty()) put("MUSIC_A", meta.musicA)
            if (meta.nmtid.isNotEmpty()) put("NMTID", meta.nmtid)
        }
        val cookiePairs = mutableListOf<String>()
        val keys = header.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = header.optString(k, "")
            cookiePairs.add("${encodeUriComponent(k)}=${encodeUriComponent(v)}")
        }
        val bodyObj = JSONObject(payload.toString()).apply {
            put("e_r", false)
            put("header", header)
        }
        val paramsHex = encodeEapi(logicalPath, bodyObj.toString())
        return PreparedRequest(
            formBody = "params=$paramsHex",
            cookieHeader = cookiePairs.joinToString("; "),
            userAgent = "NeteaseMusic 9.0.90/5038 (iPhone; iOS 16.2; zh_CN)",
        )
    }

    fun formEncodeWeapi(params: String, encSecKey: String): String =
        "params=${URLEncoder.encode(params, "UTF-8")}&encSecKey=${URLEncoder.encode(encSecKey, "UTF-8")}"

    private fun aesEcb(input: ByteArray, key: String, encrypt: Boolean): ByteArray {
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        val keySpec = if (key == EAPI_KEY) eapiKeySpec else SecretKeySpec(key.toByteArray(StandardCharsets.US_ASCII), "AES")
        cipher.init(if (encrypt) Cipher.ENCRYPT_MODE else Cipher.DECRYPT_MODE, keySpec)
        return cipher.doFinal(input)
    }

    private fun aesCbc(input: ByteArray, key: String, iv: String): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
        val keySpec = if (key == PRESET_KEY) presetKeySpec else SecretKeySpec(key.toByteArray(StandardCharsets.US_ASCII), "AES")
        val ivSpec = if (iv == IV) weapiIvSpec else IvParameterSpec(iv.toByteArray(StandardCharsets.US_ASCII))
        cipher.init(Cipher.ENCRYPT_MODE, keySpec, ivSpec)
        return cipher.doFinal(input)
    }

    private fun rsaEncryptNoPadding(reversedSecret: ByteArray): String {
        val pubKey = rsaPublicKey
        val m = BigInteger(1, reversedSecret)
        val c = m.modPow(pubKey.publicExponent, pubKey.modulus)
        val width = (pubKey.modulus.bitLength() + 7) / 8
        val raw = c.toByteArray()
        val padded = ByteArray(width)
        if (raw.size >= width) {
            System.arraycopy(raw, raw.size - width, padded, 0, width)
        } else {
            System.arraycopy(raw, 0, padded, width - raw.size, raw.size)
        }
        return bytesToHexLower(padded)
    }

    private fun randomSecret16(): String {
        val sb = StringBuilder(16)
        val buf = ByteArray(32)
        while (sb.length < 16) {
            secureRandom.nextBytes(buf)
            for (b in buf) {
                val u = b.toInt() and 0xFF
                if (u < 248) {
                    sb.append(ALPHABET[u % 62])
                    if (sb.length == 16) break
                }
            }
        }
        return sb.toString()
    }

    internal fun md5HexLower(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("MD5").digest(bytes)
        return bytesToHexLower(digest)
    }

    private fun bytesToHexLower(bytes: ByteArray): String {
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = HEX_LOWER[v ushr 4]
            out[i * 2 + 1] = HEX_LOWER[v and 0x0F]
        }
        return String(out)
    }

    private fun bytesToHexUpper(bytes: ByteArray): String {
        val out = CharArray(bytes.size * 2)
        for (i in bytes.indices) {
            val v = bytes[i].toInt() and 0xFF
            out[i * 2] = HEX_UPPER[v ushr 4]
            out[i * 2 + 1] = HEX_UPPER[v and 0x0F]
        }
        return String(out)
    }

    fun hexToBytes(hex: String): ByteArray {
        val len = hex.length
        val out = ByteArray(len / 2)
        var i = 0
        while (i < len) {
            out[i / 2] = ((Character.digit(hex[i], 16) shl 4) + Character.digit(hex[i + 1], 16)).toByte()
            i += 2
        }
        return out
    }

    private fun encodeUriComponent(s: String): String =
        URLEncoder.encode(s, "UTF-8")
            .replace("+", "%20")
            .replace("%21", "!")
            .replace("%27", "'")
            .replace("%28", "(")
            .replace("%29", ")")
            .replace("%7E", "~")
}
