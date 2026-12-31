package cz.jaro.dpmcb.data

import cz.jaro.dpmcb.data.helperclasses.fromJson
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.onDownload
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.serialization.json.Json

class DataDownloadManager : AutoCloseable {
    private val client = HttpClient {
        install(HttpTimeout) {
            requestTimeoutMillis = 60_000
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 30_000
        }
    }
    private val url = "https://api.dpmcb.rblaha.cz"

    private suspend inline fun getObject(
        path: String,
        crossinline progress: (Float?) -> Unit,
    ): HttpResponse {
        val response = client.get("$url/$path") {
            header(HttpHeaders.AcceptEncoding, "identity")

            onDownload { bytesDownloaded, contentLength ->
                println("Downloaded: $bytesDownloaded / $contentLength")
                progress(contentLength?.let { bytesDownloaded.toFloat() / it })
            }
        }

        println("HTTP version: ${response.version}")
        println("Status: ${response.status}")
        println("Content-Length: ${response.headers[HttpHeaders.ContentLength]}")
        println("Content-Encoding: ${response.headers[HttpHeaders.ContentEncoding]}")
        println("Transfer-Encoding: ${response.headers[HttpHeaders.TransferEncoding]}")
        return response
    }

    private val json = Json { ignoreUnknownKeys = true }

    private suspend inline fun <reified T> getJSON(
        path: String,
        crossinline progress: (Float?) -> Unit = {},
    ) = getObject(path, progress).bodyAsText().fromJson<T>(json)

    suspend fun getVersions() = getJSON<Versions>("versions")
    suspend fun getSequences(progress: (Float?) -> Unit) = getJSON<VersionedSequences>("sequences", progress)
    suspend fun getPlatforms(progress: (Float?) -> Unit) = getJSON<VersionedPlatforms>("platforms", progress)
    suspend fun getData(progress: (Float?) -> Unit) = getJSON<VersionedData>("data", progress)
    suspend fun getSchema(progress: (Float?) -> Unit) = getObject("schema.svg", progress)

    override fun close() = client.close()
}