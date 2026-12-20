# BYG 1.0.0 — licensed assets and static previews

The native asset browser uses original OSS client code, not a proprietary marketplace SDK. Built-in adapters support Sketchfab and Poly Haven, plus an explicitly configured compatible custom gateway. A hosted marketplace/API is not collectively claimed to be open source; only appropriately licensed assets may be imported.

Automatic free-asset workflows accept known **CC0** or **CC BY 4.0** metadata within explicit candidate/download/file/expanded-size/checksum/path bounds. Paid, private, unknown, NC/ND, unavailable and unverified items are not bypassed. Creator/source/licence/platform attribution is retained; game-user-visible CC BY credits are the game author's responsibility.

Agent Mode OFF retains individual download and import reviews. ON can perform the bounded, master-approved free-asset search/download/new-folder import scope without repeating every OFF-mode approval, but it does not remove licensing, size/path/checksum guards. Paid/unknown items and deletion/spending/publication still need separate decisions.

Tokens are separate Android-Keystore secrets bound to their service origin; they are not deliberately sent to model prompts or media hosts. Presigned media URLs do not receive unrelated API credentials. Failures, redirects, entitlement and incomplete inventories remain real visible errors, not fake connected/downloaded states.

## Custom gateway contract

A configured origin supplies bounded JSON from `GET /search?q=...&limit=12` and `GET /assets/{id}` with actual asset identity, name, source/author/licence, format, size/checksum where available and allowed media destinations. Exact origin/media-host approval and separate secret storage apply. This is a concrete compatible gateway contract, not automatic recognition of arbitrary vendor APIs from any key.

## Import and preview

Reviewed/approved files enter new per-asset folders through bounded staging and path/duplicate/link/archive guards. Existing source/scenes are not silently overwritten or executed. The automatic marketplace path remains stricter than user-directed generic archive tools; adding manual ZIP/7z/TAR extraction does not authorize arbitrary scripts in automatic asset imports.

The actual static glTF/GLB preview reads compatible geometry, node transforms, normals/UVs and supported base-colour textures, with orbit/pinch controls. Bounded meshes/buffers/decoded textures are enforced. Unsupported compression/sparse data/animation/advanced PBR are not replaced with a fake model or advertised as supported. Physical phone GPU/driver behavior is untested until device acceptance.

Manual Files / Archives creates **Documents/BYG/Imports** output folders; projects use **Documents/BYG/Projects**. See [FORMATS](FORMATS.md) for exact codec/size/platform support. No paid-asset purchase or publishing automation is introduced.
