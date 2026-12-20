#!/usr/bin/env python3
"""Verify actual native chrome sources/assets, optionally the compiled ARM64 APK.

Source/ELF checks and a compatible Linux SVG loader are NOT phone screenshots.
"""
from pathlib import Path
from io import BytesIO
import argparse,base64,hashlib,json,re,zipfile,xml.etree.ElementTree as ET
from PIL import Image
from build_native import ROOT,VERSION,sha
from prepare_native import SOURCE
from native_branding import RULES,apply_native_branding
from branding import MASTER_SHA256,master_bytes,master_image


def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--apk',type=Path);p.add_argument('--baseline-apk',type=Path);a=p.parse_args();checks=[]
    def check(ok,message):
        if not ok:raise AssertionError(message)
        checks.append(message);print('PASS',message)
    for rel,rules in RULES.items():
        text=(SOURCE/rel).read_text()
        for old,new in rules:check(old not in text and new in text,'Native chrome: '+rel+' / '+new)
    check(hashlib.sha256(master_bytes()).hexdigest()==MASTER_SHA256,'Immutable complete Slipstream source is unchanged')
    root=ET.parse(SOURCE/'editor/icons/Logo.svg').getroot();image=root.find('{http://www.w3.org/2000/svg}image');encoded=image.get('{http://www.w3.org/1999/xlink}href').split(',',1)[1];raw=base64.b64decode(encoded);png=Image.open(BytesIO(raw)).convert('RGB')
    check(root.get('viewBox')=='0 0 960 560' and png.size==(960,560),'Native About Logo.svg includes the full original canvas, not a stock wordmark or crop')
    check(png.tobytes()==master_image().tobytes(),'Native About image is a lossless whole-master render, including underline/tagline')
    about=(SOURCE/'editor/gui/editor_about.cpp').read_text()
    check('String(U"BYG '+VERSION+r'\nSHAKIL — OWNER & DEVELOPER\n\n")' in about,'Native About has the actual BYG release and SHAKIL ownership header')
    check('Godot Engine contributors' in about and '2007-2014 Juan Linietsky, Ariel Manzur' in about,'Native About retains true upstream contributor copyrights')
    version=(SOURCE/'editor/gui/editor_version_button.cpp').read_text();check('main = "BYG '+VERSION+'";' in version and 'return "'+VERSION+'";' in version,'Native version buttons identify BYG app version rather than relabeling engine 4.7.2 as app version')
    settings=(SOURCE/'editor/settings/editor_settings.cpp').read_text();check('get_system_dir(OS::SYSTEM_DIR_DOCUMENTS, true).get_base_dir().path_join("BYG").path_join("Projects")' in settings,'Native Android default explicitly resolves shared-storage root/BYG/Projects')
    path=SOURCE/'editor/project_manager/project_manager.cpp';text=path.read_text();check('Godot 3.x' in text and 'Godot 4.x' in text and 'project.godot' in text,'Project-manager real Godot format/conversion warnings are retained')
    physics=(SOURCE/'editor/settings/editor_build_profile.cpp').read_text();check('Godot Physics (2D)' in physics and 'Godot Physics (3D)' in physics,'Real Godot Physics backend names are not deceptively rebranded')
    check('Open Godot online documentation.' in (SOURCE/'editor/script/script_editor_plugin.cpp').read_text(),'Actual upstream documentation link label stays truthful')
    target_paths=[SOURCE/x for x in RULES]+[SOURCE/'editor/icons/Logo.svg',SOURCE/'editor/gui/editor_version_button.cpp',SOURCE/'editor/settings/editor_settings.cpp',SOURCE/'editor/editor_log.cpp']
    before={str(x):sha(x) for x in target_paths};apply_native_branding(SOURCE)
    check(before=={str(x):sha(x) for x in target_paths},'Repeated native branding preparation is source-byte-idempotent')
    if a.apk:
        report=json.loads((ROOT/'docs/build-report.json').read_text())
        check(report['version']==VERSION and report['native_cpp_recompiled_this_build'] is True and report['native_reuse'] is None,'Actual release build record requires fresh C++ compilation, not unchanged-library reuse')
        with zipfile.ZipFile(a.apk) as apk:
            native=apk.read('lib/arm64-v8a/libgodot_android.so')
            # AGP normally strips debug/symbol sections while packaging. Compare
            # every allocated read-only/code section, not an unstripped-file SHA.
            from verify_apk import elf_sections
            built=SOURCE/'platform/android/java/lib/libs/tools/release/arm64-v8a/libgodot_android.so'
            source_native=built.read_bytes();source_sections=elf_sections(source_native);packaged_sections=elf_sections(native)
            check(hashlib.sha256(source_native).hexdigest()==report['source_native_sha256'],'The actual NDK output matches the recorded freshly compiled source-library SHA')
            immutable=[name for name,section in source_sections.items() if section['flags']&2 and not section['flags']&1]
            check('.text' in immutable and '.rodata' in immutable and all(name in packaged_sections and source_native[source_sections[name]['offset']:source_sections[name]['offset']+source_sections[name]['size']]==native[packaged_sections[name]['offset']:packaged_sections[name]['offset']+packaged_sections[name]['size']] for name in immutable),'Every allocated native code/read-only-data section equals the fresh source output after normal AGP debug-symbol stripping')
            for token in ['About BYG...','About BYG & Open-Source Credits','BYG Editor Settings','BYG Project Settings (project.godot)','Thank you for choosing BYG!','BYG '+VERSION+' - SHAKIL - OWNER & DEVELOPER']:
                check(token.encode() in native,'Compiled ARM64 editor contains '+token)
            check(('BYG '+VERSION+'\nSHAKIL — OWNER & DEVELOPER\n\n').encode('utf-32-le') in native,'Compiled native About ownership header exists as an actual UTF-32 C++ string')
            check(encoded.encode() in native,'Compiled native theme includes the complete new About logo image payload')
            resources=apk.read('resources.arsc');check('BYG Play window'.encode() in resources or 'BYG Play window'.encode('utf-16-le') in resources,'Compiled Android play-window label is BYG')
        if a.baseline_apk:
            with zipfile.ZipFile(a.baseline_apk) as old:check(hashlib.sha256(old.read('lib/arm64-v8a/libgodot_android.so')).hexdigest()!=hashlib.sha256(native).hexdigest(),'New native library genuinely differs from the previous BYG release because the native editor/version was rebuilt')
    result={'brand':'BYG','version':VERSION,'passed':len(checks),'checks':checks,'source_and_whole_logo_pixels_checked':True,'compiled_arm64_apk_checked':bool(a.apk),'normal_android_debug_symbol_stripping_accounted_for':bool(a.apk),'unchanged_master_sha256':MASTER_SHA256,'copyright_and_real_format_api_names_preserved':True,'physical_native_ui_tested':False}
    (ROOT/'docs/native-branding-tests.json').write_text(json.dumps(result,indent=2,ensure_ascii=False)+'\n');print('NATIVE BRANDING CHECKS:',len(checks),'passed; physical phone UI NOT tested.')
if __name__=='__main__':main()
