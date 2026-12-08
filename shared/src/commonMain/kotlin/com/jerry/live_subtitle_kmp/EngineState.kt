package com.jerry.live_subtitle_kmp

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.coroutines.cancellation.CancellationException

/** Which engine and model translate, and what went wrong last. */
class EngineState(
    private val ollama: Translator,
    private val appleFm: Translator,
    private val nim: KeyedTranslator,
) {
    var engine by mutableStateOf(Engine.Ollama)
    var models by mutableStateOf(emptyList<String>())
        private set
    private val chosen = mutableStateMapOf<Engine, String>()
    var problem by mutableStateOf<String?>(null)
    var testResult by mutableStateOf<String?>(null)
        private set

    /** null = not checked yet or usable; otherwise why Apple FM cannot be used. */
    var appleFmProblem by mutableStateOf<String?>(null)
        private set

    var apiKey by mutableStateOf("")
        private set

    val model: String? get() = chosen[engine]

    val chosenModels: Map<Engine, String> get() = chosen.toMap()

    /** Applies saved or imported settings. Call [loadModels] afterwards to refresh the list. */
    fun restore(settings: AppSettings) {
        chosen.clear()
        chosen.putAll(settings.models)
        changeApiKey(settings.nimApiKey)
        engine = settings.engine
    }

    val translator: Translator get() = translatorFor(engine)

    private fun translatorFor(engine: Engine): Translator = when (engine) {
        Engine.Ollama -> ollama
        Engine.AppleFm -> appleFm
        Engine.Nim -> nim
    }

    fun choose(model: String) {
        chosen[engine] = model
        testResult = null
        problem = null
    }

    fun changeApiKey(key: String) {
        apiKey = key
        nim.apiKey = key
    }

    suspend fun checkAppleFm() {
        appleFmProblem = try {
            appleFm.models()
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.message ?: e.toString()
        }
    }

    suspend fun loadModels() {
        val requested = engine
        models = emptyList()
        problem = null
        testResult = null
        if (requested == Engine.Nim && apiKey.isBlank()) return
        try {
            val found = translatorFor(requested).models()
            if (engine != requested) return
            models = if (requested == Engine.Nim) recommendedFirst(found) else found
            if (chosen[requested] !in found) {
                // NIM lists over a hundred models: only preselect the recommended one, never guess.
                val fallback = if (requested == Engine.Nim) RECOMMENDED_NIM_MODEL.takeIf { it in found }
                else found.firstOrNull()
                if (fallback != null) chosen[requested] = fallback else chosen.remove(requested)
            }
            if (found.isEmpty()) problem = "搵唔到任何 model"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            problem = if (requested == Engine.Ollama) "連唔到 Ollama，開咗未？開咗就撳「重新整理」"
            else e.message ?: e.toString()
        }
    }

    /** Translates one sample sentence with the chosen model. */
    suspend fun test(target: ChineseVariant) {
        val name = model ?: return
        testResult = "測試緊…"
        testResult = try {
            "✅ What is your name? → " + translator.translate("What is your name?", target, name)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "❌ " + (e.message ?: e.toString())
        }
    }
}
