#!/usr/bin/env bash
# BYG: source-built native C++ and Android app, OSS tools only.
set -euo pipefail
cd "$(dirname "$0")/.."
if [ "$(id -u)" = 0 ]; then SUDO=; else SUDO=sudo; fi
$SUDO apt-get update -qq
$SUDO apt-get install -y --no-install-recommends openjdk-21-jdk-headless python3-venv python3-pip build-essential pkg-config git unzip zip apksigner zipalign aapt dexdump libandroid-json-java maven libdeflate0 espeak-ng libcairo2 libfreetype6 libfontconfig1
CACHE="${BYG_BUILD_CACHE:-$HOME/.cache/byg-build}"
python3 -m venv "$CACHE/venv"
"$CACHE/venv/bin/pip" install -r requirements-build.txt
"$CACHE/venv/bin/python" tools/prepare_native.py
"$CACHE/venv/bin/python" tools/install_toolchain.py
"$CACHE/venv/bin/python" tools/fetch_deps.py
printf '\nReady: %s/venv/bin/python tools/build_native.py --jobs 1\n' "$CACHE"
