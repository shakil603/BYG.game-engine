# BYG 1.1.0 — custom generation and release validation

**Application ID:** `com.shakil.byg.editor` · **Version:** `1.1.0 / 10100` · **ABI:** ARM64 · **min/target SDK:** 24 / 36.

Established BYG certificate SHA-256: `102968aa172f188c75be5b1531897d6b719a1f8dcc17d5e9f4597872246a3ba6`. This updates BYG 1.0.0–1.0.3 in place; **do not uninstall or Clear data**. No unrelated app's signing identity/private data is adopted.

## New implemented behavior

Home/Assets → **Generate 2D / 3D** offers separate user-configured image/sprite and model profiles. The implementation makes real supported HTTP requests, not a renamed asset-search feature or a fabricated demo result:

- Full configured JSON POST endpoint/model/header key, safe prompt/model string template, JSON-pointer output mapping, direct URL/base64/binary result or saved same-origin asynchronous GET status flow. Final slashes and noncredential API-version/job query parameters are preserved. Credential query parameters remain forbidden.
- Device-encrypted, exact profile/endpoint/header-bound keys. No silent Chat/asset credential reuse, redirects or API-key forwarding to ordinary media/CDNs; authenticated downloads are opt-in and exact API-origin only. Global cookie handlers are refused. No proprietary SDK, model weights or provider key is bundled.
- Unchecked **prompt/possible-cost consent for every submission/resume**, independent of Agent Mode. Changed saved-job mappings/media approval require an additional explicit GET-only renewal; a saved job cannot silently switch its original profile/service/model/dimension/authentication identity.
- Real bounded static PNG/JPEG/WebP and GLB/glTF/ZIP bytes, model resource/geometry metadata, integrity manifests and durable commit recovery. Preview reads actual output; errors never substitute another model/image. Metadata/resource validation is not complete format/security certification.
- Private result/history storage first, then separate reviewed non-overwriting `assets/generated/UUID/` project import or new BYG/Imports copy. Actual copies/imports are journaled; project imports add real task-memory events. No scene placement, script execution or game testing is claimed.
- Local Stop/Back/shutdown and explicit saved-ID GET-only resume. A lost POST reply is not a guarantee of no remote job/charge, and is not automatically replayed. No unsupported remote cancellation endpoint is guessed. A synchronous response without a job ID has no invented generic job-resume flow.

This is a **configured REST/JSON contract, not universal arbitrary-API compatibility**. Services with unsupported authentication, uploads, callbacks/WebSockets, response shapes or chained workflows need an adapter. Generation output is not declared CC0/OSS/free/original/commercially licensed; those rights and provider prices remain the user's responsibility. See [the full protocol/setup/bounds guide](GENERATION-API-1.1.0.md).

## Completed build and identity checks

- Complete prepared Godot 4.7.2 source, commit `ed1daf0bf001b61586d9930840f2f1394092c079`, freshly compiled into the ARM64 C++ editor. **2,754 object files**, SCons **00:24:27.55**, exit 0. Native About/version/owner chrome identifies **BYG 1.1.0 / SHAKIL — OWNER & DEVELOPER**.
- The subsequent Android source build rebuilds Java/Kotlin/resources/manifest and signs with the established BYG key. Its `--skip-native` stage uses that successful fresh source compilation from the same build cache, never a released APK/library. No binary identity/DEX/string patch is used. An earlier unreleased Java candidate was superseded before delivery.
- Raw freshly compiled native-library SHA-256: `fd83034b30464b384d25439d799e46037fe51a05f43f3f2aa7a2c2c8444c321e`.
- Actual packaged native code/read-only sections match the fresh NDK output after normal AGP symbol stripping. The native library differs from 1.0.3; unchanged compatible C++ runtime stays byte-identical.
- Final APK: **47,166,824 bytes**, SHA-256 **`c2ab3d73ec8e1b7a8fcd5b00725e2268e38483b6dc4e490179145a1dfbde066c`**. V2/V3 signatures, ZIP alignment, non-debuggable ARM64 release, exact BYG signer/package and increasing version code from **10003 → 10100** pass.
- **71 frozen production Java files** byte-match current and prepared/compiled source. Against the delivered 1.0.3 source, **59 files are unchanged**, 8 generation classes are new, and the only 4 changed existing files are Home/Assets navigation, version text and package-visible reuse of existing model/image validators.
- `ProjectTrash`, `ProjectUseState`, `ProjectRegistry`, `WorkspacePaths`, Chat/Assistant, Agent Mode/actions, secret implementation and durable conversation store remain byte-identical to the baseline. The saved-project physical Trash move/recovery, root BYG workspace, private settings/data lineage and ordinary Chat workflow are preserved.
- Complete source packaging includes the matching prepared/branded native tree, Android sources, public certificate, tests and reports; private signing material and test/build outputs are excluded. The external release checksum file covers the actual APK/source pair.

## Actually executed checks

