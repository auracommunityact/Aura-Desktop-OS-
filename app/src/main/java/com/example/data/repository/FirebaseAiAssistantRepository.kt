package com.example.data.repository

import android.util.Log
import com.example.domain.repository.AiAssistantMode
import com.example.domain.repository.AiAssistantRepository
import com.example.domain.repository.AiStreamResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "AuraAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val DEEP_THINK_TIMEOUT_MS = 55_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class FirebaseAiAssistantRepository : AiAssistantRepository {

    private val linuxSystemInstruction = content {
        text(
            "You are Aura AI Ops, a senior Ubuntu 24.04 LTS, XFCE4, TigerVNC, noVNC, " +
                "and secure Linux remote desktop systems architect inside Aura Desktop OS. " +
                "Give concise, accurate, copy-ready commands and security-conscious guidance."
        )
    }

    // Mode 1: Search-Grounded Ops — gemini-4-hydrogen with Google Search grounding + ThinkingLevel.LOW
    private val searchPrimaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            tools = listOf(Tool.googleSearch()),
            systemInstruction = linuxSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val searchFallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            tools = listOf(Tool.googleSearch()),
            systemInstruction = linuxSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
        )
    }

    // Mode 2: Deep Think Architect — gemini-4-carbon with ThinkingLevel.HIGH and NO maxOutputTokens
    private val deepThinkPrimaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-carbon",
            systemInstruction = linuxSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            }
        )
    }

    private val deepThinkFallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            systemInstruction = linuxSystemInstruction,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    override fun streamLinuxAssistance(
        prompt: String,
        mode: AiAssistantMode
    ): Flow<AiStreamResult> = flow {
        val primary = when (mode) {
            AiAssistantMode.SEARCH_GROUNDED -> searchPrimaryModel
            AiAssistantMode.DEEP_THINKING -> deepThinkPrimaryModel
        }
        val fallback = when (mode) {
            AiAssistantMode.SEARCH_GROUNDED -> searchFallbackModel
            AiAssistantMode.DEEP_THINKING -> deepThinkFallbackModel
        }
        val primaryTimeout = if (mode == AiAssistantMode.DEEP_THINKING) DEEP_THINK_TIMEOUT_MS else PRIMARY_TIMEOUT_MS

        val collectedSources = linkedMapOf<String, String>()
        val accumulated = StringBuilder()

        suspend fun streamFromModel(model: GenerativeModel) {
            accumulated.clear()
            collectedSources.clear()
            model.generateContentStream(prompt).collect { chunk ->
                val metadata = chunk.candidates.firstOrNull()?.groundingMetadata
                metadata?.groundingChunks?.forEach { gChunk ->
                    val web = gChunk.web
                    val uri = web?.uri
                    if (!uri.isNullOrBlank()) {
                        collectedSources[uri] = web.title?.takeIf { it.isNotBlank() } ?: uri
                    }
                }
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    emit(
                        AiStreamResult(
                            textDelta = delta,
                            accumulatedText = accumulated.toString(),
                            groundingSources = collectedSources.entries.map { it.value to it.key },
                            isComplete = false
                        )
                    )
                }
            }
        }

        try {
            withTimeout(primaryTimeout) { streamFromModel(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary AI model timed out; failing over", e)
            withTimeout(FALLBACK_TIMEOUT_MS) { streamFromModel(fallback) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary AI model hit transient error; failing over", e)
            withTimeout(FALLBACK_TIMEOUT_MS) { streamFromModel(fallback) }
        }

        emit(
            AiStreamResult(
                textDelta = null,
                accumulatedText = accumulated.toString(),
                groundingSources = collectedSources.entries.map { it.value to it.key },
                isComplete = true
            )
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }
}
