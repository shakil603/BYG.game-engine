# BYG 1.0.1 — installed but OPEN disabled / no app-drawer icon

> Historical 1.0.1 analysis and evidence. Current release 1.0.3 retains this launcher fix, recompiles native C++ with truthful current BYG branding/version, and compares actual APK launch resolution against the working 1.0.2 baseline. The unchanged-native reuse described below applies only to 1.0.1.

## Confirmed cause

The delivered 1.0.0 APK installed, but its compiled manifest had no MAIN/LAUNCHER activity. Its prepared source likewise declared the existing `BygHomeActivity` as `exported=false` without an intent filter.

The build-preparation function removed intent filters and set every activity private on each pass. It then skipped adding an owned activity if that activity already existed. The first pass created Home correctly; later passes removed its launcher filter and never restored it. Host widget tests constructed activities directly, and the previous APK checks only checked that the class/plugin names appeared; those tests did not prove a launch intent could resolve. This was a build-script defect, not a storage-permission or user-phone error.

## Correction

`tools/android_manifest.py` now canonicalizes every owned activity on every preparation pass, including already existing ones. It guarantees exactly one enabled/exported BYG Home component with ACTION_MAIN and CATEGORY_LAUNCHER. The application is explicitly enabled. Other owned activities remain private; discovery/plugin declarations are deduplicated. Repeating preparation does not remove the launcher.

The actual compiled APK must now pass mandatory launcher gates: AAPT resolves the launchable Home activity, its compiled exported/enabled attributes are true, and the application is enabled. Source-unit tests cover the actual broken state, repeated/duplicate/disabled inputs and deliberate launcher mutation. Full preparation is repeated separately, not just the small XML function.

The APK-level host suite parses both real binary APK manifests with Android's framework PackageParser (APIs 24/28). Components and intent filters from those parsed APKs are registered with the host package manager; no synthetic ResolveInfo fixture is substituted. It checks the old APK has no launch intent, the fixed APK resolves exactly one app-drawer/launch entry, and that resolved intent starts the actual production Home widgets. These are host framework checks, not an actual physical phone installation.

## Safe update / scope

- Same application ID: `com.shakil.byg.editor`.
- Same existing BYG release certificate, not another new key.
- Higher version: 1.0.1 / 10001.
- Install over the installed BYG 1.0.0. **Do not uninstall or Clear data.** This does not change the application's separation from another package/brand lineage.
- Settings, credentials, projects, formats, agent/speech/asset features and the complete original Slipstream SVG are not redesigned or reset.
- The already source-built BYG native core and C++ runtime are reused **byte-for-byte unchanged**, with the baseline signed APK/build report verified. Android manifest/resources/Java/Kotlin are rebuilt and signed. A new C++/NDK compilation is not claimed for this manifest/Java hotfix. Default full-source builds remain available.

Physical confirmation on the affected device is still required. Open the corrected app after updating and report any subsequent crash/error separately; the root cause above specifically explains missing OPEN/app-drawer entries.
