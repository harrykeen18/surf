package com.harrykeen.surf

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import java.io.File

/**
 * The forecast is one static JSON file, rebuilt about every six hours by
 * surfcast's scheduled job and served by GitHub Pages. It is the only network
 * request the tool makes; nothing about the user is sent.
 */
const val FEED_URL = "https://harrykeen18.github.io/surfcast-feed/feed.json"

internal val feedJson = Json { ignoreUnknownKeys = true }

internal fun parseFeed(text: String): Feed = feedJson.decodeFromString(Feed.serializer(), text)

internal class FeedRepository(private val dir: File) {

    private val cache = File(dir, "feed.json")

    private val client = HttpClient(OkHttp) {
        install(HttpTimeout) {
            requestTimeoutMillis = 20_000
            connectTimeoutMillis = 10_000
        }
    }

    /** The last feed downloaded, if any (works offline). */
    fun cached(): Feed? = runCatching { parseFeed(cache.readText()) }.getOrNull()

    /** Downloads the feed, keeps a copy for offline use, and returns it. */
    suspend fun fetch(): Feed {
        val response = client.get(FEED_URL)
        if (!response.status.isSuccess()) error("HTTP ${response.status.value}")
        val text = response.bodyAsText()
        val feed = parseFeed(text) // validate before replacing the cache
        dir.mkdirs()
        val tmp = File(dir, "feed.json.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(cache)) {
            cache.writeText(text)
            tmp.delete()
        }
        return feed
    }
}
