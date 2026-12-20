# BYG 1.1.0

## Git repository layout — no project ZIP uploads

This repository contains **all BYG-owned Android/build/test/branding/legal source plus the complete prepared native editor source as ordinary files in [`native-source/`](native-source/)**. The large release Source ZIP, its nested `native-source.tar.xz`, release APKs, private signing keys, user API credentials and build caches are not committed. Upstream open-source notices and the pinned OSS dependencies remain intact.

Clone once, then use ordinary commits and pushes. Git transfers the changed data; do not replace the repository with a new ZIP. See [GitHub upload/update instructions (including Bengali)](docs/GITHUB-WORKFLOW.md).

```sh
git clone https://github.com/shakil603/BYG.game-engine.git
cd BYG.game-engine
```

`tools/prepare_native.py` already supports this expanded `native-source/` layout and copies it to the external build cache. It does not require a project ZIP upload or changes to the application code. The Source ZIP layout described later applies to the separate downloadable release archive, not the Git checkout. [Publication provenance](docs/GIT-SOURCE-PROVENANCE.json) identifies the audited source release and the expanded native tree, including standard Git CRLF/LF handling for the existing Windows project files.

**Source publication only:** no GitHub build workflow/deployment or paid provider request is enabled by this commit. The 1.1.0 build/test evidence documents previously completed checks, not a new physical-device or live-inference test. A fresh checkout's build command is documented, but the entire Android/native build has not been rerun just for publication. Existing users must keep the established private signing identity for installable updates; it is deliberately not included here.

**Owner & developer: SHAKIL.** Native ARM64 Android 2D/3D editor, with an English black/white workspace, provider-neutral AI chat/agents, durable local conversations, reviewed or scoped automatic project writes, free licensed asset workflows and optional OSS speech.

## Custom generation APIs (1.1.0)

Home or Assets → **Generate 2D / 3D** → **API setup**. Configure separate image/sprite or 3D profiles with your exact POST endpoint, optional model, encrypted header key, JSON request template/result pointers, direct URL/base64/binary output or same-origin GET jobs. Full endpoint slashes and noncredential version/query parameters are preserved. HTTP/JSON compatibility must match your service documentation; an arbitrary Chat key is not a universal generation adapter.

Every submission/resume needs explicit prompt/possible-cost consent. Changed saved-job mappings/download origins require an additional explicit GET-only renewal; the original service/model/submission identity cannot silently change. API keys stay device-bound, normal media/CDNs receive no API key, failed/lost replies are not automatically resubmitted, and Stop cannot cancel remote billing. Generated PNG/JPEG/WebP or GLB/glTF/ZIP files are validated privately, then separately reviewed before non-overwriting project import or a saved BYG/Imports copy. No generated output is labelled CC0/OSS/commercially licensed without entitlement, no proprietary SDK/model weights are bundled, and Agent Mode grants no automatic generation spending.

See the full [custom generation protocol/setup/limits guide](docs/GENERATION-API-1.1.0.md). Actual test fixtures are not live paid inference or physical-phone certification. Install over existing **BYG 1.0.0–1.0.3** using the same package/key; **do not uninstall or Clear data**.

## Saved-project deletion correction (1.0.3)

Home's **⋯ → Delete project…** now removes the actual selected saved folder from its original location by moving it into recoverable, owned hidden Trash beside that project. The confirmation shows the real path and requires consent. **Remove from this list** remains a separate non-destructive action; shared pickers respect it. Workspace options → **Project Trash** provides no-overwrite **Restore** and a separately confirmed **Delete permanently…**. No automatic Trash expiry or agent deletion tool. Save/close native editor/game windows and finish active Chat/Agents/asset work first. Other projects, separate exported copies and app-private chats/API settings/AI backups are not selected.

See [project deletion and recovery](docs/PROJECT-DELETION-1.0.3.md). The same BYG package/key updates 1.0.0–1.0.2 in place; **do not uninstall or Clear data**. Host tests are not a physical phone/gallery session.

## Root workspace and native editor correction (1.0.2)

After the actual file-access grant, Home creates **Internal storage/BYG/Projects**, **BYG/Imports** and **BYG/Exports** immediately. It rechecks on resume and on runtime-permission callbacks. Creation failures/collisions are visible, not silently reported as success. Existing Documents/BYG projects remain in place and are discovered read-only; registered absolute paths and custom workspace preferences remain valid. System save dialogs request BYG/Exports as their starting location on Android 8+, but Android/OEM pickers and the user's explicit choice control the final destination.

Native Editor/Project Settings titles, About/menu/window chrome, the actual native About Logo.svg, version buttons and owner header are BYG-branded. The complete immutable Slipstream remains intact. Real Godot technical format/conversion/backend names and upstream copyright/licences are retained. This change requires a **fresh C++ compilation**, not reuse of 1.0.1's unchanged native library.

See [the 1.0.2 change analysis](docs/WORKSPACE-AND-EDITOR-1.0.2.md) and [Bengali setup guide](docs/START-HERE-BN.md).

## Earlier launcher correction retained

The 1.0.1 update fixes repeated build preparation removing Home’s MAIN/LAUNCHER intent filter and setting exported=false. Preparation now canonicalizes existing activities every time, keeps exactly one enabled/exported Home launcher, and deduplicates repeated discovery declarations. Source idempotency and the actual packaged APK launch intent are tested, not just direct activity construction. Keep the same BYG package/signing key and install over 1.0.0; do not uninstall or Clear data.

