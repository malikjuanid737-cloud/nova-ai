package com.example.network

import android.util.Log
import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

// --- Network Moshi Request/Response structures ---

data class ChatMessagePayload(val role: String, val content: String)
data class OpenAiRequest(val model: String, val messages: List<ChatMessagePayload>, val temperature: Float)

data class ContentPart(val text: String)
data class GeminiContent(val parts: List<ContentPart>, val role: String = "user")
data class GenerationConfig(val temperature: Float)
data class GeminiRequest(
    val contents: List<GeminiContent>,
    val systemInstruction: GeminiContent? = null,
    val generationConfig: GenerationConfig? = null
)

object AiClient {
    private const val TAG = "AiClient"

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    // Setup client with plenty of timeout as AI responses might take a minute
    private val client = OkHttpClient.Builder()
        .connectTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    /**
     * Call the Gemini API Model
     */
    suspend fun callGemini(
        apiKey: String,
        prompt: String,
        systemInstruction: String?,
        history: List<Pair<String, String>> = emptyList(), // Pair of (sender, text) where sender is "user" or "model"
        temperature: Float = 0.7f,
        modelName: String = "gemini-3.5-flash"
    ): String = withContext(Dispatchers.IO) {
        val actualKey = apiKey.ifBlank { BuildConfig.GEMINI_API_KEY }
        if (actualKey.isBlank() || actualKey == "MY_GEMINI_API_KEY") {
            return@withContext "Error: No Gemini API Key provided. Please add one in settings or AI Studio Secrets!"
        }

        // Build continuous conversation contents
        val contents = mutableListOf<GeminiContent>()
        
        // Add historical turns
        for ((sender, text) in history) {
            val role = if (sender == "user") "user" else "model"
            contents.add(GeminiContent(parts = listOf(ContentPart(text = text)), role = role))
        }
        
        // Add active prompt
        contents.add(GeminiContent(parts = listOf(ContentPart(text = prompt)), role = "user"))

        val reqSystem = systemInstruction?.let {
            GeminiContent(parts = listOf(ContentPart(text = it)))
        }

        val geminiReq = GeminiRequest(
            contents = contents,
            systemInstruction = reqSystem,
            generationConfig = GenerationConfig(temperature = temperature)
        )

        val adapter = moshi.adapter(GeminiRequest::class.java)
        val jsonPayload = adapter.toJson(geminiReq)

        val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=$actualKey"
        
        Log.d(TAG, "Calling Gemini API model $modelName")

        val request = Request.Builder()
            .url(url)
            .post(jsonPayload.toRequestBody(jsonMediaType))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string()
                if (!response.isSuccessful || bodyStr == null) {
                    val code = response.code
                    Log.e(TAG, "Gemini API error code: $code body: $bodyStr")
                    return@withContext "API Error (Code $code): ${parseErrorMessage(bodyStr)}"
                }

                // Parse response candidate
                parseGeminiResponse(bodyStr)
            }
        } catch (e: IOException) {
            Log.e(TAG, "Network failure calling Gemini", e)
            "Connection Error: ${e.message}. Check your internet connection."
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error in Gemini client", e)
            "Error: ${e.localizedMessage}"
        }
    }

    /**
     * Call the OpenAI API Model
     */
    suspend fun callOpenAi(
        apiKey: String,
        prompt: String,
        systemInstruction: String?,
        history: List<Pair<String, String>> = emptyList(),
        temperature: Float = 0.7f,
        modelName: String = "gpt-4o-mini"
    ): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext "Error: OpenAI API Key is missing. Please enter your API Key in Settings!"
        }

        val messages = mutableListOf<ChatMessagePayload>()

        // Add system message if configured
        if (!systemInstruction.isNullOrBlank()) {
            messages.add(ChatMessagePayload(role = "system", content = systemInstruction))
        }

        // Add historical turns
        for ((sender, text) in history) {
            val role = if (sender == "user") "user" else "assistant"
            messages.add(ChatMessagePayload(role = role, content = text))
        }

        // Add user prompt
        messages.add(ChatMessagePayload(role = "user", content = prompt))

        val openAiReq = OpenAiRequest(
            model = modelName,
            messages = messages,
            temperature = temperature
        )

        val adapter = moshi.adapter(OpenAiRequest::class.java)
        val jsonPayload = adapter.toJson(openAiReq)

        Log.d(TAG, "Calling OpenAI API model $modelName")

        val request = Request.Builder()
            .url("https://api.openai.com/v1/chat/completions")
            .header("Authorization", "Bearer $apiKey")
            .post(jsonPayload.toRequestBody(jsonMediaType))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string()
                if (!response.isSuccessful || bodyStr == null) {
                    val code = response.code
                    Log.e(TAG, "OpenAI API error code: $code body: $bodyStr")
                    return@withContext "API Error (Code $code): ${parseErrorMessage(bodyStr)}"
                }

                parseOpenAiResponse(bodyStr)
            }
        } catch (e: IOException) {
            Log.e(TAG, "Network failure calling OpenAI", e)
            "Connection Error: ${e.message}. Check your internet connection."
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error in OpenAI client", e)
            "Error: ${e.localizedMessage}"
        }
    }

    private fun parseGeminiResponse(json: String): String {
        return try {
            val mapAdapter = moshi.adapter(Map::class.java)
            val root = mapAdapter.fromJson(json) as? Map<*, *>
            val candidates = root?.get("candidates") as? List<*>
            val candidate = candidates?.firstOrNull() as? Map<*, *>
            val content = candidate?.get("content") as? Map<*, *>
            val parts = content?.get("parts") as? List<*>
            val part = parts?.firstOrNull() as? Map<*, *>
            part?.get("text") as? String ?: "No text reply from Gemini."
        } catch (e: Exception) {
            Log.e(TAG, "Failed parsing Gemini response", e)
            "Format parsing error. Raw response:\n$json"
        }
    }

    private fun parseOpenAiResponse(json: String): String {
        return try {
            val mapAdapter = moshi.adapter(Map::class.java)
            val root = mapAdapter.fromJson(json) as? Map<*, *>
            val choices = root?.get("choices") as? List<*>
            val choice = choices?.firstOrNull() as? Map<*, *>
            val message = choice?.get("message") as? Map<*, *>
            message?.get("content") as? String ?: "No content reply from OpenAI."
        } catch (e: Exception) {
            Log.e(TAG, "Failed parsing OpenAI response", e)
            "Format parsing error. Raw response:\n$json"
        }
    }

    private fun parseErrorMessage(json: String?): String {
        if (json.isNullOrBlank()) return "Empty network response"
        return try {
            val mapAdapter = moshi.adapter(Map::class.java)
            val root = mapAdapter.fromJson(json) as? Map<*, *>
            val error = root?.get("error") as? Map<*, *>
            error?.get("message") as? String ?: json
        } catch (e: Exception) {
            json
        }
    }
}
