#!/usr/bin/env python3
"""Prepare a source-built BYG native editor. No existing APK/native binary input."""
from pathlib import Path
import base64,hashlib,json,os,tarfile,shutil
from PIL import Image
from branding import ROOT,MASTER_SHA256,master_bytes,prepare_logo_assets,symbol,splash,png_bytes

UPSTREAM_SHA256='a18ce0ccec3ecc40b0dd6c4f5132ca934e9fb7c2979717940ff32aee1eb35481'
CACHE=Path(os.environ.get('BYG_BUILD_CACHE',Path.home()/'.cache/byg-build'))
SOURCE=CACHE/'upstream/godot-4.7.2-stable'

def put(path,data):
    path=Path(path);path.parent.mkdir(parents=True,exist_ok=True)
    if not path.is_file() or path.read_bytes()!=data:path.write_bytes(data)

def prepare_native(source=SOURCE):
    source=Path(source)
    prepared=ROOT/'native-source.tar.xz'
    if not source.exists() and prepared.is_file():
        lock=ROOT/'tools/native-source-lock.json'
        if lock.exists() and hashlib.sha256(prepared.read_bytes()).hexdigest()!=json.loads(lock.read_text())['sha256']:raise RuntimeError('Prepared BYG native source checksum mismatch')
        stage=CACHE/'prepared-source-extraction';stage.mkdir(parents=True,exist_ok=True)
        with tarfile.open(prepared) as tar:tar.extractall(stage,filter='data')
        source.parent.mkdir(parents=True,exist_ok=True);(stage/'native-source').rename(source)
        stage.rmdir()
    if not source.exists() and (ROOT/'native-source').is_dir():
        shutil.copytree(ROOT/'native-source',source)
    if not source.exists():
        from build_native import artifact
        archive=artifact('godot-source.tar.xz')
        assert hashlib.sha256(archive.read_bytes()).hexdigest()==UPSTREAM_SHA256
        with tarfile.open(archive) as tar:tar.extractall(source.parent,filter='data')
    prepare_logo_assets()
    # The master itself stays byte-identical. The native toolbar's logical size
    # stays 16px but its whole-logo backing is now 256px, without fixed binary
    # array limits or post-build byte substitution.
    png=png_bytes(symbol(256,True));encoded=base64.b64encode(png).decode('ascii')
    svg=('<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="16" height="16"><image width="16" height="16" xlink:href="data:image/png;base64,'+encoded+'"/></svg>').encode()
    for name in ['Godot.svg','GodotMonochrome.svg']:put(source/'editor/icons'/name,svg)
    for name in ['app_icon.png','splash.png']:
        p=source/'main'/name
        with Image.open(p) as image:w,h=image.size
        put(p,png_bytes(splash(w,h) if name=='splash.png' else symbol(w,True)))
    p=source/'version.py';s=p.read_text().replace('short_name = "godot"','short_name = "byg"').replace('name = "Godot Engine"','name = "BYG"');put(p,s.encode())
    # Never ship/reuse a shared game-export debug keystore. Defaults point to
    # an owner-configured/generated private BYG export key, not a bundled asset.
    p=source/'editor/file_system/editor_paths.cpp';s=p.read_text()
    s=s.replace('return "assets://keystores/debug.keystore";', 'return get_data_dir().path_join("keystores/byg-game-debug.keystore");')
    put(p,s.encode())
    p=source/'platform/android/export/export_plugin.h';s=p.read_text().replace('DEFAULT_ANDROID_KEYSTORE_DEBUG_USER = "androiddebugkey"','DEFAULT_ANDROID_KEYSTORE_DEBUG_USER = "byg-game-debug"');put(p,s.encode())
    p=source/'platform/android/export/export_plugin.cpp';s=p.read_text().replace('cn=Godot, ou=Godot Engine, o=Stichting Godot, c=NL','cn=SHAKIL, ou=BYG, o=BYG');put(p,s.encode())
    # Brand visible owned engine chrome, never copyright/attribution text.
    for rel in ['editor/editor_node.cpp','editor/gui/editor_about.cpp','editor/project_manager/project_manager.cpp']:
        p=source/rel
        if p.exists():
            s=p.read_text().replace('TTR("About Godot")','TTR("About BYG")').replace('TTRC("About Godot")','TTRC("About BYG")')
            put(p,s.encode())
    p=source/'editor/SCsub';s=p.read_text()
    old='    for target_cpp, sources in translation_targets.items():\n'
    new='    for target_cpp, sources in translation_targets.items():\n        # BYG ships English editor UI; project Unicode and runtime translations remain supported.\n        sources = []\n'
    if 'BYG ships English editor UI' not in s:s=s.replace(old,new)
    put(p,s.encode())
    from native_branding import apply_native_branding
    apply_native_branding(source)
    return source

if __name__=='__main__':print(prepare_native())
