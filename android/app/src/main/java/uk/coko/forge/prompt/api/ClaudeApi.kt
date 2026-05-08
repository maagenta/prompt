package uk.coko.forge.prompt.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class ClaudeApi(
    private val apiKey: String,
    private val model: String = "claude-opus-4-7",
    private val client: OkHttpClient = OkHttpClient()
) : AiProvider {

    override suspend fun chat(messages: List<Message>): String = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("model", model)
            put("max_tokens", 4096)
            put("messages", JSONArray().apply {
                messages.forEach { put(JSONObject().put("role", it.role).put("content", it.content)) }
            })
        }.toString().toRequestBody("application/json".toMediaType())

        val request = Request.Builder()
            .url("https://api.anthropic.com/v1/messages")
            .header("x-api-key", apiKey)
            .header("anthropic-version", "2023-06-01")
            .post(body)
            .build()

        val response = client.newCall(request).execute()
        val raw = response.body?.string() ?: throw Exception("Empty response")
        if (!response.isSuccessful) throw Exception("Claude ${response.code}: $raw")

        JSONObject(raw)
            .getJSONArray("content")
            .getJSONObject(0)
            .getString("text")
    }
}
