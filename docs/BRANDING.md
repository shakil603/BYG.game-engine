# BYG identity and immutable artwork

**BYG — SHAKIL, OWNER & DEVELOPER.**

- Application ID and all owned Android Java classes: `com.shakil.byg.editor`.
- Version 1.0.3 / code 10003. Independent RSA release certificate; public fingerprint is recorded in actual build/verification reports and `branding/byg-release-cert.pem`.
- Private app settings/memory/API keys/journals have BYG-owned names and a separate Android UID. No private-data migration from another app, shared user ID, debug-signing fallback or old signing certificate is used.
- Public project files: `Internal storage/BYG/Projects`; manual imports: `Internal storage/BYG/Imports`, subject to explicit Android permission. Actual source filenames remain compatible with official Godot formats.
- Source workspace/distribution and owned classes/resources/tools are BYG-branded. Real Godot APIs, file-format identifiers and required third-party attribution retain their technical/legal names; those do not establish the application's Android identity.

## Original logo

`12-BYG-Slipstream.svg`, **3,064 bytes**, SHA-256 **5ed795c3ed544ff56de58b666733c679e2c7e292c6032b51f751b1a4db037fa8**.

The whole original is unchanged, including BYG lettering, the sweeping underline and BUILD YOUR GAME. No crop/trim, redraw/retyping, recolour, symbol-only extraction or layout change is allowed. Original full SVG data is included in the app/source; a changed master hash fails the asset builder.

Android and native bitmap contexts render the entire original source proportionally. Black original ink uses separate white display backing without inserting a rectangle or altered colour into the SVG. Android legacy/adaptive/system splash, Home, editor loading, native application/startup/toolbar and default new-project logo contexts share the complete composition. The logical native toolbar display is 16px with a 256px full-logo backing; the full source is not forced into small fixed-size binary arrays.

No old application APK/core/artwork-array rewrite is used. All native artwork inputs are applied before native source compilation. Required owned/third-party code/artwork licence information is retained. No worldwide name/trademark clearance is asserted.

Private signing material stays outside this source project. The original artwork remains the cross-platform master; this release builds Android, not unbuilt desktop/web/store deployments.

## Native editor coverage (1.0.2)

The native About dialog uses editor/icons/Logo.svg, separately from the toolbar icons. That actual wordmark asset now contains a lossless complete-master render. About includes BYG 1.0.3 and SHAKIL — OWNER & DEVELOPER above untouched upstream credits. Native Settings/Project Settings titles, About entries/tooltips, detached script/game/dock titles, recovery/crash chrome, version buttons and the Android Play-window label are audited. True technical names and official documentation/version/format warnings are not globally replaced. See native-branding-source-audit.json and native-branding-tests.json for source/compiled evidence and honest device-test limits.
