package com.jerry.live_subtitle_kmp

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** NVIDIA NIM (build.nvidia.com). The English text leaves this Mac. */
class NimTranslator(private val baseUrl: String = "https://integrate.api.nvidia.com/v1") : KeyedTranslator {
    @Volatile
    override var apiKey: String = ""

    private val client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()

    override suspend fun models(): List<String> {
        val body = send(request("/models").GET().build())
        return Json.parseToJsonElement(body).jsonObject.getValue("data").jsonArray
            .map { it.jsonObject.getValue("id").jsonPrimitive.content }
            .filterNot { "embed" in it || "rerank" in it }
            .sorted()
    }

    override suspend fun translate(text: String, target: ChineseVariant, model: String): String {
        val payload = buildJsonObject {
            put("model", model)
            put("temperature", 0)
            put("max_tokens", 1024)
            put("stream", false)
            putJsonArray("messages") {
                addJsonObject {
                    put("role", "system")
                    put("content", systemMessage(model, target))
                }
                addJsonObject {
                    put("role", "user")
                    put("content", text)
                }
            }
        }
        val body = send(
            request("/chat/completions")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build(),
        )
        val content = Json.parseToJsonElement(body).jsonObject.getValue("choices").jsonArray.first()
            .jsonObject.getValue("message").jsonObject["content"]?.jsonPrimitive?.contentOrNull
        val result = cleanTranslation(content.orEmpty())
        check(result.isNotEmpty()) { "呢個 model 冇俾答案，試另一個" }
        return result
    }

    private fun request(path: String): HttpRequest.Builder {
        check(apiKey.isNotBlank()) { "請先入 NVIDIA API key" }
        return HttpRequest.newBuilder(URI.create(baseUrl + path))
            .timeout(Duration.ofSeconds(60))
            .header("Authorization", "Bearer ${apiKey.trim()}")
            .header("Accept", "application/json")
    }

    private suspend fun send(request: HttpRequest): String {
        val reply = runInterruptible(Dispatchers.IO) { client.send(request, HttpResponse.BodyHandlers.ofString()) }
        when (reply.statusCode()) {
            200 -> return reply.body()
            429 -> throw RateLimitedException()
            401 -> error("API key 唔啱 (401)")
            403, 404 -> error("你個帳戶用唔到呢個 model (${reply.statusCode()})，試另一個")
            else -> error("NVIDIA ${reply.statusCode()}: ${reply.body().take(200)}")
        }
    }
}
