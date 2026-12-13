package com.example.data.remote

import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class AiChatMessage(
    val id: String,
    val role: String, // "user" or "assistant"
    val content: String,
    val actions: List<AiSystemAction> = emptyList(),
    val engineUsed: String = "gemini", // "gemini" or "ollama"
    val isStreaming: Boolean = false
)

enum class AiSystemAction(val tag: String, val labelBn: String) {
    OPEN_BLOOD("OPEN_BLOOD", "রক্তদান বিভাগে যান"),
    OPEN_SERVICES("OPEN_SERVICES", "সেবা তালিকায় যান"),
    OPEN_ACTIVITIES("OPEN_ACTIVITIES", "কার্যক্রম দেখুন"),
    OPEN_NOTICES("OPEN_NOTICES", "নোটিশ বোর্ড খুলুন"),
    OPEN_MESSAGES("OPEN_MESSAGES", "মেসেজ ও কল খুলুন"),
    OPEN_FINANCE("OPEN_FINANCE", "আর্থিক হিসাব দেখুন"),
    OPEN_ZAKAT("OPEN_ZAKAT", "জাকাত ক্যালকুলেটর খুলুন"),
    OPEN_RELIEF("OPEN_RELIEF", "ত্রাণ যাচাই ট্র্যাকার খুলুন"),
    OPEN_ID_CARD("OPEN_ID_CARD", "ডিজিটাল আইডি ও স্বেচ্ছাসেবক"),
    OPEN_PRAYER("OPEN_PRAYER", "নামাজের সময় ও হাদিস"),
    OPEN_ADMIN("OPEN_ADMIN", "অ্যাডমিন প্যানেল খুলুন")
}

class OllamaAiService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    suspend fun checkHealth(): Pair<Boolean, String> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.OLLAMA_API_KEY.trim()
        if (apiKey.isEmpty() || apiKey.startsWith("MY_")) {
            return@withContext false to "OLLAMA_API_KEY কনফিগার করা হয়নি (AI Studio Secrets প্যানেলে যুক্ত করুন)"
        }
        val baseUrl = BuildConfig.OLLAMA_BASE_URL.trimEnd('/')
        try {
            val req = Request.Builder()
                .url("$baseUrl/models")
                .addHeader("Authorization", "Bearer $apiKey")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    true to "Ollama API সক্রিয় ও মডেল (${BuildConfig.OLLAMA_MODEL}) সংযোগযোগ্য"
                } else {
                    false to "Ollama সার্ভার ত্রুটি (HTTP ${resp.code})"
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false to "Ollama সংযোগ ব্যর্থ: ${e.localizedMessage ?: "নেটওয়ার্ক সমস্যা"}"
        }
    }

    suspend fun sendMessage(
        history: List<AiChatMessage>,
        orgContextSummary: String,
        isAdmin: Boolean
    ): Result<AiChatMessage> = withContext(Dispatchers.IO) {
        try {
            val apiKey = BuildConfig.OLLAMA_API_KEY.trim()
            if (apiKey.isEmpty() || apiKey.startsWith("MY_")) {
                return@withContext Result.failure(
                    IllegalStateException("দৈনিক Gemini সীমা শেষ হয়েছে এবং Ollama API Key সেট করা নেই। AI Studio Secrets প্যানেলে OLLAMA_API_KEY যুক্ত করুন।")
                )
            }

            val baseUrl = BuildConfig.OLLAMA_BASE_URL.trimEnd('/')
            val endpoint = "$baseUrl/chat/completions"

            val systemPrompt = buildString {
                appendLine("আপনি 'মারফতি এআই' — 'মারফতি সংগঠন' (মানবতার সেবায় নিবেদিত একটি সমাজকল্যাণ ও আধ্যাত্মিক সংগঠন) এর সরকারি বুদ্ধিমান সহায়ক ও অ্যাপ সিস্টেম কন্ট্রোলার।")
                appendLine("১. আপনি কুরআন, সুন্নাহ, সঠিক মারেফত ও তাসাউফের প্রকৃত শিক্ষা সম্পর্কে প্রাঞ্জল বাংলায় সঠিক ও ভারসাম্যপূর্ণ উত্তর দেবেন, এবং মারেফত নিয়ে প্রচলিত ভুল ধারণা দূর করতে সাহায্য করবেন।")
                appendLine("২. আপনি ব্যবহারকারীকে এই অ্যাপের যেকোনো বিভাগে নিয়ে যেতে বা সংগঠনের বর্তমান অবস্থা জানাতে পারেন।")
                appendLine("৩. ব্যবহারকারী যদি কোনো স্ক্রিনে যেতে চান বা সংশ্লিষ্ট সেবা চান, উত্তরের শেষে প্রয়োজনীয় অ্যাকশন ট্যাগ যুক্ত করুন (ইমোজি ব্যবহার করবেন না):")
                appendLine("   [[ACTION:OPEN_BLOOD]] [[ACTION:OPEN_SERVICES]] [[ACTION:OPEN_ACTIVITIES]] [[ACTION:OPEN_NOTICES]] [[ACTION:OPEN_MESSAGES]] [[ACTION:OPEN_FINANCE]] [[ACTION:OPEN_ZAKAT]] [[ACTION:OPEN_RELIEF]] [[ACTION:OPEN_ID_CARD]] [[ACTION:OPEN_PRAYER]]" + if (isAdmin) " [[ACTION:OPEN_ADMIN]]" else "")
                appendLine("৪. সংগঠনের লাইভ তথ্য: $orgContextSummary")
                appendLine("উত্তর সংক্ষিপ্ত, শ্রদ্ধাশীল, প্রাঞ্জল বাংলায় ও ইমোজি ছাড়া দিন।")
            }

            val messagesArray = JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                history.takeLast(10).forEach { msg ->
                    put(JSONObject().apply {
                        put("role", msg.role)
                        put("content", msg.content)
                    })
                }
            }

            val payload = JSONObject().apply {
                put("model", BuildConfig.OLLAMA_MODEL)
                put("messages", messagesArray)
                put("temperature", 0.6)
                put("stream", false)
            }

            val requestBody = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(endpoint)
                .addHeader("Authorization", "Bearer $apiKey")
                .addHeader("Content-Type", "application/json")
                .post(requestBody)
                .build()

            client.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Ollama এআই সার্ভার ত্রুটি (HTTP ${response.code})")
                    )
                }
                val json = JSONObject(rawBody)
                val choices = json.optJSONArray("choices")
                val rawContent = choices?.optJSONObject(0)
                    ?.optJSONObject("message")
                    ?.optString("content")
                    ?.trim()
                    .orEmpty()

                if (rawContent.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Ollama এআই থেকে কোনো উত্তর পাওয়া যায়নি।"))
                }

                val parsedActions = AiSystemAction.entries.filter { action ->
                    rawContent.contains("[[ACTION:${action.tag}]]") &&
                        (action != AiSystemAction.OPEN_ADMIN || isAdmin)
                }
                val cleanedText = rawContent
                    .replace(Regex("\\[\\[ACTION:[A-Z_]+]]"), "")
                    .trim()

                Result.success(
                    AiChatMessage(
                        id = System.currentTimeMillis().toString(),
                        role = "assistant",
                        content = cleanedText,
                        actions = parsedActions,
                        engineUsed = "ollama",
                        isStreaming = false
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException("Ollama সংযোগ ব্যর্থ হয়েছে: ${e.localizedMessage ?: "নেটওয়ার্ক সমস্যা"}")
            )
        }
    }
}
