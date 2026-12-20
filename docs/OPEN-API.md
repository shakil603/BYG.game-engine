# BYG 1.0.0 — Open, multi-provider API connections

**Google is an option, not a restriction or new-install default.** New Chat has no forced provider/model. Configured agents, model selections and compatible credentials are stored only inside this independent app. No other application's private configuration is imported. The client, registry, adapters and setup UI are original MIT Java using Android/JDK APIs—no proprietary SDK or model weights. External hosted services/models are not thereby claimed to be open source.

## Simple setup

1. Open **Chat → Settings → Choose API service**. Search/select your provider. Cloud presets fill the correct base/protocol internally: no URL typing.
2. Paste that service's **Private API key**. You may use **Identify key format / API address (local only)** to get a hint; confirm its destination yourself. Unknown/ambiguous formats are not guessed.
3. Tap **Find all models from API**. It requests metadata only, follows supported pagination, and shows all valid returned IDs with search—not just the first 256. Long-press an ID for the API's type/capability/context metadata when available.
4. Select an ID → **Start chatting** → **Message → Send**. Saving does not test/connect or upload a prompt. Manual exact model ID remains available; neither a model-list request nor a Connect test is compulsory for normal chat.

Only two primary text fields: Model and Private API key, plus explicit service selection. Local/custom details are visible only when selected. Existing **Agents** use the same connection dialog and retain agent name/instructions, Individual/Broadcast/Team and reviewed file workflows.

### Preconfigured connections

20 cloud/local preset **connection entries**, plus **Custom API / gateway**; some entries are alternate protocols for the same platform, not 20 distinct vendors:

- OpenAI Chat Completions and Responses
- Anthropic / Claude native Messages
- OpenRouter, Groq, Mistral, DeepSeek, xAI/Grok, Together AI
- Fireworks, Cerebras, SambaNova, Hugging Face Inference Providers
- NVIDIA NIM, DeepInfra
- Gemini compatible and native APIs
- Ollama local/LAN and cloud; LM Studio local/LAN

Preset addresses are visible before requests. No keys/models/accounts are provided. Compatibility and account entitlement are not guaranteed by a preset label. Gemini 2.5 remains enterable for entitled existing users; it is not forced onto other providers or silently selected for a new installation.

### Custom/private/local APIs are first-class

Choose **Custom API / gateway**, enter its trusted API base, and choose an installed wire/auth adapter:

| Choice | Directory | Chat | Authentication |
|---|---|---|---|
| OpenAI-compatible Chat | `/models` | `/chat/completions` | Bearer, or explicit `x-api-key` / `api-key` variant |
| OpenAI Responses | `/models` | `/responses` | Bearer |
| Anthropic Messages | `/models?limit=1000` | `/messages` | `x-api-key` + version header |
| Gemini native | `/models?pageSize=1000` | `/models/<ID>:generateContent` | `x-goog-api-key` header, never a query key |
| Ollama native | `/api/tags` | `/api/chat` | Optional Bearer over HTTPS; keyless over opted-in local HTTP |

**Anthropic key scope:** the preset sends the officially still-supported `x-api-key` and `anthropic-version: 2023-06-01` text API. Use a personal/service key scoped to one workspace, or an existing legacy workspace key. New organization-wide keys require `anthropic-workspace-id`; BYG does not auto-select a workspace or expose that extra-header configuration in 2.8. Use a correctly scoped key or your trusted configured gateway. WIF/enterprise/OAuth is not key-only discovery.

You can add an unlisted gateway/self-hosted deployment without rebuilding BYG if it implements one of these protocols. Azure v1-compatible custom endpoints can use the explicit `api-key` header variant; organization/deployment/tenant setup is your responsibility, not universal cloud discovery.

Local HTTP requires explicit **Allow keyless trusted local HTTP**, numeric private/LAN/loopback or localhost only, and no private key. `127.0.0.1` means **the Android phone itself**, not your computer. Use your trusted LAN address for a server on another device. An inference server must already be running; no offline runtime/model download is bundled.

## Recognition is safe, not magic

The app recognizes exact known API bases/endpoints and distinctive key-format hints (for example several vendor prefixes), entirely locally. A format is **only a hint**, not proof of ownership, validity, quota or permissions. Generic `sk-…`/unknown keys cannot uniquely identify a platform. Confirm the provider/address before sending anything. Entered keys are cleared on manual service switches; a confirmed hint applies only to the key you explicitly entered.

**A private key is never broadcast to a list of providers for identification.** No LLM receives the key to identify it, and no arbitrary remote provider registry/SDK is downloaded/executed. Unknown hosts/protocols are not converted into fake successful connections.

This is an open adapter-based text client, **not an automatic interpreter for every arbitrary API, Swagger/OpenAPI document or binary/media protocol**. IAM/SigV4, OAuth-only enterprise/cloud APIs, signed requests, nonstandard model directories and provider-specific media workflows need their own configuration/adapter. The complete source exposes the registry and adapters for extension under MIT.

## What “all models” means