| Evidence | Executed scope |
|---|---|
| `generation-api-tests.json` | **177 checks**, **71 actual disposable TLS fixture requests**. Unicode/one-pass JSON substitution and pointers; full slash/query endpoint; Bearer/Token/Key/x-api-key/api-key/x-goog-api-key headers; default media isolation/exact-origin opt-in/separate CDN; direct URL/base64/data-URI/binary real output; saved queued/running/string/number/boolean statuses and GET-only stop/resume/explicit renewal; changed identity refusal; lost-reply POST observed once; redirects/errors/credential echoes; size/format/CRC/path/link/quota/geometry/resource/hash guards; journal/commit recovery; real no-overwrite project/copy writes and isolated local deletion. A pinned Linux editor imports the synthetic model protocol fixture. **Not live inference.** |
| `android-chat-ui-tests.json` | **194 host Android widget/lifecycle tests**, zero failures/errors/skips, APIs 24/28/30. **44 generation cases** execute real controls and keyless loopback HTTP/file transfers, fresh cost/setup/write/renewal permission, changed-profile/prompt guards, actual reviewed import/task records, root-link refusal, separate history deletion, worker/back/billing warning and key/consent-free draft state. Retains **23 project-deletion** and **19 root-workspace** cases plus Chat/agents/Memory/OSS speech/assets/logo. Native lifecycle uses a test-only Activity stand-in, not the C++ renderer. |
| `apk-verification.json` | **61 actual signed-APK checks**: certificate/package/version/upgrade, enabled/exported Home only, actual generation classes and separate cost/write/renewal strings, strict real DEX, ARM64 ELF/fresh-source sections, no bundled private key/sample project, root-storage/Trash controls, OSS codecs/notices and whole-logo bytes/pixels. |
| `native-branding-tests.json` | **49 source/pixel/compiled-ARM64 checks**, including complete About Logo.svg, native menu/settings/window/version/owner strings and every allocated code/read-only section. No Android GUI/phone screenshot is substituted for these checks. |
| `apk-launcher-tests.json` | **8 actual-binary-APK host framework tests**, APIs 24/28: PackageParser reads delivered 1.0.3 and final 1.1.0, real parsed components/filters resolve exactly one launch/app-drawer entry, version increases and resolved intent launches production Home widgets. |
| `generation-release-audit.json` | Final APK identity/hash, 71 frozen source hashes, byte-identical prepared copies and exact baseline changed/unchanged inventory. Protected project/storage/chat/action/secret implementations remain unchanged. |
| `project-trash-tests.json` | **50 real disposable-filesystem checks** for physical same-parent project Trash move, actual original-path disappearance/byte preservation, restore/no-overwrite, links/ownership/active-writer guards, current/previous/corrupt journal repair, partial permanent-delete/retry and path recreation isolation. No real user project was moved/deleted. |
| `launcher-preparation-tests.json`; `full-preparation-launcher-tests.json` | **10** launcher-loss regressions and **4** complete byte-idempotent preparation passes / **71** exact owned Java copies. |
| `ai-tests.json`; `provider-tests.json` | **214** existing JVM safeguards plus **75** adapter checks / **131** actual local fixture requests. No live inference/entitlement claim. |
| `memory-project-tests.json` | **43** durable storage/write/backup/undo/archive checks and **2** actual compatible native project round trips. No infinite/perfect-memory claim. |
| `archive-format-tests.json`; `native-format-tests.json` | **32** actual archive/codec/filesystem guards and **12** Linux native text/binary resource ZIP/BYG round-trip/reload checks. |
| `native-tests.json`; `logo-verification.json` | **28 Java + 7 Linux native integrations**, plus **21** unchanged-master/lossless/platform-mask/SVG/native-loader checks. Synthetic test projects never enter the APK. |
| `asset-tests.json`; `byg-feature-tests.json` | **56** licensed-asset/resource/disk/TLS guards with actual native fixture import, and **75** existing protocol/action/preview/asset/OSS-speech fixture checks. This release did **not** repeat the earlier live Poly Haven public download; no private Sketchfab key or generation provider was used. |
| `loading-policy-tests.json` | **20** actual JVM editor-loading lifecycle-policy checks. |

The complete immutable Slipstream master stays **3,064 bytes**, SHA-256 `5ed795c3ed544ff56de58b666733c679e2c7e292c6032b51f751b1a4db037fa8`. BYG, underline and BUILD YOUR GAME remain together. Required real Godot APIs/formats/backend names and OSS credits remain truthful; upstream work is not attributed to BYG's owner.

## Scope limits / device acceptance

- **No real generation provider/key/paid inference call, physical phone installation, native Android GPU/performance session, phone Photos/Gallery test, real Android Keystore execution or installed-device speech certification was performed.** Host TLS/filesystem/framework/native-loader/ELF evidence is not device/provider certification.
- BYG's bundled implementation/dependencies are OSS. External API/model/weights/output licences are not automatically OSS or commercially usable. BYG legal/trademark/worldwide exclusivity is not certified.
- Private generation jobs/results do not appear in shared storage until separately saved/imported. Local-result deletion is permanently scoped to that record; it does not cancel provider billing or remove project/public copies. Project Trash remains a separate recoverable project action.
- Saved keys are device-keystore encrypted and bound to exact service settings; save-no-network and header isolation are tested, but a host is not Android hardware-keystore proof. No hardcoded user key/private signer is shipped.
- Filesystem guards, format budgets, native parsers and scoped permissions are not a sandbox against malicious native parsers/plugins/rooted local races. Opening untrusted projects can execute their own editor plugins. Save/close native editor buffers before reviewed writes.
- Lint Vital remains disabled on the constrained build host as disclosed by `build-report.json`; actual compilation/tests/signed-artifact verification are separate.
- Use only backed-up disposable projects for [mobile acceptance](MOBILE-ACCEPTANCE.md). Preserve private jobs/Trash recovery/settings by updating in place, not uninstalling/Clear data. Historical 1.0.3 deletion audit/guide files describe that earlier release rather than current artifact hashes.
