package com.softify.data.resolvers

import com.softify.core.model.StreamInfo
import com.softify.core.model.Track
import com.softify.core.network.HttpClientFactory
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

class SaavnResolver(
    private val http: HttpClient,
    private val scoreMatch: (Track, String, String, Long, String) -> Float,
) {
    private val desKey = SecretKeySpec("38346591".toByteArray(StandardCharsets.UTF_8), "DES")

    suspend fun resolve(track: Track): StreamInfo? = runCatching {
        val primaryArtist = track.artist.split(',', '&', '/').firstOrNull()?.trim().orEmpty()
        val q = URLEncoder.encode("${track.title} $primaryArtist".trim(), "UTF-8")
        val url = "https://www.jiosaavn.com/api.php?__call=search.getResults&_format=json&_marker=0&api_version=4&ctx=web6dot0&n=8&p=1&q=$q"
        val raw = http.get(url) {
            header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36")
        }.bodyAsText()
        val results = HttpClientFactory.json.parseToJsonElement(raw).jsonObject["results"]?.jsonArray
            ?: emptyList()

        var bestScore = 0.62f
        var bestEnc: String? = null
        var best320 = false
        for (item in results) {
            val obj = item.jsonObject
            val mi = obj["more_info"]?.jsonObject ?: continue
            val title = unescape(obj["title"]?.jsonPrimitive?.content.orEmpty())
            val album = unescape(mi["album"]?.jsonPrimitive?.content.orEmpty())
            val durMs = (mi["duration"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L) * 1000L
            val artists = mi["artistMap"]?.jsonObject?.get("primary_artists")?.jsonArray
                ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content?.let(::unescape) }
                ?.joinToString(", ").orEmpty()
            val enc = mi["encrypted_media_url"]?.jsonPrimitive?.content ?: continue
            val score = scoreMatch(track, title, artists, durMs, album)
            val is320 = mi["320kbps"]?.jsonPrimitive?.content == "true"
            val betterQualityTie = bestEnc != null && is320 && !best320 && score >= (bestScore - 0.04f).coerceAtLeast(0.60f)
            val beatsCurrent = score > bestScore || (score == bestScore && (is320 || !best320)) || betterQualityTie
            if (bestEnc == null && score >= bestScore || (bestEnc != null && beatsCurrent)) {
                bestScore = maxOf(bestScore, score)
                bestEnc = enc
                best320 = is320
            }
        }
        // Fallback when search.getResults returns empty (common on JioSaavn geo/web6dot0):
        // resolve matching album IDs via autocomplete.get -> content.getAlbumDetails.
        if (bestEnc == null) {
            val acUrl = "https://www.jiosaavn.com/api.php?__call=autocomplete.get&_format=json&_marker=0&cc=in&includeMetaTags=1&query=$q"
            val acRaw = runCatching {
                http.get(acUrl) {
                    header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36")
                }.bodyAsText()
            }.getOrNull()
            val albumIds = acRaw?.let {
                runCatching {
                    HttpClientFactory.json.parseToJsonElement(it).jsonObject["albums"]?.jsonObject?.get("data")?.jsonArray
                        ?.mapNotNull { a -> a.jsonObject["id"]?.jsonPrimitive?.content }
                        ?.take(3)
                }.getOrNull()
            }.orEmpty()
            for (aid in albumIds) {
                val albUrl = "https://www.jiosaavn.com/api.php?__call=content.getAlbumDetails&_format=json&cc=in&albumid=$aid"
                val albRaw = runCatching {
                    http.get(albUrl) {
                        header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/124.0.0.0 Safari/537.36")
                    }.bodyAsText()
                }.getOrNull() ?: continue
                val songs = runCatching {
                    HttpClientFactory.json.parseToJsonElement(albRaw).jsonObject["songs"]?.jsonArray
                }.getOrNull() ?: continue
                for (s in songs) {
                    val so = s.jsonObject
                    val title = unescape(so["song"]?.jsonPrimitive?.content.orEmpty())
                    val album = unescape(so["album"]?.jsonPrimitive?.content.orEmpty())
                    val durMs = (so["duration"]?.jsonPrimitive?.content?.toLongOrNull() ?: 0L) * 1000L
                    val artists = unescape(so["primary_artists"]?.jsonPrimitive?.content.orEmpty())
                    val enc = so["encrypted_media_url"]?.jsonPrimitive?.content ?: continue
                    val score = scoreMatch(track, title, artists, durMs, album)
                    val is320 = so["320kbps"]?.jsonPrimitive?.content == "true"
                    val betterQualityTie = bestEnc != null && is320 && !best320 && score >= (bestScore - 0.04f).coerceAtLeast(0.60f)
                    val beatsCurrent = score > bestScore || (score == bestScore && (is320 || !best320)) || betterQualityTie
                    if (bestEnc == null && score >= bestScore || (bestEnc != null && beatsCurrent)) {
                        bestScore = maxOf(bestScore, score)
                        bestEnc = enc
                        best320 = is320
                    }
                }
            }
        }
        val encUrl = bestEnc ?: return@runCatching null
        val decrypted = decryptUrl(encUrl).replace("http://", "https://")
        val targetSuffix = if (best320) "_320.mp4" else "_160.mp4"
        val finalUrl = decrypted.replace(Regex("_(48|96|160|320)\\.mp4"), targetSuffix)
        StreamInfo(
            url = finalUrl,
            container = "m4a",
            codec = "aac",
            bitrateBps = if (best320) 320_000 else 160_000,
            providerName = if (best320) "jiosaavn_studio (320kbps)" else "jiosaavn (160kbps)",
        )
    }.getOrNull()

    private fun decryptUrl(enc: String): String {
        val cipher = Cipher.getInstance("DES/ECB/PKCS5Padding")
        cipher.init(Cipher.DECRYPT_MODE, desKey)
        val decoded = Base64.getDecoder().decode(enc.trim())
        return String(cipher.doFinal(decoded), StandardCharsets.UTF_8)
    }

    private fun unescape(s: String): String = s
        .replace("&quot;", "\"")
        .replace("&#039;", "'")
        .replace("&apos;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&amp;", "&")
        .trim()
}
