# GitHub source upload and incremental updates

Repository: https://github.com/shakil603/BYG.game-engine

## What is stored here

- BYG 1.1.0 owned Android source, complete immutable Slipstream master/renders, build tools, tests, docs, and required legal notices.
- The complete prepared native source expanded under `native-source/`, not a nested source ZIP/TAR upload. The existing native preparation tool directly supports that directory.
- Pinned OSS dependency JARs already present in the audited source distribution are retained where required; they are not private app data or release APKs.
- No release APK/source archive, private keystore/password, user API key, phone data, screenshot, build cache, or new GitHub Actions workflow is added.

This is a source-only publication of the already verified 1.1.0 release, not a new Android build or proof of physical-device/live-provider compatibility. The separate Source ZIP's bytes remain unchanged. README's Git-layout note and the three repository-only metadata/guide files are the only differences from its expanded source files.

## Git text attributes and exact source preservation

The original native `.gitattributes` is unchanged. Git normally stores LF internally for 25 existing Windows/Visual Studio files and restores their CRLF endings on checkout. This is standard Git text handling, not an application-code edit. The publication audit checks these exact normalization-only exceptions, all other blob bytes, every executable mode, and every file in a fresh Git checkout against the expanded release source. The immutable SVG is byte-identical in both Git objects and the checkout. The provenance JSON lists these 25 paths/hashes.

## First clone (computer or Termux with Git installed)

```sh
git clone https://github.com/shakil603/BYG.game-engine.git
cd BYG.game-engine
```

The first full clone necessarily transfers the full source history. To reduce clone history later, `git clone --depth 1 ...` is optional; the native source is still substantial. Do not unzip and manually upload thousands of files in the website.

## Later updates

For a clean local checkout, fetch existing changes before editing:

```sh
git pull --ff-only origin main
# Edit the intended source files.
git status --short
git diff
# Replace the example paths with ONLY the files you intend to publish.
git add -- android/src/com/shakil/byg/editor/YourChangedFile.java docs/YourChangedGuide.md
git diff --cached --stat
git diff --cached
git commit -m "Describe the actual change"
git push origin main
```

Do not literally add the example filenames unless they exist. If you genuinely reviewed all changes, `git add -A` can be used instead, but inspect the staged diff first. `.gitignore` helps with common secrets/build outputs; it is not a secret detector. Never use `git add -f` for private keys or credentials. Ignored packaged OSS dependency files were explicitly audited during the initial import; normal application edits do not require forcing them.

Do not use `--force` to overwrite someone else's commits. If `git pull --ff-only` or push reports divergence, inspect and integrate the changes rather than deleting remote history. Repository authentication happens on GitHub/your credential manager; never put a personal token in source, a chat message or the Git remote URL.

## বাংলা — পরের বার পুরো ZIP নয়

একবার `git clone` করার পর সেই একই folder-এ কাজ করুন। আগে `git pull --ff-only origin main`, এরপর নিজের file edit, `git diff` দেখে নির্দিষ্ট file `git add`, তারপর `git commit` ও `git push origin main` করুন। Git বদলানো data পাঠাবে; APK/পুরো project ZIP আবার upload করতে হবে না। প্রথমবার সম্পূর্ণ native source পাঠানো/নামানো বড়ই হবে—incremental সুবিধাটি পরের update-গুলোতে।

API key, private signing key/password, `.env`, personal projects/chats বা screenshot কখনো commit করবেন না। GitHub public repository-তে দেওয়া file সবার জন্য দেখা যায়। আগে থেকে install করা BYG-তে update দিতে একই private signing key লাগবে; repository থেকে সেই key উদ্ধার করা যাবে না। নতুন identity দিয়ে বানানো APK আগের BYG-এর ওপর update হবে না।

## Build/signing

Use the requirements and build commands in the root README. The build environment is Linux x86-64 with substantial disk/RAM/time, Android SDK/NDK and pinned dependencies; this is not a claim that the full native build runs directly on a phone in Termux. No CI, deployment, remote billing, or auto-release action was enabled by this source upload.

The BYG release signing identity is intentionally absent. Keep the existing identity backed up privately; do not commit it to solve a signing error. BYG public certificate/fingerprint and required upstream OSS attribution are public metadata, not private keys.
