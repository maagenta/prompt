# AI API Handler

## Architecture

The API layer is built around a single interface (`AiProvider`) that every provider implements. This means the rest of the app never talks directly to Claude, Gemini, OpenAI, or DeepSeek — it only talks to `AiApiManager`, which holds a map of configured providers and routes calls to whichever one is currently active.

```
AiApiManager
├── ClaudeApi   : AiProvider
├── GeminiApi   : AiProvider
├── OpenAiApi   : AiProvider
└── DeepSeekApi : AiProvider
```

Switching providers at runtime is a single call — the rest of the app is unaffected.

### AiProvider (interface)

The contract every provider must fulfill:

```kotlin
interface AiProvider {
    suspend fun chat(messages: List<Message>): String
}
```

- Takes the full conversation history as a list of `Message` objects.
- Returns the model's reply as a plain Markdown string.
- Is a `suspend` function — must be called from a coroutine.

### Message (data class)

Represents a single turn in the conversation:

```kotlin
data class Message(val role: String, val content: String)
```

| Field | Values | Description |
|---|---|---|
| `role` | `"user"` | A message sent by the human |
| `role` | `"assistant"` | A reply from the AI model |
| `content` | any string | The text of the message |

Passing the full history on every call is intentional — none of the APIs maintain session state server-side, so the conversation context must be sent each time.

### AiApiManager

The central entry point for the rest of the app:

```kotlin
class AiApiManager(providers: Map<Provider, AiProvider>)
```

| Method | Description |
|---|---|
| `setProvider(provider)` | Switch the active provider |
| `getActiveProvider()` | Returns the currently active `Provider` |
| `chat(messages)` | Sends the conversation to the active provider and returns the reply |

### Provider (enum)

```kotlin
enum class Provider { OPENAI, CLAUDE, GEMINI, DEEPSEEK }
```

---

## Providers

Each provider implements `AiProvider` using OkHttp for HTTP calls and `org.json` for JSON parsing. All network calls run on `Dispatchers.IO` via `withContext`.

### ClaudeApi

- **Endpoint:** `https://api.anthropic.com/v1/messages`
- **Auth:** `x-api-key` header
- **Default model:** `claude-opus-4-7`
- **Required header:** `anthropic-version: 2023-06-01`
- **Response path:** `content[0].text`

### GeminiApi

- **Endpoint:** `https://generativelanguage.googleapis.com/v1beta/models/{model}:generateContent?key={apiKey}`
- **Auth:** API key as a query parameter
- **Default model:** `gemini-2.0-flash`
- **Note:** Gemini uses `"model"` instead of `"assistant"` for the AI role — this is handled automatically.
- **Response path:** `candidates[0].content.parts[0].text`

### OpenAiApi

- **Endpoint:** `https://api.openai.com/v1/chat/completions`
- **Auth:** `Authorization: Bearer {apiKey}` header
- **Default model:** `gpt-4o`
- **Response path:** `choices[0].message.content`

### DeepSeekApi

- **Endpoint:** `https://api.deepseek.com/chat/completions`
- **Auth:** `Authorization: Bearer {apiKey}` header
- **Default model:** `deepseek-chat`
- **Note:** DeepSeek's API is OpenAI-compatible — the request/response format is identical, only the base URL and model name differ.
- **Response path:** `choices[0].message.content`

---

## Usage

```kotlin
val manager = AiApiManager(
    mapOf(
        Provider.CLAUDE   to ClaudeApi("your-anthropic-key"),
        Provider.GEMINI   to GeminiApi("your-google-key"),
        Provider.OPENAI   to OpenAiApi("your-openai-key"),
        Provider.DEEPSEEK to DeepSeekApi("your-deepseek-key")
    )
)

// Switch provider
manager.setProvider(Provider.GEMINI)

// Send a conversation (must be inside a coroutine)
val reply = manager.chat(
    listOf(
        Message("user", "Explain what Kotlin is")
    )
)

// reply is a Markdown string
```

---

## Error Handling

All providers throw an `Exception` on failure with the HTTP status code and raw response body:

```
Claude 401: {"type":"error","error":{"type":"authentication_error",...}}
```

Wrap calls in `try/catch` or use `runCatching`:

```kotlin
val result = runCatching { manager.chat(messages) }
result.onSuccess { markdown -> /* render */ }
result.onFailure { error -> /* show error */ }
```
