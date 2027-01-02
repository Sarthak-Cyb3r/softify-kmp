package com.softify.data.autoeq

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLEncoder
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.math.abs
import kotlin.math.log2

data class AutoEqEntry(val name: String, val path: String)

/**
 * Live 5,000+ headphone EQ database backed by `jaakkopasanen/AutoEq` with 7-day local cache.
 */
class AutoEqService(
    private val http: HttpClient,
    private val cacheFile: File = File(System.getProperty("user.home"), ".softify-kmp/autoeq_index.md"),
) {
    private val isoBands = listOf(31.5, 63.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0)
    @Volatile private var entries: List<AutoEqEntry> = emptyList()

    suspend fun search(query: String, limit: Int = 20): List<AutoEqEntry> {
        val list = loadIndex()
        val q = query.trim().lowercase()
        if (q.isEmpty()) return list.take(limit)
        return list.filter { it.name.lowercase().contains(q) }.take(limit)
    }

    suspend fun fetchProfile(entry: AutoEqEntry): List<Float>? = runCatching {
        val segments = entry.path.split('/')
        if (segments.isEmpty() || segments.any { it.isBlank() || it == "." || it == ".." || it.contains('\\') || it.any { ch -> ch.code < 0x20 } }) {
            return@runCatching null
        }
        val encoded = segments.joinToString("/") {
            URLEncoder.encode(it, "UTF-8").replace("+", "%20")
        }
        val modelName = URLEncoder.encode(entry.name, "UTF-8").replace("+", "%20")
        val url = "https://raw.githubusercontent.com/jaakkopasanen/AutoEq/master/results/$encoded/$modelName%20ParametricEQ.txt"
        val txt = http.get(url).bodyAsText()
        parseParametricEqTo10Band(txt)
    }.getOrNull()

    fun parseParametricEqTo10Band(text: String): List<Float> {
        val filters = mutableListOf<Pair<Double, Double>>()
        val re = Regex("""Fc\s+([\d.]+)\s*Hz\s+Gain\s+([+-]?[\d.]+)\s*dB""", RegexOption.IGNORE_CASE)
        for (m in re.findAll(text)) {
            val fc = m.groupValues[1].toDoubleOrNull() ?: continue
            val gain = m.groupValues[2].toDoubleOrNull() ?: continue
            filters.add(fc to gain)
        }
        return isoBands.map { target ->
            var sum = 0.0
            for ((fc, gain) in filters) {
                val distOct = abs(log2(target / fc))
                if (distOct < 1.5) {
                    val weight = (1.0 - distOct / 1.5).coerceIn(0.0, 1.0)
                    sum += gain * weight * weight
                }
            }
            sum.toFloat().coerceIn(-12f, 12f)
        }
    }

    private suspend fun loadIndex(): List<AutoEqEntry> {
        entries.takeIf { it.isNotEmpty() }?.let { return it }
        val sevenDaysMs = 7L * 24L * 3600_000L
        val md = withContext(Dispatchers.IO) {
            if (cacheFile.exists() && System.currentTimeMillis() - cacheFile.lastModified() < sevenDaysMs) {
                cacheFile.readText()
            } else {
                null
            }
        } ?: runCatching {
            val raw = http.get("https://raw.githubusercontent.com/jaakkopasanen/AutoEq/master/results/INDEX.md").bodyAsText()
            withContext(Dispatchers.IO) {
                cacheFile.parentFile?.mkdirs()
                val tmp = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
                tmp.writeText(raw)
                Files.move(tmp.toPath(), cacheFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            }
            raw
        }.getOrElse {
            withContext(Dispatchers.IO) { if (cacheFile.exists()) cacheFile.readText() else "" }
        }
        val linkRe = Regex("""\[([^]]+)]\(\./([^)]+)\)""")
        val parsed = linkRe.findAll(md).map { AutoEqEntry(it.groupValues[1].trim(), it.groupValues[2].trim()) }.toList()
        entries = parsed
        return parsed
    }
}
