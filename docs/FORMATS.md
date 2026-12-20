# BYG project/resource/archive formats

## Editable Godot 4 projects

Use **Open project.godot folder** for a real local filesystem folder containing `project.godot`. Opening only one document-provider URI does not grant access to all sibling assets; choose its containing local folder and grant the required Android file access. Cloud-only folders must first be copied to local storage.

Compatible Godot 4 scene/resource/script formats are handled by the actual native editor: `.tscn`, `.scn`, `.tres`, `.res`, `.gd`, shaders and standard engine-supported assets. AI review can modify approved text files and the real `project.godot`; it does not pretend binary `.scn/.res` files are editable text. An optional `project.byg` assistant alias resolves to the same configuration and cannot target that file twice in one proposal.

Older engine projects require a separate conversion step. Unsupported future/native-extension/editor-plugin environments are not magically made compatible. Importing copies source data only; **opening a project can execute its editor plugins**, so open trusted projects only.

## Portable project archives

Both **ZIP** and **BYG** exports are standard ZIP containers containing real project source/assets and the official `project.godot` filename. A BYG-only renamed configuration is not required. Import accepts an ordinary project ZIP and recognizes a sole `project.byg` text configuration when supplied in a BYG archive, converting only that new imported copy to `project.godot`.

Project import requires one unambiguous compatible configuration. Multiple projects, invalid configuration versions, traversal or secrets are refused rather than selecting/overwriting an existing project. A harmless outer wrapper can be lifted when it has no siblings; otherwise legal/readme/other archive data is retained. Existing project folders are not mass-renamed or overwritten.

## Manual Files / Archives tools

| Container | Import/extract | Save/export |
|---|---|---|
| ZIP / BYG | Android 7+, standard stored/Deflate ZIP data | Standard ZIP or BYG source archive |
| 7z | Android 8+, actual OSS LZMA codecs, 64 MiB decoder-memory cap | Extracted content can be saved as ZIP |
| TAR | Android 8+, regular files/directories | Extracted content can be saved as ZIP |
| TAR.GZ / TGZ | Android 8+, detected from actual compressed content | Extracted content can be saved as ZIP |
| GZIP | Android 8+, a single uncompressed file unless it contains TAR | Extracted content can be saved as ZIP |

Encrypted archives, RAR and PCK source recovery are not advertised. ZIP methods outside the platform's supported set produce a real error; an extension is not proof that its codec exists. PCK resources are not equivalent to editable source projects and were not selected for this release.

Safety limits: 512 MiB compressed input, 128 MiB for 7z, 4 MiB 7z next-header cap, 512 MiB per expanded file, 2 GiB total expanded data, 50,000 entries, depth 64, bounded names and a 20-minute/cancellation guard. Actual output and declared sizes are checked. Cache/OS metadata is skipped, while known signing/export credential files are refused. Links/devices/deletion/reparse entries are not created. Case/Unicode-normalization collisions, absolute paths, backslashes, drive/ADS paths and traversal are rejected.

Extracting creates a new folder under **Internal storage/BYG/Imports**; project import uses **Internal storage/BYG/Projects**. Failed/cancelled staging is cleaned up. Nothing is executed during extraction. Output ZIPs omit recognized caches/signing credentials, but ordinary source files can still contain sensitive text—review before sharing.

Required OSS codec notices are shipped in `assets/byg/legal`; the exact dependency versions/checksums are in `tools/archive-deps-lock.json`.
