# BYG 1.0.0 — local memory and real project work

The independent application owns a fresh Android UID/data namespace. Its local chats, settings, credentials and journals are not shared with another app. Portable conversation/project imports are explicit user operations, not private-data migration.

Conversations are saved to atomic app-private disk archives before network requests and actual results/errors are archived before success UI. Reopening/searching/exporting/importing preserves real messages, drafts, notes and project task events. Prior-copy recovery is explicit. User-pinned notes and bounded exact older quotations supplement recent real turns; this is not unlimited or perfect model memory.

Limits remain explicit: 8 MiB/4,000 entries per conversation, bounded recent context, 4,000 pinned-note characters and request/context limits. A rejected oversized save does not silently delete prior history. Plain exported chat archives can contain private text even though saved API-key secrets are not intentionally exported.

## Project source

New projects live in **Internal storage/BYG/Projects** after the user grants Android file access. A manually chosen local project can be selected separately. The real runtime configuration is **project.godot**; approved AI text edits support it directly. `project.byg` is an optional alias to the same file, never a second independent target. Binary `.scn/.res` are handled by the native editor, not overwritten as generated text.

The actual model/proposal protocol carries full paths/content, approved hashes, target identity and real durable task events. File proposals do not imply execution. Existing source is writable only when it was shared in full with matching hashes. Path escape, hidden/protected/key/plugin/native-execution destinations, conflicts, duplicate aliases, unsupported binary replacement and editor-executed code are blocked by the writer.

Agent Mode OFF requires per-request context and complete-file review. ON grants only the bounded documented scope for the exact current model roster, project/context and peer-output sharing; roster changes renew consent. Both modes retain real hash conflicts, private backup/undo and durable phase journals. Fresh action UUIDs prevent replay. Deletion/spending/publication are not automatic tools.

Backups and action journals stay in the independent app's private storage. Recovery can inspect valid batches even if a shortcut preference is absent. Undo is conflict-checked text restoration, not arbitrary folder deletion. Save/close native editor buffers before applying AI changes so a later editor save cannot overwrite reviewed disk data.

Project import/export supports ordinary compatible Godot source ZIPs and BYG archives, preserving official `project.godot` and real files. Import creates a new collision-safe folder; it never overwrites an existing project. See [FORMATS](FORMATS.md). Opening a source project can run its editor plugins; extraction alone runs nothing.

Physical Android storage/Keystore/provider/GPU behavior still needs device acceptance. Do not infer real phone migration or inference entitlement from host fixtures.
