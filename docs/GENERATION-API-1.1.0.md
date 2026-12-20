# BYG 1.1.0 — custom 2D / 3D generation APIs

This adds real, configurable **generation**, separate from the existing read-only asset search/download adapters. It does **not** turn an arbitrary Chat API/key into an image or 3D generator, guess unknown protocols, include a generation model, or claim every API is compatible.

## Use

1. Install the update over BYG 1.0.0–1.0.3. Keep `com.shakil.byg.editor` and its established BYG signer. **Do not uninstall or Clear data.**
2. Home → **Generate 2D / 3D**, or Assets → **Generate 2D / 3D**.
3. **API setup** → add a generic 2D JSON URL profile, an images-JSON/base64 profile, or a 3D JSON URL/optional-jobs profile. These are editable protocol starting points, not bundled service credentials or verified provider integrations.
4. Enter the service name, its exact generation **POST endpoint**, optional exact model ID, authentication header and key. The key belongs only in the masked key field, never in chat, mapping JSON, a URL, model ID or prompt. A trusted local HTTP endpoint requires explicit opt-in and **authentication: none**; keys require HTTPS.
5. Open **API mapping (JSON)** and match the service's documentation. Approve the configured API/download origins before Save. **Save does not probe the server, generate content or spend credits.**
6. Choose **2D / Sprite** or **3D Model**, select its profile, type the prompt, then Generate. Review the exact prompt/model/JSON body, service, mappings and possible charges. The request button stays disabled until explicit consent. Declared-free is a user declaration, not a verified price quote.
7. A successful result is validated and saved in **private app storage**. Preview uses its actual image bytes or actual local model geometry; an error never substitutes a placeholder image/model.
8. Separately choose **Save copy to BYG/Imports** or **Review project import**. Both require a new file-write review. Project imports add only `assets/generated/<local-job-UUID>/`; existing folders/files are not overwritten. New file copies are not Android Photos/MediaStore registrations.

Normal Chat remains model/service + key → message/send; generation does not add a mandatory Google URL/Connect/catalog workflow. Optional Agent Mode does **not** grant generation/spending permission.

## Supported contract

One JSON-object POST request, with one of:

- JSON response → one configured HTTPS result-file URL;
- JSON response → one configured base64 file string or supported base64 data URI;
- direct binary response;
- JSON submission → saved job ID → same-origin **GET** status polling → configured JSON result URL/base64.

The full generation endpoint is used exactly; BYG does not append a guessed provider route. API/status endpoint URLs preserve a required final slash and noncredential query parameters (for example an API version), but cannot contain user-info, credential query parameters or fragments. Status URL templates use one `{{job_id}}` in the path or a noncredential query value; IDs are strings/integers represented by 1–200 ASCII letters, digits, underscores or hyphens. Callback-only APIs, multipart/reference-image uploads, OAuth login, cookie-login, WebSockets/SSE, arbitrary authentication schemes/custom scripts and multi-step/chained provider workflows require a separate adapter. JSON response roots must be objects. Extra headers other than the supported credential modes are not inferred.

### Request templating

`request_template` is a **JSON string containing a JSON object**. Only `{{prompt}}` and `{{model}}` in string **values** are expanded, with proper JSON escaping and one-pass substitution. Literal numeric/boolean/provider options remain their JSON types. At least one prompt placeholder is required. No code, expressions, raw JSON interpolation, credential/body placeholders or templated keys are evaluated.

For example, the nested request represented by this string:

```json
"request_template": "{\"model\":\"{{model}}\",\"prompt\":\"{{prompt}}\",\"width\":512,\"transparent\":true}"
```

sends an object with an escaped prompt string and literal `width: 512`, not a stringified number. An optional empty model is useful only if the server accepts it; remove the model property from the template when its API does not use one.

### Mapping examples — NOT real provider endpoints

