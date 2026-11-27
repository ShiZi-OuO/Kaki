package com.shizi.cirrusmusic.data.netease

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import org.json.JSONObject
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Thread-safe, crash-resilient session credential store (`AndroidKeyStore` AES-256-GCM primary
 * with app-private fallback if the device Keystore hiccups on cold boot).
 * Zero GMS dependencies; stores NetEase cookies (`MUSIC_U`, `__csrf`, `NMTID`) and cached profile.
 */
class SessionStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var cachedSession: SessionSnapshot? = null

    data class SessionSnapshot(
        val deviceId: String,
        val musicU: String = "",
        val csrf: String = "",
        val nmtid: String = "",
        val userId: Long = 0L,
        val nickname: String = "",
        val avatarUrl: String = "",
        val vipType: Int = 0,
    ) {
        val isLoggedIn: Boolean get() = musicU.isNotBlank() && userId > 0L
    }

    @Synchronized
    fun read(): SessionSnapshot {
        cachedSession?.let { return it }
        val devId = ensureDeviceId()
        val blob = prefs.getString(KEY_ENCRYPTED_BLOB, null)
        var parsed: JSONObject? = null
        if (blob != null) {
            parsed = runCatching { decryptJson(blob) }
                .onFailure { err ->
                    Log.w(TAG, "Keystore decrypt failed on first try, retrying once: ${err.javaClass.simpleName}: ${err.message}")
                }
                .getOrNull()
                ?: runCatching { decryptJson(blob) }
                    .onFailure { err ->
                        Log.e(TAG, "Keystore decrypt failed twice, falling back to app-private backup: ${err.javaClass.simpleName}: ${err.message}")
                    }
                    .getOrNull()
        }
        // Fallback to app-private (MODE_PRIVATE) backup if AndroidKeyStore had a transient/OS error
        if (parsed == null) {
            val fallbackRaw = prefs.getString(KEY_FALLBACK_BLOB, null)
            if (fallbackRaw != null) {
                parsed = runCatching {
                    val decoded = String(Base64.decode(fallbackRaw, Base64.NO_WRAP), StandardCharsets.UTF_8)
                    JSONObject(decoded)
                }.getOrNull()
                if (parsed != null) {
                    Log.i(TAG, "Recovered session from app-private fallback store (userId=${parsed.optLong("userId", 0L)})")
                }
            }
        }
        val snap = if (parsed != null) {
            SessionSnapshot(
                deviceId = devId,
                musicU = parsed.optString("musicU", ""),
                csrf = parsed.optString("csrf", ""),
                nmtid = parsed.optString("nmtid", ""),
                userId = parsed.optLong("userId", 0L),
                nickname = parsed.optString("nickname", ""),
                avatarUrl = parsed.optString("avatarUrl", ""),
                vipType = parsed.optInt("vipType", 0),
            )
        } else {
            SessionSnapshot(deviceId = devId)
        }
        // Only cache in memory if we either parsed validly or there was genuinely no saved blob on disk
        if (parsed != null || (blob == null && prefs.getString(KEY_FALLBACK_BLOB, null) == null)) {
            cachedSession = snap
        }
        return snap
    }

    @Synchronized
    fun update(transform: (SessionSnapshot) -> SessionSnapshot): SessionSnapshot {
        val current = read()
        val next = transform(current)
        // Guard: never let a background non-login cookie update (like NMTID) accidentally wipe an existing login
        val protectedNext = if (current.isLoggedIn && next.musicU.isBlank()) {
            Log.w(TAG, "Blocked accidental empty musicU overwrite on logged-in session")
            next.copy(musicU = current.musicU, userId = current.userId)
        } else {
            next
        }
        cachedSession = protectedNext
        val json = JSONObject().apply {
            put("musicU", protectedNext.musicU)
            put("csrf", protectedNext.csrf)
            put("nmtid", protectedNext.nmtid)
            put("userId", protectedNext.userId)
            put("nickname", protectedNext.nickname)
            put("avatarUrl", protectedNext.avatarUrl)
            put("vipType", protectedNext.vipType)
        }
        val encrypted = runCatching { encryptJson(json) }
            .onFailure { err ->
                Log.w(TAG, "Keystore encrypt failed, relying on app-private backup: ${err.javaClass.simpleName}: ${err.message}")
            }
            .getOrNull()
        val fallbackEncoded = Base64.encodeToString(
            json.toString().toByteArray(StandardCharsets.UTF_8),
            Base64.NO_WRAP,
        )
        // Use synchronous commit() so force-stop / process kill immediately after login NEVER drops credentials
        prefs.edit().apply {
            if (encrypted != null) putString(KEY_ENCRYPTED_BLOB, encrypted)
            putString(KEY_FALLBACK_BLOB, fallbackEncoded)
        }.commit()
        return protectedNext
    }

    @Synchronized
    fun clearSession(): SessionSnapshot {
        val cleared = SessionSnapshot(deviceId = ensureDeviceId())
        cachedSession = cleared
        prefs.edit()
            .remove(KEY_ENCRYPTED_BLOB)
            .remove(KEY_FALLBACK_BLOB)
            .commit()
        return cleared
    }

    private fun ensureDeviceId(): String {
        val existing = prefs.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString().replace("-", "").uppercase()
        prefs.edit().putString(KEY_DEVICE_ID, created).commit()
        return created
    }

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private fun encryptJson(obj: JSONObject): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ct = cipher.doFinal(obj.toString().toByteArray(StandardCharsets.UTF_8))
        val packed = ByteArray(1 + iv.size + ct.size)
        packed[0] = iv.size.toByte()
        System.arraycopy(iv, 0, packed, 1, iv.size)
        System.arraycopy(ct, 0, packed, 1 + iv.size, ct.size)
        return Base64.encodeToString(packed, Base64.NO_WRAP)
    }

    private fun decryptJson(encoded: String): JSONObject {
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        val ivLen = packed[0].toInt() and 0xFF
        val iv = packed.copyOfRange(1, 1 + ivLen)
        val ct = packed.copyOfRange(1 + ivLen, packed.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
        val plain = cipher.doFinal(ct)
        return JSONObject(String(plain, StandardCharsets.UTF_8))
    }

    companion object {
        private const val TAG = "SessionStore"
        private const val PREFS_NAME = "cirrus_secure_session"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_ENCRYPTED_BLOB = "enc_session_v1"
        private const val KEY_FALLBACK_BLOB = "session_backup_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "cirrus_netease_session_aes256"
    }
}
