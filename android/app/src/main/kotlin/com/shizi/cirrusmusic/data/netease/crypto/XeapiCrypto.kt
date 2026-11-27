package com.shizi.cirrusmusic.data.netease.crypto

import org.json.JSONObject
import java.math.BigInteger
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pure-Kotlin implementation of NetEase XEAPI cryptography (RFC 7748 X25519 + HKDF-SHA256 + AES-GCM),
 * adapted from upstream CirrusMusic `xeapi_crypto.cpp` & `xeapi_request_profile.cpp` (ecafb883).
 */
object XeapiCrypto {
    internal val STATIC_KEY = NeteaseCrypto.hexToBytes(
        "ab1d5a430f6bb04a3f01e81ddd72bd916d5ce591248ac128714806d7f8fb1b84",
    )
    private const val SIGN_KEY =
        "mUHCwVNWJbunMqAHf5MImuirT6plvs6VSFW62MGHstFQxhBGdEoIhLItH3djc4+FB/OKty3+lL2rGeoFBpVe5g=="
    private const val OS = "android"
    private const val OS_VERSION = "16"
    private const val APP_VERSION = "9.1.65"
    const val USER_AGENT =
        "NeteaseMusic/9.5.61.260802021928(9005061);Dalvik/2.1.0 (Linux; U; Android 12; HBN-AL00 Build/cd737a2.0)"

    private val P = BigInteger.ONE.shiftLeft(255).subtract(BigInteger.valueOf(19))
    private val A24 = BigInteger.valueOf(121665)
    private val BASE_POINT = ByteArray(32).apply { this[0] = 9 }
    private val secureRandom = SecureRandom()

    data class PublicKey(
        val version: String,
        val publicKey: ByteArray,
        val sk: ByteArray,
    )

    data class PreparedXeapi(
        val formBody: String,
        val headers: Map<String, String>,
        val cookieHeader: String,
    )

    fun xeapiSignature(timestamp: String, nonce: String): String {
        val mac = hmacSha256(
            SIGN_KEY.toByteArray(StandardCharsets.US_ASCII),
            (timestamp + nonce).toByteArray(StandardCharsets.US_ASCII),
        )
        return Base64.getEncoder().encodeToString(mac)
    }

    fun decimalNonce16(): String {
        val sb = StringBuilder(16)
        val buf = ByteArray(32)
        while (sb.length < 16) {
            secureRandom.nextBytes(buf)
            for (b in buf) {
                val u = b.toInt() and 0xFF
                if (u < 250 && sb.length < 16) sb.append(('0'.code + (u % 10)).toChar())
            }
        }
        return sb.toString()
    }

    fun decryptPublicKey(encryptedDataB64: String): PublicKey? {
        val raw = runCatching { Base64.getDecoder().decode(encryptedDataB64) }.getOrNull() ?: return null
        val plain = runCatching { aesEcb(raw, STATIC_KEY, encrypt = false) }.getOrNull() ?: return null
        val obj = runCatching { JSONObject(String(plain, StandardCharsets.UTF_8)) }.getOrNull() ?: return null
        val version = obj.opt("version")?.toString() ?: return null
        val pubB64 = obj.optString("publicKey", "").ifEmpty { return null }
        val skStr = obj.optString("sk", "").ifEmpty { return null }
        val pubBytes = runCatching { Base64.getDecoder().decode(pubB64) }.getOrNull() ?: return null
        if (pubBytes.size != 32) return null
        return PublicKey(version, pubBytes, skStr.toByteArray(StandardCharsets.UTF_8))
    }

    fun prepareXeapiRequest(
        fields: List<Pair<String, String>>,
        key: PublicKey,
        deviceId: String,
        musicU: String,
        csrf: String,
        nmtid: String,
        timestampMs: Long = System.currentTimeMillis(),
    ): PreparedXeapi {
        val form = fields.filter { it.first != "e_r" }
            .joinToString("&") { "${URLEncoder.encode(it.first, "UTF-8")}=${URLEncoder.encode(it.second, "UTF-8")}" }
        val formB64 = Base64.getEncoder().encodeToString(form.toByteArray(StandardCharsets.UTF_8))
        val plaintext = """{"body":"$formB64","queryString":"e_r=true"}""".toByteArray(StandardCharsets.UTF_8)

        val dynamicKey = ByteArray(16).also { secureRandom.nextBytes(it) }
        val mask = ByteArray(16).also { secureRandom.nextBytes(it) }
        val ephemeralPriv = ByteArray(32).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(12).also { secureRandom.nextBytes(it) }

        val inner = aesEcb(plaintext, STATIC_KEY, encrypt = true)
        val b = aesEcb(midTransform(inner, mask), dynamicKey, encrypt = true)
        val s = encryptS(dynamicKey, key, ephemeralPriv, iv)
        val routing = "${key.version}|".toByteArray(StandardCharsets.ISO_8859_1)
        val r = aesEcb(routing, STATIC_KEY, encrypt = true)

        val formBody = listOf(
            "B" to Base64.getEncoder().encodeToString(b),
            "S" to Base64.getEncoder().encodeToString(s),
            "R" to Base64.getEncoder().encodeToString(r),
        ).joinToString("&") { "${it.first}=${URLEncoder.encode(it.second, "UTF-8")}" }

        val buildver = (timestampMs / 1000L).toString()
        val headers = linkedMapOf(
            "User-Agent" to USER_AGENT,
            "X-Client-Enc-State" to "ENCRYPTED",
            "x-aeapi" to "true",
            "x-deviceid" to deviceId,
            "x-os" to OS,
            "x-osver" to OS_VERSION,
            "x-appver" to APP_VERSION,
            "x-sdeviceid" to deviceId,
            "x-buildver" to buildver,
        )
        if (musicU.isNotEmpty()) headers["x-music-u"] = musicU

        val cookies = mutableListOf<Pair<String, String>>()
        if (musicU.isNotEmpty()) cookies.add("MUSIC_U" to musicU)
        if (csrf.isNotEmpty()) cookies.add("__csrf" to csrf)
        if (nmtid.isNotEmpty()) cookies.add("NMTID" to nmtid)
        cookies.addAll(
            listOf(
                "os" to OS,
                "osver" to OS_VERSION,
                "appver" to APP_VERSION,
                "buildver" to buildver,
                "channel" to "netease",
                "deviceId" to deviceId,
                "sDeviceId" to deviceId,
            ),
        )
        val cookieHeader = cookies.joinToString("; ") { (k, v) -> "$k=${encodeUriComponent(v)}" }
        return PreparedXeapi(formBody, headers, cookieHeader)
    }

