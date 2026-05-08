package uk.coko.forge.prompt.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

class GeminiApi(
    private val apiKey: String,
    private val model: String = "gemini-2.0-flash",
    private val client: OkHttpClient = OkHttpClient()
) : AiProvider {

    override suspend fun chat(messages: List<Message>): String = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("contents", JSONArray().apply {
                messages.forEach {
                    // Gemini usa "model" en vez de "assistant"
                    val role = if (it.role == "assistant") "model" else it.role
                    put(JSONObject()
                        .put("role", role)
                        .put("parts", JSONArray().put(JSONObject().put("text", it.content)))
                    )
                }
            })
        }.toString().toRequestBody("application/json".toMediaType())

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey")
            .post(body)
            .build()

        val response = client.newCall(request).execute()
        val raw = response.body?.string() ?: throw Exception("Empty response")
        if (!response.isSuccessful) throw Exception("Gemini ${response.code}: $raw")

        JSONObject(raw)
            .getJSONArray("candidates")
            .getJSONObject(0)
            .getJSONObject("content")
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")
    }
}
