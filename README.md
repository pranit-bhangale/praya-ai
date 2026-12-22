# Praya AI

A modular monolith **Spring Boot 4.2 + Java 25** backend powering **Praya AI** (Pranit's personal AI assistant), built with **Spring AI 2.1.1**, **Spring Modulith 2.2.0**, virtual-thread buffered SSE streaming, Lucene tool search, live tool-call observability, strict input/output guardrails, in-memory `SessionService` with compaction, rate limiting, and session-based security.

---

## Core Features

### 1. In-Memory `SessionService` & Compaction
- Backed by Spring AI's `InMemorySessionRepository` and `DefaultSessionService` with configurable TTL (`praya.ai.session-ttl: 30m`).
- Explicit session creation via `POST /api/chat/session`, which automatically seeds the static assistant welcome greeting (`AiConstants.WELCOME_MESSAGE`) into the session and returns `{ conversationId, welcomeMessage }`.
- Sliding-window conversation compaction via `SessionAdvisors` (`TurnCountTrigger` + `WindowCompactionStrategy`, defaults: trigger at `20` turns, keep last `10`).
- Scheduled eviction via `SessionCleanupTask` (`praya.ai.session-cleanup-interval: 5m`) so expired sessions and rate-limit buckets never accumulate in memory.

### 2. Tool Calling, Registry & Lucene Tool Search
- **Central Discovery (`AiTool` + `ToolRegistry`):** Any module can implement the `AiTool` marker interface from `shared` on a Spring `@Component` with `@Tool`-annotated methods; `ToolRegistry` automatically collects them and attaches them to `ChatClient`.
- **Lucene Tool Search (`spring-ai-starter-tool-search-advisor`):** Configured with `tool-index-type: lucene`, `session-id-key-name: chat_memory_conversation_id`, `max-results: 5`, `min-score-threshold: 0.1`, and LRU (`500`) + TTL (`30m`) eviction (`lucene-core-9.12.3`).
- **Live Tool-Call Observing (`ToolCallObservingAdvisor` + `ToolCallEvent`):** Per-request advisor running at `ToolCallingAdvisor.DEFAULT_ORDER + 100` that emits structured `STARTED` / `COMPLETED` events over SSE (`event: tool`) without `Sinks` or `Flux.merge`, serialized via `JsonSupport`.

### 3. Virtual-Thread Buffered SSE Streaming
- Custom framework-free `SseEngine` using two virtual threads per stream (producer + writer), bounded queues/permits, heartbeats, and `X-Accel-Buffering: no`.
- Exposed through the minimal `SseStreamer.streamOf(opener, mapper, onCancel)` interface with immediate Reactor/Stream cancellation on client disconnect.
- Emits clean SSE frames: `event: tool`, `event: chunk`, `event: done`, `event: stream-error`, plus `X-Stream-Id`, `X-Sse-Queue-Capacity`, and `X-Conversation-Id` headers.
- Built-in `@StreamLog("ai-chat-stream")` lifecycle logging (`OPENED` / `CLOSED` with `produced`, `consumed`, `pending`, and `duration`).

### 4. Strict Input/Output Guardrails
- `StrictGuardrailAdvisor` runs at `Ordered.HIGHEST_PRECEDENCE` to validate **only the latest `UserMessage`** (never the system prompt or prior history) before invoking the LLM.
- **Word-boundary keyword matching (`KeywordGuardrailValidator`):** Prevents false positives (e.g., `env` blocks `"show env"` without blocking `"environment"`).
- **Pre-compiled regex validation (`RegexPatternGuardrailValidator`):** Blocks prompt injections, jailbreaks, system-prompt leaks, API keys, JWTs, and JDBC passwords.
- **Streaming short-circuit:** Stops immediately on the first output violation via `AtomicBoolean` + `takeWhile`, logs once, emits the policy message once, and cancels the rest of the stream (zero noisy stack traces).
- Non-streaming violations return RFC 9457 `400 Bad Request` `ProblemDetail` via `GuardrailExceptionHandler` (`code: GUARDRAIL_VIOLATION`, `phase`).

### 5. Rate Limiting & Exception Handling
- **Rate Limiting (`ChatRateLimiter` + `RateLimitProperties`):** Thread-safe in-memory fixed-window limiter keyed by client IP (`X-Forwarded-For` first IP or `remoteAddr`), configured via `praya.ai.rate-limit` (`30` requests / `1m`). Expired buckets are evicted on schedule by `SessionCleanupTask`.
- **RFC 9457 `ProblemDetail` (`GlobalExceptionHandler`):** Centralized exception handling returning `application/problem+json` with `title`, `detail`, `instance`, `code`, `timestamp`, and `fieldErrors` (never leaking stack traces or internals).

### 6. Security & Monochrome UI
- In-memory session-based Spring Security (`SessionCreationPolicy.IF_REQUIRED`) with strictly `@Validated` YAML credentials (`praya.security.user`) and YAML CORS (`praya.security.cors`).
- **Public allowlist (`PublicEndpointProvider`):** `/`, `/index.html`, `/api/chat/**`, `/actuator/health/**`, `/login`, `/logout`, `/auth.css`.
- **All other endpoints** are protected and redirect unauthenticated users to the custom `/login` page.
- Custom `shadcn/ui` (`base-nova`) monochrome OKLCH UI with persistent light/dark mode:
  - `/login` — Sign-in page with password visibility toggle and `?error` / `?logout` banners.
  - `/logout` — Sign-out confirmation page (`POST /logout` invalidates session and clears `JSESSIONID`).
  - `/` — Interactive test console for sessions, SSE streaming, sync JSON, live tool pills (`Calling tool <name>…` → `Running tool <name>…` → `Done <name>`), and clean red guardrail notices.

### 7. Minimal `RestClient` + `JsonSupport`
- `ApiClient` exposes a single `String get(String uri)` method backed by `RestClient` (`praya.client` timeouts/headers) and translates failures into `ExternalApiException`.
- Parse JSON payloads consistently with `JsonSupport` (Jackson 3).

---

## Architecture (Spring Modulith)

| Module | Package | Responsibility |
| --- | --- | --- |
| **ai** | `com.pranit.praya.ai` | Chat API, `SessionService`, `SessionCleanupTask`, `ChatRateLimiter`, `ToolRegistry`, `ToolCallObservingAdvisor`, Lucene `ToolSearchAdvisor`, persona prompt. |
| **guardrail** | `com.pranit.praya.guardrail` | `StrictGuardrailAdvisor` (`guardrail::advisor`), `GuardrailViolationException` (`guardrail::exception`), keyword/regex validators, `GuardrailExceptionHandler`. |
| **sse** | `com.pranit.praya.sse` | Virtual-thread buffered SSE engine (`sse::api`), `SseStreamer.streamOf`, heartbeats, cancellation, `@StreamLog`. |
| **client** | `com.pranit.praya.client` | Minimal `RestClient` GET client (`client::api`) and `ExternalApiException`. |
| **security** | `com.pranit.praya.security` | Session-based Spring Security, YAML credentials & CORS, `PublicEndpointProvider`, custom login/logout controller. |
| **shared** | `com.pranit.praya.shared` | Open module with `GlobalExceptionHandler` (`ProblemDetail`), `ApiException` hierarchy, `JsonSupport`, `PublicEndpointProvider`, `AiTool`. |

---

## API Endpoints

| Method | Path | Auth | Description |
| --- | --- | --- | --- |
| `POST` | `/api/chat/session` | Public | Creates an in-memory session, seeds welcome greeting, returns `{ conversationId, welcomeMessage }`. |
| `POST` | `/api/chat/stream` | Public | Buffered SSE stream (`event: tool`, `event: chunk`, `event: done`, `event: stream-error`). |
| `POST` | `/api/chat` | Public | Synchronous `{ conversationId, reply }` JSON response. |
| `GET` | `/actuator/health` | Public | Liveness/readiness probes (`show-details: never`). |
| `GET` | `/login` | Public | Custom monochrome login page (`POST /login` authenticates). |
| `GET` | `/logout` | Public | Custom monochrome logout confirmation page (`POST /logout` ends session). |
| `GET` | `/` | Public | Interactive monochrome chat & SSE test console. |

---

## Environment Variables

| Variable | Required | Default | Description |
| --- | --- | --- | --- |
| `CHAT_KEY` | Yes | — | OpenAI-compatible API key |
| `CHAT_BASE_URL` | Yes | — | OpenAI-compatible base URL |
| `CHAT_MODEL` | Yes | — | Chat model name |
| `PRAYA_SECURITY_USERNAME` | No | `admin` | In-memory login username |
| `PRAYA_SECURITY_PASSWORD` | No | `admin123` | In-memory login password |
| `OTEL_METRICS_ENABLED` | No | `false` | Enable OTLP metrics export |
| `OTEL_TRACING_ENABLED` | No | `false` | Enable OTLP tracing export |
| `OTEL_LOGGING_ENABLED` | No | `false` | Enable OTLP log export |
| `LOG_PATH` | No | `logs/praya.log` | Rolling log file path |
| `LOG_LEVEL` | No | `INFO` | Application log level |
| `LOG_LEVEL_ROOT` | No | `INFO` | Root log level |

---

## Running & Verifying

```powershell
# Verify Spring Modulith boundaries & compile
.\gradlew.bat test --tests com.pranit.praya.ModulithStructureTest

# Start the server (with CHAT_KEY, CHAT_BASE_URL, CHAT_MODEL set)
.\gradlew.bat bootRun
```

---

## Adding a New Tool

```java
@Component
public class MyPortfolioTool implements AiTool {

    @Tool(description = "Returns Pranit's featured projects.")
    public String getProjects() {
        return "...";
    }
}
```
`ToolRegistry` discovers it automatically on startup, Lucene indexes it per session, and `ToolCallObservingAdvisor` streams live `Calling` → `Running` → `Done` status updates to the UI.