## Independent application identity

- App name: **BYG**
- Android application ID and owned Java namespace: **`com.shakil.byg.editor`**
- Version: **1.1.0 / 10100**
- A new persistent BYG RSA release identity; never a debug key or another app's signing key.
- BYG-owned private preferences, memory, model/API keys and journals, isolated from other apps. Updates within BYG preserve them; no automatic cross-app migration or shared user ID.
- Default user projects: **`Internal storage/BYG/Projects`**, with explicit Android file-access permission. Manual extracted files: **`Internal storage/BYG/Imports`**. Private chat/credentials remain private.

This is a separate installed app, not an update to a different application ID. Existing installed apps/data are not uninstalled, rewritten or silently imported. Manually chosen public project folders and portable archives are user files, not private app-data migration.

## Logo

The **complete original `12-BYG-Slipstream.svg`** is unchanged: SHA-256 `5ed795c3ed544ff56de58b666733c679e2c7e292c6032b51f751b1a4db037fa8`. BYG lettering, underline and BUILD YOUR GAME stay together. No retyping, crop, recolour or icon-only extraction. Platform-required whole-source PNG/WebP renders use separate white backing for the original black ink. Native toolbar display envelopes contain a 256-pixel whole-logo backing at a 16-pixel logical size. No fixed-size binary artwork patching is used.

## Projects, resources and archives

- Open an existing local **Godot 4 `project.godot` folder** directly.
- Import ordinary project ZIPs or `.byg` archives; a BYG-only configuration name is not required.
- ZIP and BYG exports both retain **`project.godot`** and real editable source/assets.
- Compatible `.tscn/.scn`, `.tres/.res`, `.gd`, shaders and standard assets are handled by the real native editor. AI file review supports text formats, not fabricated edits to binary resources.
- ZIP/BYG extraction on Android 7+; bounded **7z/TAR/TAR.GZ/TGZ/GZIP extraction on Android 8+**; extracted files can be saved as standard ZIP.
- No encrypted-archive support, RAR decoder or PCK source-project recovery is advertised.
- New-folder staging, traversal/collision/link/credential checks, memory/size/time limits and cancellation. Extraction does not execute scripts. Opening a source project can run its editor plugins; open only trusted projects.

## Preserved editor and AI features

Real empty 2D/3D projects, GDScript, native scene/resource editing, physics, animation, GLTF and Vulkan/GLES3 support. No bundled sample game/project/model weights. Editor UI is English; Unicode user content and runtime project translations remain supported.

Simple Chat remains model/service + key → message/send. Optional user-defined agents support Individual/Broadcast/Team, bounded real saved recall, explicit context consent, hash-checked writes/backups/undo and durable journals. Agent Mode is scoped and default OFF; paid/unknown assets, deletion/spending/publication are not silently authorized. API origins/credentials remain separately scoped. Provider catalogs do not prove inference entitlement.

Sketchfab/Poly Haven and documented custom asset gateways, licensed free downloads and real static GLTF/GLB previews remain. Speech uses separately installed compatible OSS engines/voices or a user-operated compatible OSS server; no proprietary default-engine fallback or bundled voice weights.

## Actual source build

The native C++ core **and** the Android Java/Kotlin app are compiled from the pinned full source tree. The Source ZIP contains the complete prepared/branded tree as `native-source.tar.xz`, not merely a patch or an unbranded APK. The bootstrap verifies and extracts it automatically; it is nested to keep the full source distribution compact. Normal full builds use the prepared native source. Release 1.1.0 recompiles the modified C++ editor as well as the Android manifest/resources/Java/Kotlin. No released native-library reuse, DEX modification or binary identity patch is used for this release. Required Godot APIs/file formats and open-source attribution retain their real technical names; they are not the application's identity.

Pinned source archive: Godot 4.7.2, commit `ed1daf0bf001b61586d9930840f2f1394092c079`; SHA-256 `a18ce0ccec3ecc40b0dd6c4f5132ca934e9fb7c2979717940ff32aee1eb35481`. Swappy is an official checksum-pinned OSS static dependency; the NDK standard runtime is part of the pinned toolchain. Those dependencies are not an existing editor APK.

Linux x86-64 build host, roughly 20 GiB free disk and sufficient RAM/time are required. Full native compilation is substantial. On a 2 GiB build host, run native compilation and memory-heavy Android host tests sequentially, not concurrently. English-only editor translation payloads avoid shipping unused translated editor documentation; core English API documentation remains.

```sh
bash tools/bootstrap_debian.sh
$HOME/.cache/byg-build/venv/bin/python tools/build_native.py --jobs 1
```

The first build creates a private BYG keystore/password under `~/.config/byg-signing` and publishes only its public certificate in this source tree. **Back up the private identity securely**; it is not in the source ZIP. A missing established key is an error, not permission to generate a replacement.

Tests and verification reports describe their actual scopes. Host JVM/Android-widget/native-loader/static APK checks are **not** a physical Android install, migration, GPU/performance, real provider entitlement or installed-device TTS certification. No full build is claimed ready until its native and Android build commands complete successfully.

All required OSS notices remain. BYG name/trademark clearance or worldwide exclusivity is not asserted.

No shared debug keystore is bundled. Game exports require an owner-configured signing identity (or a fresh locally generated one with suitable tooling); the editor release key is never placed in a project or APK asset.
