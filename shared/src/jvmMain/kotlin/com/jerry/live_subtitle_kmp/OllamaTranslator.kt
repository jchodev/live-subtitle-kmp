package com.jerry.live_subtitle_kmp

import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

class OllamaTranslator(private val baseUrl: String = "http://127.0.0.1:11434") : Translator {
    private val client = HttpClient.newBuilder()
        .version(HttpClient.Version.HTTP_1_1)
        .connectTimeout(Duration.ofSeconds(3))
        .build()

    override suspend fun models(): List<String> {
        val reply = send(request("/api/tags").GET().build())
        check(reply.statusCode() == 200) { "Ollama ${reply.statusCode()}" }
        return json(reply.body())["models"]!!.jsonArray
            .map { it.jsonObject["name"]!!.jsonPrimitive.content }
            .filterNot { "embed" in it }
            .sorted()
    }

    override suspend fun translate(text: String, target: ChineseVariant, model: String): String {
        var reply = chat(text, target, model, disableThinking = true)
        // Some models reject the "think" field altogether.
        if (reply.statusCode() == 400 && "think" in reply.body()) {
            reply = chat(text, target, model, disableThinking = false)
        }
        check(reply.statusCode() == 200) { "Ollama ${reply.statusCode()}: ${reply.body().take(200)}" }
        val content = json(reply.body())["message"]!!.jsonObject["content"]!!.jsonPrimitive.content
        return cleanTranslation(content)
    }

    private suspend fun chat(
        text: String,
        target: ChineseVariant,
        model: String,
        disableThinking: Boolean,
    ): HttpResponse<String> {
        val body = buildJsonObject {
            put("model", model)
            put("stream", false)
            put("keep_alive", "10m")
            if (disableThinking) put("think", false)
            putJsonObject("options") { put("temperature", 0) }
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
        return send(
            request("/api/chat")
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build(),
        )
    }

    private fun request(path: String) =
        HttpRequest.newBuilder(URI.create(baseUrl + path)).timeout(Duration.ofSeconds(60))

    private suspend fun send(request: HttpRequest): HttpResponse<String> =
        runInterruptible(Dispatchers.IO) { client.send(request, HttpResponse.BodyHandlers.ofString()) }

    private fun json(body: String): JsonObject = Json.parseToJsonElement(body).jsonObject
}
