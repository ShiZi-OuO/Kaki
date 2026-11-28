package com.shizi.cirrusmusic.data.netease.crypto

import com.shizi.cirrusmusic.data.netease.LyricParser
import com.shizi.cirrusmusic.data.netease.findActiveLyricIndex
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.zip.GZIPOutputStream

class NeteaseProtocolTest {

    @Test
    fun eapiRoundTripAndDigestFormat() {
        val path = "/api/song/enhance/player/url/v1"
        val payload = JSONObject().put("id", "186016").put("level", "hires").toString()
        val hex = NeteaseCrypto.encodeEapi(path, payload)
        assertTrue(hex.isNotEmpty() && hex.length % 32 == 0)
        assertTrue(hex.all { it in '0'..'9' || it in 'A'..'F' })

        val decrypted = String(NeteaseCrypto.decryptEapi(NeteaseCrypto.hexToBytes(hex)), StandardCharsets.UTF_8)
        val parts = decrypted.split("-36cd479b6b5-")
        assertEquals(3, parts.size)
        assertEquals(path, parts[0])
        assertEquals(payload, parts[1])
        val expectedMd5 = NeteaseCrypto.md5HexLower("nobody${path}use${payload}md5forencrypt".toByteArray(StandardCharsets.UTF_8))
        assertEquals(expectedMd5, parts[2])
    }