- **All valid IDs the selected API returns through its supported directory/pagination**, including non-chat image/audio/embedding IDs, within explicit mobile safety bounds. No preset fake model list, no first-256 cutoff and no blanket text-only catalog filter. OpenRouter explicitly requests all output modalities, not only its default text category.
- Native Gemini `nextPageToken`, native Anthropic `has_more`/`last_id`, OpenRouter offset/limit, compatible next URLs/cursors/page tokens/page numbers and HTTP Link-next pagination are handled. Every URL remains on the same selected model-directory origin/path. No credentials in query strings or redirect forwarding.
- The searchable list is sorted/deduplicated without collapsing case-sensitive IDs. Display metadata is informational; selecting an image/embedding model does not add an image/embedding generator to this text client.
- API reaching its **reported end** is distinct from “every model owned by the whole platform.” Undisclosed/private/retired/permission-hidden models or APIs without listing support cannot be invented/extracted. A listed public model is not proof your key can run or afford it.
- Bounds: **20,000 IDs/record visits, 100 pages, 2 MiB/page, 16 MiB total metadata**. These are safety limits, not silent truncation. Bad records, repeated/foreign/unsupported cursors, a later-page failure or a bound produce **PARTIAL / not a complete catalog**, with loaded count/pages and reason. The app never labels a failed/capped list complete.
- Missing/incompatible directory: an honest error with exact-ID fallback. No paid inference retry or cross-provider fallback is made. Reload is user-initiated. A provider may change its schemas, restrictions or available models later.

## Protocol and credential protection

Native request/response adapters preserve bounded text history and normalize only visible text. Anthropic/Gemini reasoning blocks are not displayed as an answer. Tool/function requests are refused, not executed. Responses requests use `store: false`; provider retention remains a separate policy. No media generation, shell/editor tools or new automatic project access is added.

Private keys remain per-agent Android Keystore AES-GCM. Approved fingerprints include protocol; native keys bind to origin/protocol. Legacy compatible-key AAD is unchanged so existing encrypted keys stay usable. Saving a different origin **or protocol** cannot inherit its old ciphertext; re-enter the correct key. No app backup/export/source/APK credential is supplied. Redirects/cross-origin model pagination and public cleartext HTTP are refused; errors suppress raw provider bodies. Cancellation discards late UI results.

Agent Team still shares only the explicitly approved bounded context/outputs with the selected members. The preview and Sent request show **protocol-converted wire JSON** without key headers, not a falsely exact compatible payload for a native request. File changes still require complete review/conflict checks; API adapters do not execute them.

## Evidence and remaining tests

- **75 multi-provider checks**, **131 actual HTTPS/explicit keyless HTTP fixture requests**, including 8 chat POSTs across five wire families/seven auth/protocol choices. Native/Gemini/Anthropic and generic/Link/cursor pagination, all 301 test IDs, partial boundaries, key/header isolation, no tool execution, origin guards and cancellation run as real Java code.
- **57 host Android Activity/widget tests** on API 24/28: neutral Chat, two primary inputs/no request on save, consented local hints, unknown keys, native/custom service selection, all 300 model IDs/search, saved-key non-transfer, legacy opaque-cipher preference migration, Assets reviews and native chat render. UI store/transport are fixtures; no real Keystore save/decrypt.
- **Live anonymous production-client catalog smoke:** OpenRouter **694 IDs / 7 pages** and Hugging Face **136 IDs / 1 page**, both reaching the API-reported end on 2026-10-28. **No key or inference request** was used. Counts change over time; this is not account entitlement testing.
- Existing **214 AI**, **56 asset**, project/loading/native/DEX suites remain active. APK/source checks are structural; full native core/signing identity are retained.

No real user's provider key/inference, Android Keystore runtime, physical phone install/GPU/export or full C++/NDK rebuild was tested. No private Sketchfab screenshot token was used or embedded. See `provider-tests.json`, `public-provider-smoke.json`, `android-chat-ui-tests.json`, `VALIDATION.md` and `MOBILE-ACCEPTANCE.md`.

## Official protocol references

- OpenAI models: https://developers.openai.com/api/reference/resources/models/methods/list
- OpenAI Responses: https://developers.openai.com/api/reference/resources/responses/methods/create
- Anthropic models: https://platform.claude.com/docs/en/api/models/list
- Anthropic API/auth/version: https://platform.claude.com/docs/en/api/overview
- Gemini models/pagination: https://ai.google.dev/api/models
- Gemini generation: https://ai.google.dev/api/generate-content
- Ollama models/chat: https://docs.ollama.com/api/tags · https://docs.ollama.com/api/chat
- OpenRouter all modalities/paging: https://openrouter.ai/docs/api/api-reference/models/list-all-models-and-their-properties
- Hugging Face: https://huggingface.co/docs/inference-providers/en/tasks/chat-completion
- Groq: https://console.groq.com/docs/openai
- Cerebras: https://inference-docs.cerebras.ai/resources/openai
- Anthropic current auth/scope (legacy x-api-key still supported; workspace scope requirement): https://platform.claude.com/docs/en/manage-claude/authentication
- Anthropic compatible API version history: https://platform.claude.com/docs/en/api/versioning
- Together official base/models/chat compatibility: https://docs.together.ai/docs/inference/openai-compatibility

## BYG 1.0.0 saved context and project-task mode

Model/service changes no longer clear conversations. History archives originals locally; user-pinned facts and bounded exact recall accompany later chosen-provider requests. Project task in main Chat adds approved source context and reviewed creation/edit proposals through the same adapter—not arbitrary model tools. The actual write guard checks full shared hashes and backups. Chat mode still sends no project files automatically. New public project exports are .byg packages; internal native compatibility names are not global brand substitutions. See MEMORY-AND-PROJECTS.md for bounds, backup/privacy and completed host tests. Live public directory evidence above was recorded during 2.7 development, not a new private inference test.
