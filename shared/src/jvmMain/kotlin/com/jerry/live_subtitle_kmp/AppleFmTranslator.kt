package com.jerry.live_subtitle_kmp

import java.io.BufferedReader
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

private const val TIMEOUT_SECONDS = 60L

/** Apple's on-device model, through the Swift `fm-helper`, which stays running between sentences. */
class AppleFmTranslator : Translator {
    private val mutex = Mutex()
    private var process: Process? = null
    private var reader: BufferedReader? = null

    /** There is only one model. Throws with the reason when this Mac cannot use it. */
    override suspend fun models(): List<String> = withContext(Dispatchers.IO) {
        val probe = start("--check")
        val answer = probe.inputStream.bufferedReader().readText().trim()
        probe.waitFor()
        check(answer == "available") { answer.removePrefix("unavailable ").ifEmpty { "fm-helper failed" } }
        listOf("Apple 內置 model")
    }

    // Blocking reads finish even if the caller is cancelled, so replies never get out of step.
    override suspend fun translate(text: String, target: ChineseVariant, model: String): String =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val running = process?.takeIf { it.isAlive } ?: start().also {
                    process = it
                    reader = it.inputStream.bufferedReader()
                }
                val request = buildJsonObject {
                    put("instructions", translationPrompt(target))
                    put("text", text)
                }
                running.outputStream.write("$request\n".toByteArray())
                running.outputStream.flush()

                val watchdog = CompletableFuture.runAsync(
                    { running.destroy() },
                    CompletableFuture.delayedExecutor(TIMEOUT_SECONDS, TimeUnit.SECONDS),
                )
                val line = reader!!.readLine()
                watchdog.cancel(false)
                checkNotNull(line) { "Apple FM 冇回應" }

                val reply = Json.parseToJsonElement(line).jsonObject
                reply["error"]?.let { error("Apple FM: ${it.jsonPrimitive.content}") }
                cleanTranslation(reply.getValue("content").jsonPrimitive.content)
            }
        }

    // stderr is thrown away: nobody reads it, and a full pipe would freeze the helper.
    private fun start(vararg arguments: String): Process =
        ProcessBuilder(listOf(helperPath()) + arguments).redirectError(ProcessBuilder.Redirect.DISCARD).start()

    private fun helperPath(): String =
        checkNotNull(bundledHelper("fm-helper")) { "搵唔到 fm-helper，請用 scripts/run.sh 開 app" }.absolutePath
}
