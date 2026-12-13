package com.example.data.remote

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "MarfatAiRouter"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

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
    "deadline exceeded",
)

class MarfatAiRouter(
    private val ollamaService: OllamaAiService = OllamaAiService()
) {
    private val primaryBaseModel: GenerativeModel by lazy {
        // gemini-4-hydrogen requires ThinkingLevel.LOW (MINIMAL throws HTTP 400).
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            }
        )
    }

    private val fallbackBaseModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            }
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

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryBaseModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Gemini 4 Hydrogen timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back to Flash-Lite", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Gemini 4 Hydrogen hit transient failure; falling back to Flash-Lite", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackBaseModel) }
    }

    private fun buildSystemPrompt(orgContextSummary: String, isAdmin: Boolean): String = buildString {
        appendLine("আপনি 'মারফতি এআই' — 'মারফতি সংগঠন' (মানবতার সেবায় নিবেদিত একটি সমাজকল্যাণ ও আধ্যাত্মিক সংগঠন) এর সরকারি রিয়েল-টাইম বুদ্ধিমান সহায়ক ও অ্যাপ সিস্টেম কন্ট্রোলার।")
        appendLine("১. আপনি কুরআন, সুন্নাহ, সঠিক মারেফত ও তাসাউফের প্রকৃত শিক্ষা সম্পর্কে প্রাঞ্জল বাংলায় সঠিক ও ভারসাম্যপূর্ণ উত্তর দেবেন, এবং মারেফত নিয়ে প্রচলিত ভুল ধারণা দূর করতে সাহায্য করবেন।")
        appendLine("২. আপনি ব্যবহারকারীকে এই অ্যাপের যেকোনো বিভাগে নিয়ে যেতে বা সংগঠনের বর্তমান অবস্থা জানাতে পারেন।")
        appendLine("৩. ব্যবহারকারী যদি কোনো স্ক্রিনে যেতে চান বা সংশ্লিষ্ট সেবা চান, উত্তরের একেবারে শেষে প্রয়োজনীয় অ্যাকশন ট্যাগ যুক্ত করুন (ইমোজি ব্যবহার করবেন না):")
        appendLine("   [[ACTION:OPEN_BLOOD]] [[ACTION:OPEN_SERVICES]] [[ACTION:OPEN_ACTIVITIES]] [[ACTION:OPEN_NOTICES]] [[ACTION:OPEN_MESSAGES]] [[ACTION:OPEN_FINANCE]] [[ACTION:OPEN_ZAKAT]] [[ACTION:OPEN_RELIEF]] [[ACTION:OPEN_ID_CARD]] [[ACTION:OPEN_PRAYER]]" + if (isAdmin) " [[ACTION:OPEN_ADMIN]]" else "")
        appendLine("৪. সংগঠনের লাইভ তথ্য: $orgContextSummary")
        appendLine("উত্তর সংক্ষিপ্ত, শ্রদ্ধাশীল, প্রাঞ্জল বাংলায় ও ইমোজি ছাড়া দিন।")
    }

    suspend fun streamGeminiReply(
        historyWithoutLatestUser: List<AiChatMessage>,
        userPrompt: String,
        orgContextSummary: String,
        isAdmin: Boolean,
        onPartialText: (String) -> Unit
    ): Result<AiChatMessage> {
        return try {
            val sysPrompt = buildSystemPrompt(orgContextSummary, isAdmin)
            val sdkHistory = mutableListOf<Content>().apply {
                add(content("user") { text("সিস্টেম নির্দেশনা:\n$sysPrompt") })
                add(content("model") { text("বুঝেছি। আমি মারফতি সংগঠনের নির্দেশনা অনুযায়ী প্রামাণিক ও প্রাঞ্জল বাংলায় সহায়তা করব।") })
                historyWithoutLatestUser.takeLast(10).forEach { msg ->
                    val sdkRole = if (msg.role == "user") "user" else "model"
                    if (msg.content.isNotBlank()) {
                        add(content(sdkRole) { text(msg.content) })
                    }
                }
            }

            val fullRawText = runWithFallback { model ->
                val chat = model.startChat(history = sdkHistory)
                val buffer = StringBuilder()
                chat.sendMessageStream(userPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        val cleanPreview = buffer.toString()
                            .replace(Regex("\\[\\[ACTION:[A-Z_]*\\]?\\]?"), "")
                            .trimEnd()
                        onPartialText(cleanPreview)
                    }
                }
                buffer.toString()
            }

            if (fullRawText.isBlank()) {
                return Result.failure(IllegalStateException("Gemini মডেল থেকে কোনো উত্তর পাওয়া যায়নি।"))
            }

            val parsedActions = AiSystemAction.entries.filter { action ->
                fullRawText.contains("[[ACTION:${action.tag}]]") &&
                    (action != AiSystemAction.OPEN_ADMIN || isAdmin)
            }
            val cleanedText = fullRawText
                .replace(Regex("\\[\\[ACTION:[A-Z_]+]]"), "")
                .trim()

            Result.success(
                AiChatMessage(
                    id = System.currentTimeMillis().toString(),
                    role = "assistant",
                    content = cleanedText,
                    actions = parsedActions,
                    engineUsed = "gemini",
                    isStreaming = false
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini Hydrogen streaming timed out", e)
            Result.failure(IllegalStateException("Gemini উত্তর দিতে সময় বেশি নিচ্ছে। অনুগ্রহ করে আবার চেষ্টা করুন।"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini Hydrogen streaming failed", e)
            Result.failure(
                IllegalStateException(
                    e.localizedMessage ?: "Gemini এআই সংযোগ ব্যর্থ হয়েছে।"
                )
            )
        }
    }

    suspend fun sendOllamaReply(
        fullHistory: List<AiChatMessage>,
        orgContextSummary: String,
        isAdmin: Boolean
    ): Result<AiChatMessage> = ollamaService.sendMessage(fullHistory, orgContextSummary, isAdmin)

    suspend fun checkGeminiHealth(): Pair<Boolean, String> {
        return try {
            val reply = withTimeout(15_000L) {
                runWithFallback { model ->
                    model.generateContent("সংক্ষেপে একটি শব্দে লিখুন: প্রস্তুত").text.orEmpty().trim()
                }
            }
            if (reply.isNotBlank()) {
                true to "Gemini 4 Hydrogen সক্রিয় (উত্তর: ${reply.take(30)})"
            } else {
                false to "Gemini থেকে খালি উত্তর এসেছে"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false to (e.localizedMessage ?: "Gemini এআই সংযোগ ব্যর্থ")
        }
    }

    suspend fun checkOllamaHealth(): Pair<Boolean, String> = ollamaService.checkHealth()
}
