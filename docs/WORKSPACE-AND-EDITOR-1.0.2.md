# BYG 1.0.2 — root workspace & native editor correction

**Update lineage:** `com.shakil.byg.editor`, version code 10002, same established BYG release certificate. Install over 1.0.0/1.0.1; do not uninstall or Clear data. This does not merge the app with a different package or import another app's keys/private data.

## Why the root BYG folder was absent

The previous implementation used **Documents/BYG**, not the shared-storage root. It created project/import directories only when an operation requested them, not immediately after permission. An internal-storage-root file-manager screenshot therefore did not show that nested folder. That screenshot was not evidence that the root location had already been implemented.

1.0.2 centralizes default paths at **Internal storage/BYG/Projects**, **BYG/Imports** and **BYG/Exports**. Home initializes/checks all three after a real access grant, both on resume (including the Android 11+ settings return) and the Android 7–10 runtime callback. The permission button is near the primary Home actions. Directory collisions, failures and read-only paths are visible; a file occupying a folder path is not overwritten. A manual Create / verify BYG folders action reruns the checks.

**No silent project migration:** prior Documents/BYG/Projects is scanned read-only alongside the selected workspace. Existing registered absolute paths are not pruned merely because storage is denied or temporarily unavailable. Custom workspace preferences remain selected. The explicit Use Internal storage / BYG workspace action changes the creation destination only, not existing project files.

The native Android project-manager default also resolves the shared-storage root explicitly. Missing/blank native default-path settings are filled without replacing an explicit user choice, including a previously selected Documents path. Restoring monochrome theme defaults preserves the chosen native folder. Private chat, key and journal storage stays private.

Android 8+ system save dialogs request BYG/Exports as their initial directory. This remains an explicit SAF save: an OEM may choose a different starting view, and the user's selected destination controls the final save. Android 7 has no supported initial-directory extra.

## Why native branding was incomplete

The native About dialog uses **editor/icons/Logo.svg**, not the toolbar's Godot.svg/GodotMonochrome.svg. That separate stock wordmark had not been replaced. Some literal About/settings/window strings were also missed, and ProjectManager lives at **editor/project_manager/project_manager.cpp**, not editor/project_manager.cpp.

The source patches now cover the actual About logo, About menus/tooltips, Editor/Project Settings titles, detached script/game/dock titles, native version buttons, ownership header, recovery/crash chrome, credits-roll thank-you text and Android Play-window label. The complete immutable Slipstream composition is used, with no crop/redraw/retyping/recolouring. Its SVG SHA-256 remains `5ed795c3ed544ff56de58b666733c679e2c7e292c6032b51f751b1a4db037fa8`.

**BYG 1.0.2 / SHAKIL — OWNER & DEVELOPER** is separate from the engine's true 4.7.2 compatibility identity. `project.godot`, Godot 3/4 conversion/version warnings, Godot Physics, actual upstream documentation/API identifiers and required contributor/third-party copyrights remain truthful. Upstream authors are not misattributed to BYG's owner.

These are native C++ changes: this release requires fresh native compilation, not reuse of 1.0.1's unchanged library or binary string patching. See the actual `build-report.json`, `native-branding-tests.json`, APK/launcher and Android host-test reports for completion/evidence. Source/compiled-payload checks are not a physical phone UI session; follow [MOBILE-ACCEPTANCE](MOBILE-ACCEPTANCE.md).