    private fun midTransform(ciphertext: ByteArray, mask: ByteArray): ByteArray {
        val xored = ByteArray(ciphertext.size) { i ->
            (ciphertext[i].toInt() xor mask[i and 0x0f].toInt()).toByte()
        }
        val b64 = Base64.getEncoder().encode(xored)
        val rot = (mask[0].toInt() and 0x0f) % b64.size
        return mask + b64.copyOfRange(rot, b64.size) + b64.copyOfRange(0, rot)
    }

    private fun encryptS(
        dynamicKey: ByteArray,
        key: PublicKey,
        ephemeralPriv: ByteArray,
        iv: ByteArray,
    ): ByteArray {
        val ephemeralPub = x25519(ephemeralPriv, BASE_POINT)
        val shared = x25519(ephemeralPriv, key.publicKey)
        val prk = hmacSha256(ByteArray(32), shared)
        val okm = hmacSha256(prk, ephemeralPub + byteArrayOf(0x01))
        val aesKey = okm.copyOfRange(0, 16)
        val dynB64 = Base64.getEncoder().encode(dynamicKey)
        val plain = dynB64 + "|$OS|".toByteArray(StandardCharsets.US_ASCII) + key.sk
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(aesKey, "AES"), GCMParameterSpec(128, iv))
        val encryptedWithTag = cipher.doFinal(plain)
        return ephemeralPub + iv + encryptedWithTag
    }

    /** RFC 7748 X25519 scalar multiplication: scalar (32B LE), u-coord (32B LE) -> 32B LE */
    fun x25519(scalarInput: ByteArray, uInput: ByteArray): ByteArray {
        val kBytes = scalarInput.copyOf(32)
        kBytes[0] = (kBytes[0].toInt() and 248).toByte()
        kBytes[31] = (kBytes[31].toInt() and 127).toByte()
        kBytes[31] = (kBytes[31].toInt() or 64).toByte()
        val k = leBytesToBigInt(kBytes)

        val uBytes = uInput.copyOf(32)
        uBytes[31] = (uBytes[31].toInt() and 127).toByte()
        val x1 = leBytesToBigInt(uBytes).mod(P)

        var x2 = BigInteger.ONE
        var z2 = BigInteger.ZERO
        var x3 = x1
        var z3 = BigInteger.ONE
        var swap = 0

        for (t in 254 downTo 0) {
            val kt = if (k.testBit(t)) 1 else 0
            swap = swap xor kt
            if (swap != 0) {
                val tx = x2; x2 = x3; x3 = tx
                val tz = z2; z2 = z3; z3 = tz
            }
            swap = kt

            val a = x2.add(z2).mod(P)
            val aa = a.multiply(a).mod(P)
            val b = x2.subtract(z2).mod(P)
            val bb = b.multiply(b).mod(P)
            val e = aa.subtract(bb).mod(P)
            val c = x3.add(z3).mod(P)
            val d = x3.subtract(z3).mod(P)
            val da = d.multiply(a).mod(P)
            val cb = c.multiply(b).mod(P)
            val daPlusCb = da.add(cb).mod(P)
            val daMinusCb = da.subtract(cb).mod(P)
            x3 = daPlusCb.multiply(daPlusCb).mod(P)
            z3 = x1.multiply(daMinusCb.multiply(daMinusCb).mod(P)).mod(P)
            x2 = aa.multiply(bb).mod(P)
            z2 = e.multiply(aa.add(A24.multiply(e)).mod(P)).mod(P)
        }
        if (swap != 0) {
            val tx = x2; x2 = x3; x3 = tx
            val tz = z2; z2 = z3; z3 = tz
        }
        val res = x2.multiply(z2.modPow(P.subtract(BigInteger.TWO), P)).mod(P)
        return bigIntToLe32(res)
    }

    private fun leBytesToBigInt(le: ByteArray): BigInteger {
        val be = ByteArray(le.size) { i -> le[le.size - 1 - i] }
        return BigInteger(1, be)
    }

    private fun bigIntToLe32(v: BigInteger): ByteArray {
        val be = v.toByteArray()
        val out = ByteArray(32)
        for (i in 0 until 32) {
            val idx = be.size - 1 - i
            out[i] = if (idx >= 0) be[idx] else 0
        }
        return out
    }

    private fun hmacSha256(key: ByteArray, data: ByteArray): ByteArray {
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(data)
    }

    internal fun aesEcb(input: ByteArray, key: ByteArray, encrypt: Boolean): ByteArray {
        val cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")
        cipher.init(if (encrypt) Cipher.ENCRYPT_MODE else Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"))
        return cipher.doFinal(input)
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
