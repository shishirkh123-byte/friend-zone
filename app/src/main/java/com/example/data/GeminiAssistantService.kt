package com.example.data

import android.util.Log
import com.example.model.AppLanguage
import com.example.model.ChatMessage
import com.example.model.SmartReplySuggestions
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class GeminiAssistantService {

    companion object {
        private const val TAG = "GeminiAssistantService"
        private const val MODEL_NAME = "gemini-3.5-flash-lite"
        private const val INFERENCE_TIMEOUT_MS = 30_000L
    }

    private val suggestionsSchema = Schema.obj(
        properties = mapOf(
            "topicHint" to Schema.string(
                description = "A very short 3-6 word summary of what the conversation is about right now"
            ),
            "words" to Schema.array(
                items = Schema.string(),
                description = "4 to 5 ultra-short 1-2 word quick reaction phrases or words matching the chat language/tone (e.g., Banglish, Bengali, or English)"
            ),
            "replies" to Schema.array(
                items = Schema.string(),
                description = "3 to 4 natural short reply sentences (4-10 words each) tailored to the latest messages"
            )
        )
    )

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = suggestionsSchema
                temperature = 0.7f
            }
        )
    }

    suspend fun generateSuggestions(
        recentMessages: List<ChatMessage>,
        peerOrRoomTitle: String,
        activeMediaTitle: String?,
        preferredLanguage: AppLanguage
    ): Result<SmartReplySuggestions> {
        return try {
            val contextWindow = recentMessages
                .filter { it.text.isNotBlank() }
                .takeLast(14)

            val langHint = if (preferredLanguage == AppLanguage.BN) {
                "Prefer natural Bengali or conversational Banglish (Romanized Bengali) if the messages use Banglish/Bengali; otherwise match the language used in the chat."
            } else {
                "Match the exact language and vibe used in the recent messages (English, Banglish, or Bengali)."
            }

            val historyText = if (contextWindow.isEmpty()) {
                "(No messages yet. Context: starting a conversation with $peerOrRoomTitle.)"
            } else {
                contextWindow.joinToString("\n") { msg ->
                    val role = if (msg.isMine) "Me" else "@${msg.senderHandle}"
                    val body = if (msg.type == "photo") "[Shared a photo: ${msg.text}]" else msg.text
                    "$role: $body"
                }
            }

            val mediaLine = activeMediaTitle?.takeIf { it.isNotBlank() }?.let {
                "\nCurrently playing together: \"$it\""
            }.orEmpty()

            val prompt = """
                You are an assistant inside a private real-time chat & co-listening app called PingHandle.
                Analyze what the speakers are talking about right now and generate quick contextual reply words and short natural sentences for "Me" to tap and use immediately.
                $langHint
                Chat/Room: $peerOrRoomTitle$mediaLine

                Recent conversation:
                $historyText

                Rules:
                - "topicHint": short 3-6 word summary of the current vibe/topic.
                - "words": 4-5 ultra-short 1-2 word taps (e.g. "Sotti?", "Shundor!", "Cholo", "Wait koro", "Same here").
                - "replies": 3-4 short natural conversational sentences (max 10 words each) directly continuing the topic.
                - Never include speaker prefixes like "Me:". Keep them warm, natural, and directly usable.
            """.trimIndent()

            val response = withTimeout(INFERENCE_TIMEOUT_MS) {
                model.generateContent(prompt)
            }
            val rawJson = response.text?.takeIf { it.isNotBlank() }
                ?: return Result.failure(IllegalStateException("Gemini returned an empty response."))

            val json = JSONObject(rawJson)
            val topicHint = json.optString("topicHint", "").trim()
                .ifBlank { peerOrRoomTitle }
                .take(80)

            val wordsArray = json.optJSONArray("words")
            val words = buildList {
                if (wordsArray != null) {
                    for (i in 0 until wordsArray.length()) {
                        val item = wordsArray.optString(i, "").trim().take(36)
                        if (item.isNotEmpty()) add(item)
                    }
                }
            }.distinct().take(5)

            val repliesArray = json.optJSONArray("replies")
            val replies = buildList {
                if (repliesArray != null) {
                    for (i in 0 until repliesArray.length()) {
                        val item = repliesArray.optString(i, "").trim().take(110)
                        if (item.isNotEmpty()) add(item)
                    }
                }
            }.distinct().take(4)

            if (words.isEmpty() && replies.isEmpty()) {
                return Result.failure(IllegalStateException("No suggestions returned by Gemini."))
            }

            Result.success(
                SmartReplySuggestions(
                    topicHint = topicHint,
                    words = words,
                    replies = replies
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini smart-reply generation timed out", e)
            Result.failure(IllegalStateException("AI suggestion timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini smart-reply generation failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Failed to reach Gemini AI."))
        }
    }
}
