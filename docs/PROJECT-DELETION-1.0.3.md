# BYG 1.0.3 — real saved-project deletion

## Cause and corrected actions

In 1.0.2, Home's **Remove from this list** changed recent-project preferences only. It deliberately did not remove `project.godot`, images, scripts or the saved folder. This was not actual file deletion. Shared Chat/Agents discovery could also rediscover a list-only removal.

1.0.3 retains that explicitly non-destructive command and adds a separate **Delete project…** command. Shared project pickers now honor deliberate list-only hide markers; explicitly opening/registering the folder again makes it available again.

## Delete from the original saved location

1. Save and close native editor/game windows, not just return to Home. Stop and wait for active Chat/Agents/asset work.
2. Home → the chosen project's **⋯ → Delete project…**.
3. Read the displayed **actual canonical saved folder path**. The whole folder is selected, including its project files, assets and import cache. Confirm the checkbox, then **Move to Trash**.
4. BYG atomically renames the selected project into an owned hidden Trash folder **beside that project**. The original saved folder really disappears; this is not just removal of its card. There is no recursive copy/delete fallback if rename fails.

Default example:

```
Before: Internal storage/BYG/Projects/My-World/
Trash:  Internal storage/BYG/Projects/.byg-project-trash/<entry-id>/project/
```

Custom and earlier Documents projects use their own actual parent, without automatic migration to the default workspace. Every first delete is recoverable; live Trash has **no automatic expiry**. This is a file move, not secure erasure. Trash is shared-storage data, not encrypted private storage.

Only the owned hidden Trash bucket receives `.nomedia`. BYG does not place it in other project/media roots, delete unrelated gallery rows, or clear a gallery app's data. The confirmed defect concerns the saved project directory; actual phone Photos/Gallery indexing has not been tested or diagnosed here.

## Restore or delete permanently

Home → top **Workspace options ⋯ → Project Trash — restore / delete permanently**. Choose the entry; both its original and actual Trash paths are visible.

- **Restore** moves the real files back and registers that original folder again. An occupied original file/directory/link causes a conflict, not an overwrite. Rename/move the occupant deliberately before trying again.
- **Delete permanently…** opens a separate irreversible confirmation with a disabled-until-checked button. Only that entry's remaining project payload is traversed and removed. This is not automatic, and Agent Mode is not granted a project-deletion tool.
- If permanent deletion stops part-way, some files may already be gone. Remaining files and the private phase record stay in Trash; the entry is marked as interrupted. Retry can remove the remaining payload. Restore cannot recover files already permanently removed.

Other projects, separate ZIP/BYG exports/copies, BYG's app-private conversation/API settings, AI backup/undo and action journals are not selected for deletion. A secret or unrelated file that a user deliberately put *inside the selected project folder* is still part of that whole selected folder; keep appropriate backups.

## Safety and recovery details

- Real `project.godot`, canonical directory and confirmation-time configuration fingerprint checks; no linked project root/config, protected workspace/storage/private-data root, or new deletion of a Trash payload.
- Owned bucket and per-entry identity markers. Existing unrelated reserved-path collisions are rejected without modifying their files. Permanent deletion never recursively follows directory symlinks; bounded traversal and per-parent revalidation stop unsafe/missing/unreadable paths.
- Synchronized transactions across manager instances. App-private current/previous atomic journals are written before moving files. A prepared record with an actual Trash payload remains recoverable after interruption, including the atomic-save previous-copy window. Home repairs only registry bookkeeping proven by that deliberate record and actual payload, not unrelated unavailable projects.
- Native activity lifecycle plus own-app task checks conservatively block open editor/game windows; activity pause is not closure. Chat/Agents/assets register busy state. Destroying a screen keeps the interlock until its real executor terminates. Home controls also remain locked when Home is recreated during a finishing Trash operation. These checks are not a hostile local-process filesystem sandbox.
- Stale reviewed AI proposals and asset imports require an actual existing project and cannot simply recreate a trashed folder through their normal preflight path.
- Bounded private journal: up to 1,000 tracked transactions. Only already completed transaction metadata with no payload may be retired to make room. Live or unavailable Trash records are not silently expired.
- Directory mount/permission failures and rename failure are errors, not false success. A metadata-update failure after a successful move/restore is explicitly reported as files moved/restored, with the recovery record kept.

**Update, do not uninstall or Clear data.** Same package `com.shakil.byg.editor`, established BYG release signer, version **1.0.3 / 10003**. Uninstall/Clear data loses the app-private recovery index, even if shared Trash files remain. Each owned entry also contains a plain `RESTORE.txt` path reminder for manual recovery; the app never trusts that public text as authorization. If manual recovery is necessary, back up the entire entry first, show hidden files in a file manager, and move only the payload project folder to its recorded unoccupied original location. Never overwrite another project or delete the BYG root as a shortcut.

## Evidence and remaining device check

`project-trash-tests.json` records actual disposable-host-filesystem operations; `android-chat-ui-tests.json` records real Android Home widgets with real disposable file moves. UI native-lifecycle tests use a test-only Activity stand-in, not the C++ editor. No existing user project is moved/deleted during development.

The new app/native version is compiled into the signed ARM64 APK. The complete source package includes the production implementation and reproducible tests. See `VALIDATION.md` and the JSON reports for completed build/test evidence. **No physical phone install, native renderer/GPU session or phone gallery-app test is claimed.** Use disposable phone projects for the checklist in `MOBILE-ACCEPTANCE.md` before relying on the feature for important work.