In **API mapping**, retain the UI-managed identity. The visible name/endpoint/model/auth/local/price/rights controls are applied on Save; edit delivery/format/body/result/job/status/media fields in the JSON mapping.

Generic direct 2D URL result:

```json
{
  "kind": "2d",
  "format": "png",
  "delivery": "url",
  "request_template": "{\"prompt\":\"{{prompt}}\",\"model\":\"{{model}}\"}",
  "result_path": "/data/0/url",
  "job_path": "",
  "status_url": "",
  "status_path": "/status",
  "media_origins": "https://YOUR-DOWNLOAD-HOST.example",
  "media_auth": false
}
```

This expects an actual response like `{"data":[{"url":"https://YOUR-DOWNLOAD-HOST.example/result.png"}]}`. Use the real service documentation, not these reserved example hostnames.

Images-JSON/base64 uses `delivery: "base64"`, `result_path: "/data/0/b64_json"`. Its editable preset includes `n: 1` and `response_format: "b64_json"`; those fields are **not** accepted by every images API/model. Adjust them to the real API.

Asynchronous GLB example:

```json
{
  "kind": "3d",
  "format": "glb",
  "delivery": "url",
  "request_template": "{\"model\":\"{{model}}\",\"prompt\":\"{{prompt}}\"}",
  "job_path": "/id",
  "status_url": "https://YOUR-API-HOST.example/jobs/{{job_id}}",
  "status_path": "/status",
  "success": "succeeded,completed,success,done",
  "pending": "pending,queued,running,processing,starting",
  "failure": "failed,error,canceled,cancelled",
  "result_path": "/result/url",
  "poll_seconds": 3,
  "media_origins": "https://YOUR-DOWNLOAD-HOST.example",
  "media_auth": false
}
```

A submission can return only `{"id":"job_123"}` or an ID and mapped status. A successful status response must include the mapped result field. Status values may be exact mapped strings, numbers or booleans. Unknown status values, missing fields, remote failure, wrong file types and unsupported flows produce real errors, not assumed completion. JSON pointers support `/data/0/url`, `~1` for slash and `~0` for tilde; no dotted expressions, wildcards or executable mapping code.

## Downloads and authentication

Credential modes are `none`, `bearer` (`Authorization: Bearer …`), `token` (`Authorization: Token …`), `key` (`Authorization: Key …`), `x-api-key`, `api-key` and `x-goog-api-key`. Status GET remains at the **exact API origin, including port**. API redirects are refused. Keys are never automatically copied from Chat/assets profiles.

The API origin is approved along with the configured endpoint. Additional download origins must be explicitly listed as exact HTTPS origins, without paths/wildcards; at most 12 including the API origin. Signed file-URL queries are supported **in memory**, not retained in public provenance/job logs. Ordinary output/CDN downloads receive **no API key**. `media_auth: true` only opts into the exact API-origin download; it never authorizes key forwarding to a separate CDN origin. A global cookie handler is refused rather than propagating hidden cookie credentials. Platform networking is not a sandbox against malicious/rooted local code or a malicious provider that already receives its own credential.

## Stop, lost replies and GET-only resume

The app submits one streaming POST attempt and contains no POST retry loop. Host tests also observe that its lost-reply POST was not retried. A network protocol cannot guarantee exactly-once remote billing; a lost reply/401/timeout is **not** proof that no job/charge exists. A `submission_unknown` record without a saved job ID must be checked at the provider before another submission. BYG does not automatically replay it.

A saved asynchronous job ID survives a cold store reopen. Job history → **Resume GET only** requires new prompt/cost consent and sends no generation POST. If mappings, output formats or approved media origins changed, a second **explicit renewal checkbox** is required. Renewal preserves the original submission profile and cannot switch the job's profile identity, generation POST endpoint, model, dimension or authentication header. A profile change during an active request stops it rather than silently widening consent.

If a synchronous response has no job ID and its transfer fails, BYG has no safe generic job-resume endpoint: use the provider account/documented retrieval flow. Raw API responses and signed download credentials are not silently persisted to invent one.