    @Test
    fun weapiProducesDeterministicParamsAnd256HexEncSecKey() {
        val (p1, k1) = NeteaseCrypto.encodeWeapi("""{"csrf_token":"abc"}""", fixedSecret = "0123456789abcdef")
        val (p2, k2) = NeteaseCrypto.encodeWeapi("""{"csrf_token":"abc"}""", fixedSecret = "0123456789abcdef")
        assertEquals(p1, p2)
        assertEquals(k1, k2)
        assertEquals(256, k1.length)
        assertTrue(k1.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun prepareEapiRequestEncodesHeadersAndCookies() {
        val req = NeteaseCrypto.prepareEapiRequest(
            logicalPath = "/api/login/qrcode/unikey",
            payload = JSONObject().put("type", 3),
            meta = NeteaseCrypto.EapiMetadata(
                deviceId = "DEV-01",
                timestampMs = 1700000000000L,
                requestSuffix = 42,
                csrf = "csrf123",
                musicU = "u_token",
            ),
        )
        assertTrue(req.formBody.startsWith("params="))
        assertTrue(req.cookieHeader.contains("deviceId=DEV-01"))
        assertTrue(req.cookieHeader.contains("requestId=1700000000000_0042"))
        assertTrue(req.cookieHeader.contains("MUSIC_U=u_token"))
        assertTrue(req.cookieHeader.contains("__csrf=csrf123"))
    }

    @Test
    fun x25519MatchesRfc7748Vectors() {
        val alicePriv = NeteaseCrypto.hexToBytes("77076d0a7318a57d3c16c17251b26645df4c2f87ebc0992ab177fba51db92c2a")
        val bobPub = NeteaseCrypto.hexToBytes("de9edb7d7b7dc1b4d35b61c2ece435373f8343c85b78674dadfc7e146f882b4f")
        val shared = XeapiCrypto.x25519(alicePriv, bobPub)
        assertEquals(
            "4a5d9d5ba4ce2de1728e3bf480350f25e07e21c947d19e3376f09b3c1e161742",
            shared.joinToString("") { "%02x".format(it) },
        )

        val bobPriv = NeteaseCrypto.hexToBytes("5dab087e624a8a4b79e17f8b83800ee66f3bb1292618b6fd1c2f8b27ff88e0eb")
        val alicePub = NeteaseCrypto.hexToBytes("8520f0098930a754748b7ddcb43ef75a0dbf3a0d26381af4eba4a98eaa9b4e6a")
        val sharedReverse = XeapiCrypto.x25519(bobPriv, alicePub)
        assertEquals(
            "4a5d9d5ba4ce2de1728e3bf480350f25e07e21c947d19e3376f09b3c1e161742",
            sharedReverse.joinToString("") { "%02x".format(it) },
        )
    }

    @Test
    fun xeapiNonceSignatureAndKeyDecryption() {
        val nonce = XeapiCrypto.decimalNonce16()
        assertEquals(16, nonce.length)
        assertTrue(nonce.all { it in '0'..'9' })

        val sig = XeapiCrypto.xeapiSignature("1700000000000", nonce)
        assertEquals(32, Base64.getDecoder().decode(sig).size)

        val fakePub = ByteArray(32) { (it + 1).toByte() }
        val keyJson = JSONObject()
            .put("version", "7")
            .put("publicKey", Base64.getEncoder().encodeToString(fakePub))
            .put("sk", "session_salt_xyz")
            .toString()
        val encryptedKeyB64 = Base64.getEncoder().encodeToString(
            XeapiCrypto.aesEcb(keyJson.toByteArray(StandardCharsets.UTF_8), XeapiCrypto.STATIC_KEY, encrypt = true),
        )
        val parsed = XeapiCrypto.decryptPublicKey(encryptedKeyB64)
        assertNotNull(parsed)
        assertEquals("7", parsed!!.version)
        assertEquals(32, parsed.publicKey.size)
        assertNull(XeapiCrypto.decryptPublicKey("not_valid_base64!!!"))

        val prepared = XeapiCrypto.prepareXeapiRequest(
            fields = listOf("ids" to "[186016]", "level" to "hires"),
            key = parsed,
            deviceId = "DEV99",
            musicU = "MU",
            csrf = "CS",
            nmtid = "",
        )
        assertTrue(prepared.formBody.contains("B="))
        assertTrue(prepared.formBody.contains("&S="))
        assertTrue(prepared.formBody.contains("&R="))
        assertEquals("ENCRYPTED", prepared.headers["X-Client-Enc-State"])
        assertTrue(prepared.cookieHeader.contains("MUSIC_U=MU"))
    }

    @Test
    fun responseDecoderHandlesPlainGzipAndEncryptedEapi() {
        val sample = """{"code":200,"data":{"ok":true}}"""
        assertEquals(sample, ResponseDecoder.decodeToJsonString(sample.toByteArray(StandardCharsets.UTF_8)))

        val gzipped = gzip(sample.toByteArray(StandardCharsets.UTF_8))
        assertEquals(sample, ResponseDecoder.decodeToJsonString(gzipped))

        val eapiEncrypted = NeteaseCrypto.encryptEapiRaw(sample.toByteArray(StandardCharsets.UTF_8))
        assertEquals(sample, ResponseDecoder.decodeToJsonString(eapiEncrypted))

        val eapiGzipped = NeteaseCrypto.encryptEapiRaw(gzipped)
        assertEquals(sample, ResponseDecoder.decodeToJsonString(eapiGzipped))
    }

    @Test
    fun lyricParserAndBinarySearchMatchReferenceBehavior() {
        val yrc = """
            [1000,1200](1000,400,0)塞北(1400,400,0)胡琴(1800,400,0)南国木柯
            [3500,1000](3500,500,0)江南(4000,500,0)烟雨
        """.trimIndent()
        val tlyric = """
            [00:01.05]Northern fiddle, southern lute
            [00:03.50]Misty rain in Jiangnan
        """.trimIndent()

        val yrcLines = LyricParser.parse(yrc = yrc, lrc = "", tlyric = tlyric)
        assertEquals(2, yrcLines.size)
        assertEquals("塞北胡琴南国木柯", yrcLines[0].fullText)
        assertEquals(listOf("塞北", "胡琴", "南国木柯"), yrcLines[0].words)
        assertEquals("Northern fiddle, southern lute", yrcLines[0].translation)
        assertEquals("江南烟雨", yrcLines[1].fullText)
        assertEquals("Misty rain in Jiangnan", yrcLines[1].translation)

        val lrcOnly = """
            [00:02.00]第一句歌词
            [00:05.250]第二句歌词
            [00:05.250]同时间戳副行
            [00:09.8]第三句歌词
        """.trimIndent()
        val lrcLines = LyricParser.parse(yrc = "", lrc = lrcOnly, tlyric = "")
        assertEquals(4, lrcLines.size)
        assertEquals(2000L, lrcLines[0].timeMs)
        assertEquals(5250L, lrcLines[1].timeMs)
        assertEquals(5250L, lrcLines[2].timeMs)
        assertEquals(9800L, lrcLines[3].timeMs)

        assertEquals(0, findActiveLyricIndex(emptyList(), 5000L))
        for (probeMs in listOf(0L, 1999L, 2000L, 3500L, 5249L, 5250L, 7000L, 9800L, 20000L)) {
            val expected = lrcLines.indexOfLast { it.timeMs <= probeMs }.coerceAtLeast(0)
            assertEquals("Mismatch at $probeMs ms", expected, findActiveLyricIndex(lrcLines, probeMs))
        }
    }

    private fun gzip(input: ByteArray): ByteArray {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(input) }
        return bos.toByteArray()
    }
}
