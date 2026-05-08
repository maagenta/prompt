package uk.coko.forge.prompt.api

data class Message(
    val role: String,   // "user" | "assistant"
    val content: String
)

interface AiProvider {
    suspend fun chat(messages: List<Message>): String
}
