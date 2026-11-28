package com.shizi.cirrusmusic.data.netease

import com.shizi.cirrusmusic.data.netease.crypto.NeteaseCrypto
import com.shizi.cirrusmusic.data.netease.crypto.ResponseDecoder
import com.shizi.cirrusmusic.data.netease.crypto.XeapiCrypto
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Pure-Kotlin NetEase Cloud Music HTTP Gateway (`EAPI / WEAPI / XEAPI`).
 * All methods are blocking I/O and should be invoked from `Dispatchers.IO`.
 */
class NeteaseGateway(
    private val sessionStore: SessionStore,
) {
    private val reqSeq = AtomicInteger(1)
    private val formMediaType = "application/x-www-form-urlencoded".toMediaType()
    private val xeapiKeyLock = Any()

    internal val activeCoroutineJob = ThreadLocal<kotlinx.coroutines.Job?>()

    @Volatile
    private var xeapiKey: XeapiCrypto.PublicKey? = null

    val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    // ── Transport ────────────────────────────────────────────────────────────

    private inline fun <T> executeCall(request: Request, block: (okhttp3.Response) -> T): T {
        val call = httpClient.newCall(request)
        val handle = activeCoroutineJob.get()?.invokeOnCompletion { cause ->
            if (cause is kotlinx.coroutines.CancellationException) {
                call.cancel()
            }
        }
        try {
            return call.execute().use(block)
        } finally {
            handle?.dispose()
        }
    }

    private fun postEapi(logicalPath: String, payload: JSONObject): JSONObject {
        val snap = sessionStore.read()
        val meta = NeteaseCrypto.EapiMetadata(
            deviceId = snap.deviceId,
            timestampMs = System.currentTimeMillis(),
            requestSuffix = reqSeq.getAndIncrement() % 1000,
            csrf = snap.csrf,
            musicU = snap.musicU,
            nmtid = snap.nmtid,
        )
        val prepared = NeteaseCrypto.prepareEapiRequest(logicalPath, payload, meta)
        val url = "https://interfacepc.music.163.com/eapi/${logicalPath.removePrefix("/api/")}"
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", prepared.userAgent)
            .header("Cookie", prepared.cookieHeader)
            .header("Referer", "https://music.163.com")
            .post(prepared.formBody.toRequestBody(formMediaType))
            .build()
        return executeCall(request) { resp ->
            captureCookies(resp.headers("Set-Cookie"))
            val text = ResponseDecoder.decodeToJsonString(resp.body?.bytes() ?: ByteArray(0))
            runCatching { JSONObject(text) }.getOrElse { JSONObject().put("code", resp.code) }
        }
    }

    private fun postWeapi(logicalPath: String, payload: JSONObject): JSONObject {
        val snap = sessionStore.read()
        val bodyObj = JSONObject(payload.toString()).put("csrf_token", snap.csrf)
        val (params, encSecKey) = NeteaseCrypto.encodeWeapi(bodyObj.toString())
        val form = NeteaseCrypto.formEncodeWeapi(params, encSecKey)
        val url = "https://music.163.com/weapi/${logicalPath.removePrefix("/api/")}?csrf_token=${snap.csrf}"
        val cookieParts = buildList {
            if (snap.musicU.isNotEmpty()) add("MUSIC_U=${snap.musicU}")
            if (snap.csrf.isNotEmpty()) add("__csrf=${snap.csrf}")
            if (snap.nmtid.isNotEmpty()) add("NMTID=${snap.nmtid}")
            add("os=pc")
        }
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .header("Referer", "https://music.163.com")
            .header("Cookie", cookieParts.joinToString("; "))
            .post(form.toRequestBody(formMediaType))
            .build()
        return executeCall(request) { resp ->
            captureCookies(resp.headers("Set-Cookie"))
            val text = ResponseDecoder.decodeToJsonString(resp.body?.bytes() ?: ByteArray(0))
            runCatching { JSONObject(text) }.getOrElse { JSONObject().put("code", resp.code) }
        }
    }

    private fun ensureXeapiKey(): XeapiCrypto.PublicKey {
        xeapiKey?.let { return it }
        synchronized(xeapiKeyLock) {
            xeapiKey?.let { return it }
            val snap = sessionStore.read()
            val ts = System.currentTimeMillis().toString()
            val nonce = XeapiCrypto.decimalNonce16()
            val sig = XeapiCrypto.xeapiSignature(ts, nonce)
            val fields = listOf(
                "appVersion" to "9.5.61",
                "currentKeyVersion" to "",
                "deviceId" to snap.deviceId,
                "nonce" to nonce,
                "os" to "android",
                "requestType" to "active",
                "signature" to sig,
                "t1" to "",
                "t2" to "",
                "timestamp" to ts,
                "uid" to "",
            )
            val formBody = fields.joinToString("&") { (k, v) ->
                "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
            }
            val req = Request.Builder()
                .url("https://interface.music.163.com/api/gorilla/anti/crawler/security/key/get")
                .header("User-Agent", XeapiCrypto.USER_AGENT)
                .header("Cookie", "deviceId=${snap.deviceId}")
                .post(formBody.toRequestBody(formMediaType))
                .build()
            return executeCall(req) { resp ->
                val text = ResponseDecoder.decodeToJsonString(resp.body?.bytes() ?: ByteArray(0))
                val obj = JSONObject(text)
                val enc = obj.optJSONObject("data")?.optString("encryptedData", "")
                    ?: obj.optString("encryptedData", "")
                val parsed = XeapiCrypto.decryptPublicKey(enc)
                    ?: error("Failed to decrypt XEAPI public key (code=${obj.optInt("code", -1)})")
                xeapiKey = parsed
                parsed
            }
        }
    }

    fun postXeapi(logicalPath: String, fields: List<Pair<String, String>>): JSONObject {
        val snap = sessionStore.read()
        val key = ensureXeapiKey()
        val prepared = XeapiCrypto.prepareXeapiRequest(
            fields = fields,
            key = key,
            deviceId = snap.deviceId,
            musicU = snap.musicU,
            csrf = snap.csrf,
            nmtid = snap.nmtid,
        )
        val url = "https://interface3.music.163.com/xeapi/${logicalPath.removePrefix("/api/")}"
        val builder = Request.Builder()
            .url(url)
            .header("Cookie", prepared.cookieHeader)
            .post(prepared.formBody.toRequestBody(formMediaType))
        prepared.headers.forEach { (k, v) -> builder.header(k, v) }
        return executeCall(builder.build()) { resp ->
            captureCookies(resp.headers("Set-Cookie"))
            val text = ResponseDecoder.decodeToJsonString(resp.body?.bytes() ?: ByteArray(0))
            runCatching { JSONObject(text) }.getOrElse { JSONObject().put("code", resp.code) }
        }
    }

    // ── Stream URL, Lyrics & Like ────────────────────────────────────────────

    fun fetchSongStreamUrl(songId: String, level: String): StreamUrlInfo {
        val obj = postXeapi(
            "/api/song/enhance/player/url/v1",
            listOf(
                "ids" to "[$songId]",
                "level" to level,
                "encodeType" to "flac",
            ),
        )
        val row = obj.optJSONArray("data")?.optJSONObject(0)
            ?: return StreamUrlInfo(null, "", "", 0L, 0L, false, obj.optString("message", "未返回音源"))
        val rawUrl = row.optString("url", "").ifEmpty { null }?.let { ensureHttps(it) }
        return StreamUrlInfo(
            url = rawUrl,
            actualLevel = row.optString("level", level),
            type = row.optString("type", ""),
            sizeBytes = row.optLong("size", 0L),
            bitrate = row.optLong("br", 0L),
            isFreeTrial = row.optJSONObject("freeTrialInfo") != null,
            message = obj.optString("message", ""),
        )
    }

    fun fetchSongLyrics(songId: String): List<LyricLine> {
        val obj = postEapi(
            "/api/song/lyric/v1",
            JSONObject()
                .put("id", songId)
                .put("cp", false)
                .put("tv", 0).put("lv", 0).put("rv", 0)
                .put("kv", 0).put("yv", 0).put("ytv", 0).put("yrv", 0),
        )
        val yrc = obj.optJSONObject("yrc")?.optString("lyric", "") ?: ""
        val lrc = obj.optJSONObject("lrc")?.optString("lyric", "") ?: ""
        val tlyric = obj.optJSONObject("tlyric")?.optString("lyric", "") ?: ""
        return LyricParser.parse(yrc, lrc, tlyric)
    }

    fun fetchLikedSongIds(userId: Long): Set<String> {
        val obj = postWeapi("/api/song/like/get", JSONObject().put("uid", userId))
        val arr = obj.optJSONArray("ids") ?: return emptySet()
        return buildSet {
            for (i in 0 until arr.length()) {
                val id = arr.optLong(i, 0L)
                if (id > 0L) add(id.toString())
            }
        }
    }

    fun likeSong(songId: String, like: Boolean): Boolean {
        val obj = postWeapi(
            "/api/radio/like",
            JSONObject()
                .put("trackId", songId)
                .put("like", like)
                .put("alg", "itembased")
                .put("time", 3),
        )
        return obj.optInt("code", -1) == 200
    }

    /** Anti-duplicate listening scrobble (`/api/feedback/weblog`). */
    fun scrobbleTrack(songId: String, playedSec: Int): Boolean {
        if (!sessionStore.read().isLoggedIn) return false
        val logItem = JSONObject().apply {
            put("action", "play")
            put(
                "json",
                JSONObject().apply {
                    put("download", 0)
                    put("end", "playend")
                    put("id", songId.toLongOrNull() ?: 0L)
                    put("sourceId", "")
                    put("time", playedSec.coerceAtLeast(1))
                    put("type", "song")
                    put("wifi", 0)
                    put("source", "list")
                },
            )
        }
        val logs = JSONArray().put(logItem)
        val obj = postWeapi("/api/feedback/weblog", JSONObject().put("logs", logs.toString()))
        return obj.optInt("code", -1) == 200
    }

    private fun captureCookies(setCookies: List<String>) {
        if (setCookies.isEmpty()) return
        var newMusicU: String? = null
        var newCsrf: String? = null
        var newNmtid: String? = null
        for (raw in setCookies) {
            val lower = raw.lowercase()
            // Never accept cookie deletion headers (Max-Age=0 or epoch Expires)
            if (lower.contains("max-age=0") || lower.contains("1970")) continue
            val kv = raw.substringBefore(';').trim()
            val eq = kv.indexOf('=')
            if (eq <= 0) continue
            val name = kv.substring(0, eq).trim()
            val value = kv.substring(eq + 1).trim().trim('"')
            if (value.isEmpty() || value.equals("deleted", ignoreCase = true) || value.equals("null", ignoreCase = true)) continue
            when (name) {
                // Valid NetEase MUSIC_U tokens are long hex strings (>32 chars); ignore junk/placeholder values
                "MUSIC_U" -> if (value.length >= 24) newMusicU = value
                "__csrf" -> newCsrf = value
                "NMTID" -> newNmtid = value
            }
        }
        if (newMusicU != null || newCsrf != null || newNmtid != null) {
            sessionStore.update { cur ->
                cur.copy(
                    musicU = newMusicU ?: cur.musicU,
                    csrf = newCsrf ?: cur.csrf,
                    nmtid = newNmtid ?: cur.nmtid,
                )
            }
        }
    }

    // ── Auth & Account ───────────────────────────────────────────────────────

    fun createQrUnikey(): String? {
        val obj = postEapi("/api/login/qrcode/unikey", JSONObject().put("type", 3))
        return obj.optString("unikey", "").ifEmpty { null }
    }

    fun pollQrLogin(unikey: String): QrPollResult {
        val obj = postEapi(
            "/api/login/qrcode/client/login",
            JSONObject().put("type", 3).put("key", unikey),
        )
        val code = obj.optInt("code", -1)
        val state = when (code) {
            800 -> QrPollState.Expired
            801 -> QrPollState.WaitingScan
            802 -> QrPollState.WaitingConfirm
            803 -> QrPollState.Success
            else -> QrPollState.Error
        }
        return QrPollResult(
            state = state,
            code = code,
            message = obj.optString("message", ""),
            nickname = obj.optString("nickname", ""),
            avatarUrl = ensureHttps(obj.optString("avatarUrl", "")),
        )
    }

    fun fetchAccountProfile(): AccountProfile? {
        val obj = postWeapi("/api/w/nuser/account/get", JSONObject())
        val profile = obj.optJSONObject("profile") ?: return null
        val account = obj.optJSONObject("account")
        val uid = profile.optLong("userId", account?.optLong("id", 0L) ?: 0L)
        if (uid <= 0L) return null
        val result = AccountProfile(
            userId = uid,
            nickname = profile.optString("nickname", "网易云用户"),
            avatarUrl = ensureHttps(profile.optString("avatarUrl", "")),
            vipType = profile.optInt("vipType", account?.optInt("vipType", 0) ?: 0),
        )
        sessionStore.update { cur ->
            cur.copy(
                userId = result.userId,
                nickname = result.nickname,
                avatarUrl = result.avatarUrl,
                vipType = result.vipType,
            )
        }
        return result
    }

    // ── Discover ─────────────────────────────────────────────────────────────

    fun fetchPersonalizedPlaylists(limit: Int = 12): List<NeteasePlaylist> {
        val obj = postWeapi(
            "/api/personalized/playlist",
            JSONObject().put("limit", limit).put("total", true).put("n", 1000),
        )
        val arr = obj.optJSONArray("result") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                add(
                    NeteasePlaylist(
                        id = p.optLong("id").toString(),
                        title = p.optString("name", ""),
                        subtitle = p.optString("copywriter", "").ifBlank {
                            "${formatPlayCount(p.optLong("playCount", 0L))} 播放"
                        },
                        coverUrl = ensureHttps(p.optString("picUrl", "")),
                        trackCount = p.optInt("trackCount", 0),
                        playCount = p.optLong("playCount", 0L),
                        tag = "推荐歌单",
                    ),
                )
            }
        }
    }

    fun fetchDailyRecommendSongs(): List<NeteaseTrack> {
        val obj = postWeapi("/api/v3/discovery/recommend/songs", JSONObject())
        val arr = obj.optJSONObject("data")?.optJSONArray("dailySongs")
            ?: obj.optJSONArray("recommend")
            ?: return emptyList()
        return parseTrackArray(arr)
    }

    fun fetchToplists(): List<NeteasePlaylist> {
        val obj = postWeapi("/api/toplist", JSONObject())
        val arr = obj.optJSONArray("list") ?: return emptyList()
        return buildList {
            for (i in 0 until minOf(arr.length(), 10)) {
                val p = arr.optJSONObject(i) ?: continue
                add(
                    NeteasePlaylist(
                        id = p.optLong("id").toString(),
                        title = p.optString("name", ""),
                        subtitle = p.optString("updateFrequency", "官方榜单"),
                        coverUrl = ensureHttps(p.optString("coverImgUrl", "")),
                        trackCount = p.optInt("trackCount", 0),
                        playCount = p.optLong("playCount", 0L),
                        tag = "排行榜",
                    ),
                )
            }
        }
    }

    fun fetchPersonalFm(): List<NeteaseTrack> {
        val obj = postWeapi("/api/v1/radio/get", JSONObject())
        val arr = obj.optJSONArray("data") ?: return emptyList()
        return parseTrackArray(arr)
    }

    // ── Search ───────────────────────────────────────────────────────────────

    fun fetchHotSearch(): List<HotSearchItem> {
        val obj = postWeapi("/api/hotsearchlist/get", JSONObject())
        val arr = obj.optJSONArray("data") ?: return emptyList()
        return buildList {
            for (i in 0 until minOf(arr.length(), 12)) {
                val item = arr.optJSONObject(i) ?: continue
                val kw = item.optString("searchWord", "")
                if (kw.isNotBlank()) {
                    add(
                        HotSearchItem(
                            keyword = kw,
                            content = item.optString("content", ""),
                            score = item.optLong("score", 0L),
                        ),
                    )
                }
            }
        }
    }

    fun searchTracks(keywords: String, limit: Int = 25): List<NeteaseTrack> {
        val obj = postEapi(
            "/api/cloudsearch/pc",
            JSONObject()
                .put("s", keywords)
                .put("type", 1)
                .put("limit", limit)
                .put("offset", 0)
                .put("total", true),
        )
        val arr = obj.optJSONObject("result")?.optJSONArray("songs") ?: return emptyList()
        return parseTrackArray(arr)
    }

    fun searchPlaylists(keywords: String, limit: Int = 15): List<NeteasePlaylist> {
        val obj = postEapi(
            "/api/cloudsearch/pc",
            JSONObject()
                .put("s", keywords)
                .put("type", 1000)
                .put("limit", limit)
                .put("offset", 0)
                .put("total", true),
        )
        val arr = obj.optJSONObject("result")?.optJSONArray("playlists") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                add(
                    NeteasePlaylist(
                        id = p.optLong("id").toString(),
                        title = p.optString("name", ""),
                        subtitle = p.optJSONObject("creator")?.optString("nickname", "") ?: "",
                        coverUrl = ensureHttps(p.optString("coverImgUrl", "")),
                        trackCount = p.optInt("trackCount", 0),
                        playCount = p.optLong("playCount", 0L),
                        tag = "搜索歌单",
                    ),
                )
            }
        }
    }

    // ── Playlist Detail & Library ────────────────────────────────────────────

    fun fetchPlaylistDetail(playlistId: String, maxTracks: Int = 60): NeteasePlaylistDetail? {
        val obj = postEapi(
            "/api/v6/playlist/detail",
            JSONObject().put("id", playlistId).put("n", maxTracks).put("s", 8),
        )
        val pl = obj.optJSONObject("playlist") ?: return null
        val summary = NeteasePlaylist(
            id = pl.optLong("id").toString(),
            title = pl.optString("name", ""),
            subtitle = pl.optString("description", "").ifBlank {
                pl.optJSONObject("creator")?.optString("nickname", "网易云歌单") ?: "网易云歌单"
            },
            coverUrl = ensureHttps(pl.optString("coverImgUrl", "")),
            trackCount = pl.optInt("trackCount", 0),
            playCount = pl.optLong("playCount", 0L),
            creatorName = pl.optJSONObject("creator")?.optString("nickname", "") ?: "",
            tag = "歌单",
        )
        val trackIdsArr = pl.optJSONArray("trackIds")
        val tracks = if (trackIdsArr != null && trackIdsArr.length() > 0) {
            val ids = buildList {
                for (i in 0 until minOf(trackIdsArr.length(), maxTracks)) {
                    val id = trackIdsArr.optJSONObject(i)?.optLong("id", 0L) ?: 0L
                    if (id > 0L) add(id)
                }
            }
            fetchSongDetails(ids).ifEmpty {
                pl.optJSONArray("tracks")?.let { parseTrackArray(it) } ?: emptyList()
            }
        } else {
            pl.optJSONArray("tracks")?.let { parseTrackArray(it) } ?: emptyList()
        }
        return NeteasePlaylistDetail(summary, tracks)
    }

    fun fetchSongDetails(ids: List<Long>): List<NeteaseTrack> {
        if (ids.isEmpty()) return emptyList()
        val cArray = JSONArray()
        ids.forEach { id -> cArray.put(JSONObject().put("id", id)) }
        val obj = postEapi("/api/v3/song/detail", JSONObject().put("c", cArray.toString()))
        val arr = obj.optJSONArray("songs") ?: return emptyList()
        return parseTrackArray(arr)
    }

    fun fetchUserPlaylists(userId: Long, limit: Int = 40): List<NeteasePlaylist> {
        val obj = postWeapi(
            "/api/user/playlist",
            JSONObject().put("uid", userId).put("limit", limit).put("offset", 0).put("includeVideo", false),
        )
        val arr = obj.optJSONArray("playlist") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                val creator = p.optJSONObject("creator")?.optString("nickname", "") ?: ""
                val isMine = p.optLong("userId", 0L) == userId
                add(
                    NeteasePlaylist(
                        id = p.optLong("id").toString(),
                        title = p.optString("name", ""),
                        subtitle = if (isMine) "自建歌单 · ${p.optInt("trackCount", 0)} 首" else "$creator · ${p.optInt("trackCount", 0)} 首",
                        coverUrl = ensureHttps(p.optString("coverImgUrl", "")),
                        trackCount = p.optInt("trackCount", 0),
                        playCount = p.optLong("playCount", 0L),
                        creatorName = creator,
                        tag = if (i == 0 && isMine) "我喜欢" else if (isMine) "自建歌单" else "收藏歌单",
                    ),
                )
            }
        }
    }

    // ── Playlist Management ──────────────────────────────────────────────────

    fun createPlaylist(name: String, isPrivate: Boolean = false): NeteasePlaylist? {
        val payload = JSONObject()
            .put("name", name.trim())
            .put("privacy", if (isPrivate) "10" else "0")
            .put("type", "NORMAL")
        val obj = postWeapi("/api/playlist/create", payload)
        if (obj.optInt("code", -1) != 200) return null
        val pl = obj.optJSONObject("playlist")
        val id = pl?.optLong("id", 0L)?.takeIf { it > 0L } ?: obj.optLong("id", 0L)
        if (id <= 0L) return null
        return NeteasePlaylist(
            id = id.toString(),
            title = pl?.optString("name", name.trim()) ?: name.trim(),
            subtitle = "自建歌单 · 0 首",
            coverUrl = ensureHttps(pl?.optString("coverImgUrl", "") ?: ""),
            trackCount = pl?.optInt("trackCount", 0) ?: 0,
            playCount = 0L,
            creatorName = sessionStore.read().nickname,
            tag = "自建歌单",
        )
    }

    fun manipulatePlaylistTrack(playlistId: String, songId: String, add: Boolean): Boolean {
        val payload = JSONObject()
            .put("op", if (add) "add" else "del")
            .put("pid", playlistId)
            .put("trackIds", "[$songId]")
            .put("imme", "true")
        val obj = postWeapi("/api/playlist/manipulate/tracks", payload)
        val code = obj.optInt("code", -1)
        val bodyCode = obj.optJSONObject("body")?.optInt("code", -1) ?: -1
        return code == 200 || bodyCode == 200
    }

    fun deletePlaylist(playlistId: String): Boolean {
        val payload = JSONObject().put("ids", "[$playlistId]")
        val obj = postWeapi("/api/playlist/remove", payload)
        return obj.optInt("code", -1) == 200
    }

    /**
     * NetEase Heartbeat / Intelligence Mode (`/api/playmode/intelligence/list`).
     * Blends the user's liked songs with algorithmically matched recommendations.
     */
    fun fetchIntelligenceList(songId: String, playlistId: String): List<NeteaseTrack> {
        val payload = JSONObject()
            .put("songId", songId)
            .put("playlistId", playlistId)
            .put("startMusicId", songId)
            .put("type", "fromPlayOne")
            .put("count", 1)
        val obj = postWeapi("/api/playmode/intelligence/list", payload)
        val arr = obj.optJSONArray("data") ?: return emptyList()
        val songsArr = JSONArray()
        for (i in 0 until arr.length()) {
            val row = arr.optJSONObject(i) ?: continue
            val songInfo = row.optJSONObject("songInfo") ?: continue
            songsArr.put(songInfo)
        }
        return parseTrackArray(songsArr)
    }

    // ── Comments (Read-only) & Cloud Drive ───────────────────────────────────

    fun fetchSongComments(
        songId: String,
        sortMode: CommentSortMode,
        pageNo: Int = 1,
        pageSize: Int = 20,
        beforeTime: Long = 0L,
    ): CommentPage {
        val threadId = "R_SO_4_$songId"
        val offset = ((pageNo - 1) * pageSize).coerceAtLeast(0)
        val cursor: Any = when (sortMode) {
            CommentSortMode.Hot -> "normalHot#$offset"
            CommentSortMode.Latest -> if (pageNo <= 1) "0" else beforeTime.toString()
        }
        val payload = JSONObject()
            .put("threadId", threadId)
            .put("pageNo", pageNo)
            .put("pageSize", pageSize)
            .put("cursor", cursor)
            .put("sortType", sortMode.sortType)
            .put("showInner", true)
        val obj = postEapi("/api/v2/resource/comments", payload)
        val data = obj.optJSONObject("data") ?: return CommentPage(emptyList(), 0L, false, 0L)
        val arr = data.optJSONArray("comments") ?: JSONArray()
        val comments = buildList {
            for (i in 0 until arr.length()) {
                val c = arr.optJSONObject(i) ?: continue
                parseComment(c)?.let { add(it) }
            }
        }
        val lastTime = comments.lastOrNull()?.timeMs ?: 0L
        return CommentPage(
            comments = comments,
            totalCount = data.optLong("totalCount", comments.size.toLong()),
            hasMore = data.optBoolean("hasMore", false),
            nextCursor = lastTime,
        )
    }

    fun fetchCommentFloor(
        songId: String,
        parentCommentId: String,
        time: Long = -1L,
        limit: Int = 20,
    ): CommentFloorPage {
        val payload = JSONObject()
            .put("parentCommentId", parentCommentId)
            .put("threadId", "R_SO_4_$songId")
            .put("time", time)
            .put("limit", limit)
        val obj = postWeapi("/api/resource/comment/floor/get", payload)
        val data = obj.optJSONObject("data") ?: return CommentFloorPage(null, emptyList(), 0L, false, -1L)
        val owner = data.optJSONObject("ownerComment")?.let { parseComment(it) }
        val arr = data.optJSONArray("comments") ?: JSONArray()
        val replies = buildList {
            for (i in 0 until arr.length()) {
                val c = arr.optJSONObject(i) ?: continue
                parseComment(c)?.let { add(it) }
            }
        }
        return CommentFloorPage(
            ownerComment = owner,
            replies = replies,
            totalCount = data.optLong("totalCount", replies.size.toLong()),
            hasMore = data.optBoolean("hasMore", false),
            nextTime = data.optLong("time", replies.lastOrNull()?.timeMs ?: -1L),
        )
    }

    fun fetchCloudSongs(limit: Int = 100, offset: Int = 0): CloudDrivePage {
        val obj = postWeapi(
            "/api/v1/cloud/get",
            JSONObject().put("limit", limit).put("offset", offset),
        )
        val arr = obj.optJSONArray("data") ?: JSONArray()
        val tracks = buildList {
            for (i in 0 until arr.length()) {
                val row = arr.optJSONObject(i) ?: continue
                val simple = row.optJSONObject("simpleSong")
                val id = row.optLong("songId", simple?.optLong("id", 0L) ?: 0L)
                if (id <= 0L) continue
                val title = row.optString("songName", "")
                    .ifBlank { simple?.optString("name", "") ?: "" }
                    .ifBlank { row.optString("fileName", "云盘歌曲") }
                val arArr = simple?.optJSONArray("ar")
                val simpleArtist = buildList {
                    if (arArr != null) {
                        for (j in 0 until arArr.length()) {
                            val n = arArr.optJSONObject(j)?.optString("name", "") ?: ""
                            if (n.isNotBlank()) add(n)
                        }
                    }
                }.joinToString(" / ")
                val artist = row.optString("artist", "").ifBlank { simpleArtist }.ifBlank { "未知歌手" }
                val al = simple?.optJSONObject("al")
                val album = row.optString("album", "").ifBlank { al?.optString("name", "") ?: "音乐云盘" }
                val coverUrl = ensureHttps(al?.optString("picUrl", "") ?: "")
                val durationMs = simple?.optLong("dt", 0L) ?: 0L
                val br = row.optLong("bitrate", 0L)
                val badge = when {
                    br >= 900 -> "SQ"
                    br >= 300 -> "HQ"
                    else -> "云盘"
                }
                add(
                    NeteaseTrack(
                        id = id.toString(),
                        title = title,
                        artist = artist,
                        album = album,
                        durationSec = (durationMs / 1000L).toInt().coerceAtLeast(1),
                        coverUrl = coverUrl,
                        fee = 0,
                        qualityBadge = badge,
                    ),
                )
            }
        }
        return CloudDrivePage(
            tracks = tracks,
            totalCount = obj.optInt("count", tracks.size),
            usedBytes = obj.optString("size", "0").toLongOrNull() ?: obj.optLong("size", 0L),
            maxBytes = obj.optString("maxSize", "0").toLongOrNull() ?: obj.optLong("maxSize", 0L),
            hasMore = obj.optBoolean("hasMore", false),
        )
    }

    private fun parseComment(c: JSONObject): NeteaseComment? {
        val id = c.optLong("commentId", 0L)
        if (id <= 0L) return null
        val user = c.optJSONObject("user")
        val floor = c.optJSONObject("showFloorComment")
        val beReplied = c.optJSONArray("beReplied")?.optJSONObject(0)
        val ipLoc = c.optJSONObject("ipLocation")?.optString("location", "") ?: ""
        return NeteaseComment(
            id = id.toString(),
            authorName = user?.optString("nickname", "云村乐迷") ?: "云村乐迷",
            avatarUrl = ensureHttps(user?.optString("avatarUrl", "") ?: ""),
            content = c.optString("content", "").trim(),
            timeMs = c.optLong("time", 0L),
            timeStr = c.optString("timeStr", ""),
            likedCount = c.optLong("likedCount", 0L),
            replyCount = floor?.optInt("replyCount", 0) ?: 0,
            ipLocation = ipLoc,
            repliedAuthor = beReplied?.optJSONObject("user")?.optString("nickname", "") ?: "",
            repliedContent = beReplied?.optString("content", "")?.trim() ?: "",
        )
    }

    // ── Parsing Helpers ──────────────────────────────────────────────────────

    private fun parseTrackArray(arr: JSONArray): List<NeteaseTrack> = buildList {
        for (i in 0 until arr.length()) {
            val s = arr.optJSONObject(i) ?: continue
            val id = s.optLong("id", 0L)
            if (id <= 0L) continue
            val arArr = s.optJSONArray("ar") ?: s.optJSONArray("artists")
            val artists = buildList {
                if (arArr != null) {
                    for (j in 0 until arArr.length()) {
                        val name = arArr.optJSONObject(j)?.optString("name", "") ?: ""
                        if (name.isNotBlank()) add(name)
                    }
                }
            }.joinToString(" / ").ifBlank { "未知歌手" }
            val al = s.optJSONObject("al") ?: s.optJSONObject("album")
            val albumName = al?.optString("name", "") ?: ""
            val coverUrl = ensureHttps(al?.optString("picUrl", "") ?: "")
            val durationMs = s.optLong("dt", s.optLong("duration", 0L))
            val fee = s.optInt("fee", 0)
            val badge = when {
                s.optJSONObject("hr") != null -> "Hi-Res"
                s.optJSONObject("sq") != null -> "SQ"
                fee == 1 -> "VIP"
                else -> "HQ"
            }
            add(
                NeteaseTrack(
                    id = id.toString(),
                    title = s.optString("name", "未命名歌曲"),
                    artist = artists,
                    album = albumName,
                    durationSec = (durationMs / 1000L).toInt().coerceAtLeast(1),
                    coverUrl = coverUrl,
                    fee = fee,
                    qualityBadge = badge,
                ),
            )
        }
    }

    private fun ensureHttps(url: String): String =
        if (url.startsWith("http://")) "https://${url.removePrefix("http://")}" else url

    private fun formatPlayCount(count: Long): String = when {
        count >= 100_000_000L -> String.format("%.1f 亿", count / 100_000_000.0)
        count >= 10_000L -> String.format("%.1f 万", count / 10_000.0)
        else -> count.toString()
    }
}
