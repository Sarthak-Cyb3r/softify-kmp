package com.softify.data.artwork

/**
 * Pure URL classification & resolution helpers for Spotify CDN artwork.
 *
 * - `toThumbnailUrl` -> 300x300 (`ab67616d00001e02`, ~25-40 KB, ~4x faster for lists/bars)
 * - `toFullResUrl`   -> 640x640 (`ab67616d0000b273`, ~130-160 KB, crisp for hero/full player)
 */
object SpotifyArtworkUrls {
    private const val HASH_64 = "ab67616d00004851"
    private const val HASH_300 = "ab67616d00001e02"
    private const val HASH_640 = "ab67616d0000b273"

    fun isSpotifyCoverUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val lower = url.lowercase()
        return lower.startsWith("https://i.scdn.co/image/") ||
            lower.startsWith("https://mosaic.scdn.co/") ||
            lower.contains(".spotifycdn.com/image/")
    }

    /** Fast 300x300 variant for list rows, grid tiles, and mini-player bar. */
    fun toThumbnailUrl(url: String): String =
        if (isSpotifyCoverUrl(url)) {
            url.replace(HASH_640, HASH_300).replace(HASH_64, HASH_300)
        } else {
            url
        }

    /** High-res 640x640 variant for Hero banner and Full-Screen Player. */
    fun toFullResUrl(url: String): String =
        if (isSpotifyCoverUrl(url)) {
            url.replace(HASH_300, HASH_640).replace(HASH_64, HASH_640)
        } else {
            url
        }
}
