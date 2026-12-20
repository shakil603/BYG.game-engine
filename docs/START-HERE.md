# BYG 1.0.3 — real project deletion, root workspace and native editor

## Delete an actual saved project

Save/close editor/game windows and finish active Chat/Agents/assets first. Home → selected project ⋯ → **Delete project…**, inspect its actual path, check consent → **Move to Trash**. This physically removes that folder from its original saved location. Workspace options ⋯ → **Project Trash** → entry → **Restore** or separately confirmed **Delete permanently…**. Restore does not overwrite an occupied original path. Trash has no automatic expiry; separate exports/copies and app-private chat/API/undo data are not selected. **Remove from this list** is still only list removal. [Full recovery/safety guide](PROJECT-DELETION-1.0.3.md).

Update over existing BYG 1.0.0–1.0.2; never uninstall/Clear data as a fix. Physical phone/gallery testing remains NOT RUN.

Install over an existing **BYG 1.0.0/1.0.1** using the same application ID **com.shakil.byg.editor** and established BYG certificate. **Do not uninstall or Clear data.** It remains independent from a different package/application lineage. Existing BYG chats/settings/keys/projects must not be erased to apply this fix.

## Visible workspace

1. Open Home and tap **Allow access to BYG workspace**. On Android 11+, actually enable the special all-files permission and return; Android 7–10 uses its applicable storage permission.
2. After the grant, Home immediately creates/checks **Internal storage/BYG/Projects**, **BYG/Imports** and **BYG/Exports**. The folder is directly in the primary shared-storage root, not below Documents. The usual path is `/storage/emulated/0/BYG`, but Android users/OEMs can differ; Home shows the actual path.
3. Failures/read-only paths/file collisions are visible. Existing files are never replaced merely to create a folder. Workspace options → **Create / verify BYG folders** reruns the real checks.
4. New 2D/3D projects default to **BYG/Projects**; manual file extraction uses **BYG/Imports**. On Android 8+, explicit system save dialogs request **BYG/Exports** as their initial location; the Android/OEM picker and your destination choice control the final save. A preferred location is not a forced save path.
5. Prior **Documents/BYG/Projects** files stay where they are and are discovered read-only. Registered absolute project paths and custom workspace preferences remain valid. **Use Internal storage / BYG workspace** explicitly resets the creation destination, without moving/deleting old files.

Private chat, model keys and journals remain in Android's private app storage, not public BYG folders. Updates preserve them; unrelated apps' private data is not automatically migrated.

## Native Editor / Settings / About

1.0.2 covers the native About wordmark asset, About menus/tooltips, Editor/Project Settings titles, detached script/game/dock windows, native version buttons and a **BYG 1.0.3 / SHAKIL — OWNER & DEVELOPER** owner header. These source changes require actual fresh C++ compilation, not just Android Home/launcher changes.

The complete original Slipstream SVG remains unchanged. BYG, underline and BUILD YOUR GAME remain together. Faithful whole-source platform renders use separate white backing for the original black ink; no cropping/redrawing/retyping/recolouring is performed.

Actual `project.godot` formats, Godot 3/4 compatibility warnings, Godot Physics/backend identities, official documentation/API names and required upstream copyright/licences stay truthful. They are not the public app identity. Upstream contributions are not falsely attributed to BYG's owner.

## Real projects and archives

Open compatible local **project.godot folders**, import ordinary Godot source ZIP/BYG archives, and use **Files / Archives** for bounded extraction. ZIP/BYG works on Android 7+; 7z/TAR/TAR.GZ/TGZ/GZIP needs Android 8+. ZIP and BYG exports retain official project.godot and editable source/assets. No encrypted/RAR/PCK-recovery claims. See [FORMATS](FORMATS.md).

Archive extraction executes nothing, but opening a source project can run its editor plugins: open only trusted source. Save/close native buffers before applying AI proposals. Review source text for secrets and retain asset attribution before sharing.

## Feature boundaries

Real native ARM64 2D/3D editor; no demo game or bundled model weights. Simple provider-neutral Chat, optional custom agents/Team, bounded durable Memory, reviewed/scoped writes, backups/undo/journals, licensed free assets, static GLTF/GLB preview and optional OSS speech remain. Agent Mode is default OFF and roster changes renew consent. Paid/unknown assets, deletion/spending/publication still need separate decisions.

OSS speech engines/open voices are installed separately, or use your trusted compatible OSS server. Catalog/model lists do not prove inference entitlement. Matching game-export templates and compatible external tooling may be needed.

Source compilation, host Android tests and APK checks are **not** physical installation/native editor/GPU/TTS/provider certification. Follow [MOBILE-ACCEPTANCE](MOBILE-ACCEPTANCE.md) on your ARM64 phone and keep backups. Keep the established private BYG signing identity secure outside the Source ZIP; future updates require that same key.
