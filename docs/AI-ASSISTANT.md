# BYG 1.0.0 — Saved Chat, project tasks and custom Agents

New Chat forces no provider/model. This independent app starts with empty private settings; its subsequently saved API/model choices stay intact when editing other settings. Home/project/editor **AI Chat / Assistant** opens native Message/Send. **History, Project task, Memory** are direct controls; Agents/Assets remain optional. Fixed eight roles remain removed.

## Model setup and saved Chat

**Settings → Choose API service → Model + Private API key → Start chatting.** Known cloud services need no URL typing. Optional Find all models fetches/searches actual paginated IDs; manual exact model ID remains. Saving causes no network test/fake connection. OPEN-API.md documents 20 connection presets + Custom, five text wire families and explicit auth variants, local key-format/address hints with confirmation and no credential spraying.

Chat saves messages before API calls and actual results before showing them as saved. **History** reopens full originals, starts another without deleting the old, searches/renames/exports/imports, and explicitly deletes only after consent. Drafts survive pause/recreation; changing model/settings no longer wipes the transcript. No session-only/fixed forty-turn rule. App-private per-conversation archive cap 8 MiB/4000 entries fails explicitly, never silently evicts. Data is local, not cloud sync; exported chat JSON is sensitive plain text. Saved keys remain separately Keystore encrypted, never deliberately included in the transcript/export.

**Memory** pins user-confirmed requirements/names/decisions/tasks, up to 4000 characters each for conversation/project. Requests re-supply notes, recent real turns, bounded exact older excerpts with source IDs and historical task records. The complete archive is durable, but not all of it fits an API context window; no infinite/perfect recall guarantee or model-written unverified fact summary. Copy/export important records; uninstall/Clear data/device loss can destroy local data. Closed 2.7 sessions cannot be recovered.

## Real work in projects from Chat

Choose **Project task**: select an existing local/registered project, ask the AI to propose a new 2D/3D BYG project, create an empty project directly, import a .byg package, open the real editor or restore the last AI batch. An existing target is not a planning-only placeholder.

Send in project mode reviews the chosen API/model plus real selected file paths. Checked files are shared in full (8 paths, 24 KiB each/64 KiB total), plus bounded names/memory. Edit file list can choose exact different readable source. The provider returns structured text proposals, optionally a new-project name/dimension. Nothing is written until **Review project proposal → complete before/after source → saved/closed checkbox → Apply/Create reviewed project**. Existing full-file hashes are mandatory; later edits conflict. New roots use collision-safe names, not overwriting old projects. User-approved writes and restores are recorded, not inferred from an AI sentence.

`project.byg` is the reviewed settings alias; protected plugin/autoload/editor execution settings remain manual. No arbitrary directory, shell/delete/tool/binary write, game execution, test or automatic APK export is exposed. Generated source is untrusted; test it yourself in the real editor. The framework can write code but cannot promise model quality or script correctness.

The app/project brand is **BYG**, owner/developer **SHAKIL**. Genuine scripting/class/resource APIs remain technically compatible; required upstream/asset legal notices stay. New runtime folders are private; phone export **<YourProject>.byg** contains **project.byg** and imports back to a separate private runtime folder. Existing native folders are preserved, not blindly renamed. Detailed memory semantics, portable-format/internal-file distinction and actual test scope: **MEMORY-AND-PROJECTS.md**.

## Custom Agents, Broadcast and Team

**Agents → Add agent** uses the same open provider setup, plus your own **Agent name**, optional instructions and optional **Save & connect**. Up to **20** agents, each with independent base/protocol/model/key. Saved is not Connected. Connect uses a real inference request only after its review; latency/quota/intelligence are not guaranteed.

- **Individual:** one selected agent.
- **Broadcast:** same approved goal/context to selected agents concurrently; replies remain independent. They do not discuss each other's output.
- **Team:** choose planner/reviewer; planner runs, validated assignments go to bounded parallel workers, then actual bounded worker results go to reviewer. Two agents can reuse planner as reviewer. Destinations/team sharing are explicitly approved before starting. No agent can add servers or apply files itself.

