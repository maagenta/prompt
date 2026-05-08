package uk.coko.forge.prompt.api

enum class Provider { OPENAI, CLAUDE, GEMINI, DEEPSEEK }

class AiApiManager(private val providers: Map<Provider, AiProvider>) {

    private var active: Provider = providers.keys.first()

    fun setProvider(provider: Provider) {
        require(provider in providers) { "Provider $provider not configured" }
        active = provider
    }

    fun getActiveProvider(): Provider = active

    suspend fun chat(messages: List<Message>): String =
        providers[active]?.chat(messages)
            ?: throw IllegalStateException("Provider $active not configured")
}
