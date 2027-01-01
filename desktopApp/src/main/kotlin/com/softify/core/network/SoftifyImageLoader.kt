package com.softify.core.network

import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import io.ktor.client.HttpClient
import okio.Path.Companion.toOkioPath
import java.io.File

/**
 * Dedicated Coil3 image pipeline with persistent disk cache (256 MB) and memory cache (64 MB)
 * backed by the app's shared Ktor CIO connection pool.
 */
object SoftifyImageLoader {
    private const val DISK_CACHE_BYTES = 256L * 1024L * 1024L
    private const val MEMORY_CACHE_BYTES = 64L * 1024L * 1024L

    fun install(
        http: HttpClient,
        cacheDir: File = File(System.getProperty("user.home"), ".softify-kmp/image-cache"),
    ) {
        cacheDir.mkdirs()
        SingletonImageLoader.setSafe { context ->
            ImageLoader.Builder(context)
                .components {
                    add(KtorNetworkFetcherFactory(httpClient = { http }))
                }
                .memoryCache {
                    MemoryCache.Builder()
                        .maxSizeBytes(MEMORY_CACHE_BYTES)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(cacheDir.toOkioPath())
                        .maxSizeBytes(DISK_CACHE_BYTES)
                        .build()
                }
                .crossfade(100)
                .build()
        }
    }
}
