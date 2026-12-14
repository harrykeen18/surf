package com.harrykeen.surf

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.io.File

/**
 * The forecast is static JSON rebuilt about every six hours by surfcast's
 * scheduled job and served by GitHub Pages: an index of every spot, and one
 * small file per spot. The tool fetches the index and the spots on its board;
 * nothing about the user is sent (the spot ids it asks for are the only hint).
 */
const val FEED_BASE = "https://harrykeen18.github.io/surfcast-feed/"

internal val feedJson = Json { ignoreUnknownKeys = true }

internal fun parseFeed(text: String): Feed = feedJson.decodeFromString(Feed.serializer(), text)

internal fun parseSpotFile(text: String): SpotFile = feedJson.decodeFromString(SpotFile.serializer(), text)

internal fun parseIndex(text: String): SpotIndex {
    val file = feedJson.decodeFromString(SpotIndexFile.serializer(), text)
    val at = file.fields.withIndex().associate { (i, f) -> f to i }
    fun col(name: String, fallback: Int) = at[name] ?: fallback
    val id = col("id", 0); val name = col("name", 1); val region = col("region", 2); val country = col("country", 3)
    val lat = col("lat", 4); val lon = col("lon", 5); val tuned = col("tuned", 6)
    val spots = file.spots.mapNotNull { row ->
        runCatching {
            IndexSpot(
                id = row[id].jsonPrimitive.content,
                name = row[name].jsonPrimitive.content,
                region = row[region].jsonPrimitive.content,
                country = row[country].jsonPrimitive.content,
                latitude = row[lat].jsonPrimitive.doubleOrNull ?: return@mapNotNull null,
                longitude = row[lon].jsonPrimitive.doubleOrNull ?: return@mapNotNull null,
                tuned = row.getOrNull(tuned)?.jsonPrimitive?.let { it.intOrNull?.let { n -> n != 0 } ?: it.booleanOrNull } ?: false,
            )
        }.getOrNull()
    }
    return SpotIndex(file, spots)
}

internal class FeedRepository(private val dir: File) {

    private val indexFile = File(dir, "index.json")
    private val spotDir = File(dir, "s")

    private val client = HttpClient(OkHttp) {
        install(HttpTimeout) {
            requestTimeoutMillis = 20_000
            connectTimeoutMillis = 10_000
        }
    }

    /** The last index downloaded, if any (works offline). */
    fun cachedIndex(): SpotIndex? = runCatching { parseIndex(indexFile.readText()) }.getOrNull()

    /** The last forecast downloaded for a spot, if any. */
    fun cachedSpot(id: String): SpotFile? = runCatching { parseSpotFile(spotFile(id).readText()) }.getOrNull()

    suspend fun fetchIndex(): SpotIndex {
        val text = get("index.json")
        val index = parseIndex(text) // validate before replacing the cache
        keep(indexFile, text)
        return index
    }

    suspend fun fetchSpot(id: String): SpotFile {
        val text = get("s/$id.json")
        val spot = parseSpotFile(text)
        keep(spotFile(id), text)
        return spot
    }

    /** Spots no longer on the board don't need their forecast kept. */
    fun forgetExcept(ids: Collection<String>) {
        val keep = ids.map { "$it.json" }.toSet()
        spotDir.listFiles()?.filter { it.name !in keep }?.forEach { it.delete() }
    }

    private fun spotFile(id: String) = File(spotDir, "$id.json")

    private suspend fun get(path: String): String {
        val response = client.get(FEED_BASE + path)
        if (!response.status.isSuccess()) error("HTTP ${response.status.value}")
        return response.bodyAsText()
    }

    private fun keep(file: File, text: String) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(file)) {
            file.writeText(text)
            tmp.delete()
        }
    }
}
