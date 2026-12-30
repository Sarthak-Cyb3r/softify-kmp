package com.softify.data.updater

import com.softify.core.network.HttpClientFactory
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class ReleaseUpdate(
    val tag: String,
    val notes: String,
    val url: String,
)

class GitHubReleaseUpdater(
    private val http: HttpClient,
    private val repo: String = "Sarthak-Cyb3r/softify-kmp",
) {
    suspend fun checkLatest(): ReleaseUpdate? = runCatching {
        val raw = http.get("https://api.github.com/repos/$repo/releases?per_page=3").bodyAsText()
        val first = HttpClientFactory.json.parseToJsonElement(raw).jsonArray.firstOrNull()?.jsonObject
            ?: return@runCatching null
        ReleaseUpdate(
            tag = first["tag_name"]?.jsonPrimitive?.content ?: return@runCatching null,
            notes = first["body"]?.jsonPrimitive?.content.orEmpty(),
            url = first["html_url"]?.jsonPrimitive?.content.orEmpty(),
        )
    }.getOrNull()
}
