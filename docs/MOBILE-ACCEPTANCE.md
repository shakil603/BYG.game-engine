# BYG 1.0.3 — physical ARM64 device acceptance

**Status: NOT RUN.** Host compilation/tests are not a phone session.

- Update an existing BYG 1.0.x without uninstalling/Clear data; it remains separate from a different application package. Confirm application ID `com.shakil.byg.editor`, version 1.0.3 / code 10003 and the supplied public BYG signing-certificate fingerprint. Installing must not offer an update to a different application ID or remove its data.
- Confirm BYG conversations/model keys/settings survive the update and remain isolated from unrelated apps. No automatic private-data migration or shared user ID.
- Check the complete original Slipstream logo in launcher, system/startup/native loading and Home. No cropped monogram/retinted alternative; platform-forced icon theming is outside the app's control.
- Grant the actual Android file-access permission. Without permission, a new public project must fail visibly rather than being silently stored in a hidden private workspace.
- After permission, inspect **Internal storage root/BYG** immediately, before creating a project: Projects, Imports and Exports must exist. Denial/collision/read-only errors must be real. Check both runtime callback (Android 7–10) and return from the Android 11+ all-files screen.
- Prior Documents/BYG projects and custom workspaces must remain in place and readable, without silent moves/deletes or lost registry paths. Explicit save pickers should prefer BYG/Exports on Android 8+, but verify the final actual selected destination.
- Inspect native About, Settings/Project Settings, menus, detached script/game/dock windows, complete About logo, BYG app version and SHAKIL ownership header. Required upstream copyright/format/backend/documentation names remain truthful.
- Create both empty 2D/3D projects under `Internal storage/BYG/Projects`; inspect real `project.godot`, scenes/scripts/assets in the phone file manager. Check custom local workspace selection and denied/read-only/cloud-only folder behavior.
- Save/edit/reopen compatible Godot 4 `.tscn/.scn`, `.tres/.res`, scripts/shaders and assets in the real native editor. No demo/game project is preloaded.
- Import a normal Godot source ZIP and BYG archive; confirm one new collision-safe destination, correct binary/text contents and no overwrite. Export both ZIP and BYG and verify official `project.godot` remains. Open only trusted projects; editor plugins can run when a project is opened.
- Test Files / Archives ZIP and, on Android 8+, supported 7z/TAR/TAR.GZ/GZIP; export extracted files as ZIP. Validate visible failures/cancellation for unsupported/encrypted/unsafe/oversized inputs and that existing user files remain untouched.
- Configure actual authorized model services/keys. Send/reopen messages/drafts/history/notes; inspect real errors and entitlement rather than assuming a listed model works. Test custom agents' Individual/Broadcast/Team behavior and real archived results.
- Agent OFF must retain context/file review. ON must require current-roster master consent and preserve real project/hash/backup/journal limits. Test Stop, conflicts, recovery and undo before production work. Save/close native buffers before AI disk writes.
- Install/open an actual allowed OSS TTS engine/open voice set, or configure your trusted compatible OSS speech server. Test actual available voices, Stop/pause/destroy/error behavior and speakers; no proprietary/default fallback.
- Test actual provider licences/tokens/download/import/attribution, permitted free-asset automation and paid/unknown refusals. Validate the static model preview on the real GPU; unsupported data must report an error.
- Test game-export templates/tooling separately. External GABE pairing/build environments and every phone/OEM/driver are not certified by this source build.
- Back up important source/chat exports securely. Private API keys and the new release-signing key must not be shared in project/model goals or public archives.

## Disposable-project deletion acceptance — NOT RUN on a phone

Use backed-up disposable projects only, including one default, one explicitly registered custom path and one legacy Documents path.

- Open Delete project from the selected card, inspect the exact path and disabled-until-checkbox button. Cancel: original folder and every byte must remain.
- With editor/game saved and closed and all AI/assets idle, confirm Move to Trash. Verify the original folder really disappears in the phone file manager and only its owned hidden Trash payload remains. Home and shared project pickers must not rediscover/recreate the old location on resume/cold start.
- From Workspace options → Project Trash, Restore; exact files return and Home lists the project. Put a different project/file at the old path and verify Restore visibly refuses without overwrite.
- Test list-only removal separately: folder remains; manually open/register it to show it again.
- Cancel the separate permanent-deletion dialog; Trash must remain. Confirm only a disposable entry; its payload must disappear, while other projects, separate ZIP/BYG exports, app-private conversations/API settings and AI backup/undo remain unchanged.
- Verify editor/game still running but paused/behind Home blocks file operations. Active Chat/Agents/asset work and interrupted-but-not-terminated workers must also block. After true closure/termination, retry must work.
- Test rotation/Home recreation while an operation finishes; other workspace actions must stay locked until completion. Test permission loss/read-only/custom mounted-storage errors and partial permanent-deletion reporting using disposable files only.
- If checking phone Photos/Gallery rather than a file manager, separately observe OEM MediaStore/cache behavior. No broad media-database cleanup or unrelated-photo deletion is authorized or claimed by this fix.


## 1.1.0 custom generation device acceptance (not yet performed on a physical phone)

- Update over 1.0.3 without uninstall/Clear data; confirm existing projects, Trash/recovery, Chat/memory/keys and custom workspace remain. Confirm Home/Assets reach the separate Generate screen.
- Prefer a trusted free/keyless local sandbox or an explicitly approved test account. Configure only a documented supported REST/JSON contract; do not paste a real key into chat/mapping or a URL. Confirm Save performs no network call.
- Check secure masked key input and Android Keystore availability on the actual device; re-open settings without displaying the saved key. Confirm endpoint/header changes never copy the old credential to another binding.
- Confirm fresh unchecked prompt/cost consent for every POST/GET-only resume. Inspect the exact body/model/flow/origins, and confirm changing prompt/settings invalidates consent. Use an actual entitled image/model endpoint only after accepting its price.
- Verify real PNG/JPEG/WebP bytes/alpha/sprite sheets and actual GLB/glTF geometry on device; compare saved hashes with the provider. Unsupported animation/compression/model features must show real errors, not placeholders.
- Stop a long job; confirm local stop warning and provider-side billing state separately. Cold-reopen the saved job and explicitly resume GET only. Change a mapping/download origin and require additional renewal; never change the job's original service/model identity or resubmit POST automatically.
- Review/import into a backed-up disposable project. Confirm a new assets/generated/UUID folder, unchanged existing files, actual task-memory entry and a playable/usable native-editor asset import; do not treat host parsing as GPU proof. Save a new BYG/Imports copy separately.
- With generation/copy active, confirm project Trash move/restore is interlocked until the worker really stops. Delete only a disposable private job/result through its separate confirmation; existing project/public copies and API/chat settings must remain.
- Test process termination, storage denial/full disk, invalid certificate, wrong mapping/status, API errors/redirects, expired signed URLs and unsupported flows. Check provider records before any repeat charge; synchronous lost replies without a job ID cannot be safely invented into resumable jobs.