Concurrency **1–4**, default 2. Planner task IDs must match selected workers, no duplicates/missing assignments. Canceled/deleted/changed configurations cannot reuse stale approvals. Errors and partial worker/reviewer coverage are explicit; no silent last-writer-wins merge. Reviewer sees full merged code only within budget; summary-only review cannot claim full code verification.

The preview and **Sent request** convert the canonical messages to the selected API's actual wire format, without private headers. The native connection does not merely send an OpenAI payload to every API.

## Project context and reviewed text files

No project upload in Chat mode by default; Project task explicitly approves the selected source before sending. Choose an actual BYG project only when needed. Explicit context: up to **8 selected text files**, **24 KiB/file**, **64 KiB total**; optional name-only manifest up to 80 entries/depth 3/512 visits. Prompts max 8000 characters, instructions max 4000. Requests **128 KiB**, chat responses **512 KiB**, network timeouts 8s connect/60s read. Model directories have separate paginated bounds—see OPEN-API.md.

Shared context and team-forwarded outputs go only to approved members. Secrets/signing keys/cache/control folders and path escapes/symlinks are guarded. Keys are authorization headers, never inserted into prompts/context. Provider-echoed secrets are redacted before display/team forwarding. Do not manually paste secrets into messages/instructions yourself.

File proposals are text only, max **6 files / 256 KiB combined**, constrained paths/content and reviewed hashes. Full before/after review plus checked human consent is required; save/close affected editor files first. Unrelated later changes cause conflicts instead of overwrite. Private backups are app-internal; **Restore last AI change** is latest successful-batch restore, not a complete history/transaction/crash-recovery system. No run/compile/test/export is inferred from an AI answer or file apply.

GDScript/@tool/plugins/native extensions can execute when you later open/run trusted code in the real engine. This client/guard does not sandbox project execution or prove generated code correct. Review before running.

## Credential/store compatibility

Android Keystore AES-GCM per-agent encrypted keys remain under the existing store/alias. Old configs without a protocol default to **openai**, preserving old compatible endpoint/AAD and encrypted key. Approved fingerprints now include protocol; native keys bind to origin/protocol. Changing host **or protocol** does not inherit the saved key. Enter the right key for the new destination; a blank key keeps one only on the same compatible connection.

HTTPS/default trust/no redirects remain. Explicit private/LAN/loopback local HTTP is **keyless only**; local server must already run on the phone/trusted network. No model runtime/weights/offline inference SDK is bundled. Signing identity/projects/backup format are not reset. Never uninstall/Clear data to update.

## Assets

**Assets** is a separate Sketchfab CC0/CC BY browser. AI Find asks your configured provider for bounded search words after confirming the description/destination; the native/compatible adapter selected for that agent is used. No Sketchfab token/project files go to the model, no arbitrary AI URL is followed, and download/import still need human license/size/file review. Ordinary Search needs no AI key. See ASSETS.md. No supplied private screenshot token is embedded or used.

## Completed versus untested

**43 memory/project JVM + 2 actual native round-trip imports, 214 AI JVM/TLS checks + 75 provider/131-request protocol fixtures + 57 Android widget/preference host tests**, plus asset/native/APK/source suites. Live anonymous production-client model catalogs also returned OpenRouter 694 IDs/7 pages and HF 136 IDs/1 page; no inference/key used. Tests are not provider intelligence/entitlement or universal API certification.

No real user-provider key/model inference, Android Keystore save/decrypt, physical phone/renderer/GPU/export or full C++/NDK rebuild was executed. Current test reports and manual phone checklist are in VALIDATION.md / MOBILE-ACCEPTANCE.md. Source/client/adapters are MIT/platform-only; external services have their own licenses/policies and are not all open source.