Stop/Back/app shutdown stops local polling/transfer/copy. It **does not cancel remote work or charges**. No provider cancellation API is guessed. Sessions are bounded to 10 minutes/300 status iterations, polling at 2–30 seconds. Submitted work can continue remotely and be resumed later. A worker is not a guaranteed Android foreground service; process termination may interrupt it. There is a 20-second connection timeout, 45-second read timeout and 2-minute per-request disconnect watchdog; platform networking can delay final error delivery.

## Files, bounds and rights

- Static PNG/JPEG/WebP images or sprite sheets. No animation generation/slicing or rigging is inferred. Up to 16 MiB per image, 8,192 pixels per side and 33,554,432 total pixels. PNG signature/chunks/CRCs/end markers are checked; native image decoding can still refuse a file.
- GLB, self-contained glTF or ZIP containing glTF/GLB and local `.bin`, PNG/JPEG/WebP and text resources. No OBJ/FBX conversion, scripts/plugins/executables or external/missing resource URIs. Models require mesh position/accessor geometry, not just an empty `asset.version` declaration. Metadata/resource checks are not complete glTF conformance or security certification.
- File response up to 64 MiB; ZIP up to 512 entries / 64 MiB expanded including generated provenance; glTF JSON up to 4 MiB. Up to 4,096 meshes / 8,192 accessors / 8,192 primitives in model metadata. Separate static model preview has its existing 600,000-vertex/texture limits and can truthfully reject unsupported/compressed/advanced content.
- JSON response up to 12 MiB; decoded base64 file up to 8 MiB. Use URL/binary delivery for larger supported files. Prompt up to 6,000 characters, request template up to 32 KiB with bounded nesting.
- Up to 16 saved profiles. Private generation storage has 100-record / 512-MiB budgets and requires at least 160 MiB free before a new request. Existing work is not silently purged. Failed/reserved staging is private; explicitly remove a local record/result after saving the copies you need.
- Integrity hashes are rechecked before reopen/import/copy. New folders are staged and atomically renamed without intentional overwrite; linked/traversing destinations are refused. Durable result intents allow verified recovery after a process stops between result commit renames. These guards are not a hostile-race-proof filesystem sandbox.

`BYG-GENERATION-INFO.txt` records user-supplied service/model/rights, API origin, format and local record ID. It excludes the private prompt, saved key and signed download URL. Copy paths and actual project imports are recorded privately; project imports add a truthful task-memory record. A metadata-write failure after file commit is reported as **files saved, recording failed**, not falsely rolled back.

Generated content is **not automatically CC0, OSS, free, original or commercially usable**. Check the service, model and output licence/terms yourself. BYG adds no proprietary SDK or model weights. For an all-OSS generation stack choose a compatible self-hosted/open-source service and appropriately licensed weights; a cloud API's existence/key does not make it OSS. Existing strict licensed-free asset search policy remains separate.

Job history's separately confirmed **Delete local result** permanently removes only that job's private record/output. It does not delete project imports, BYG/Imports copies, exports, other jobs, chats or API settings, and does not cancel remote billing. Project Trash remains the distinct existing project-deletion/recovery feature.

## Evidence and limits

`tools/test_generation.py` exercises actual disposable TLS requests and disk operations, including Unicode-safe request substitution, response mapping, binary/base64/URL files, job persistence/GET-only resume/renewal, stopped/lost replies, header isolation, redirects, corruption/limits, real GLB geometry parsing, no-overwrite imports and private deletion isolation. A pinned Linux editor imports a synthetic model protocol fixture. Android widget tests execute real generation controls and loopback HTTP/files at APIs 24/28.

**These fixtures are not live model inference, an actual paid provider request, real Android Keystore operation, physical-phone installation or GPU certification.** No provider key was supplied or used; no generated-output/provider-entitlement claim is fabricated. A specific provider may still need its documented mapping or a dedicated adapter.
