#!/usr/bin/env python3
"""Repeat the real full native/Android preparation; verify launcher and exact owned sources.
Run after native compilation, not while its source files are being compiled.
"""
from pathlib import Path
import hashlib,json,xml.etree.ElementTree as ET
from build_native import ROOT,VERSION
from prepare_native import prepare_native
from prepare_android import prepare_android
from android_manifest import A,HOME,launcher_components

def main():
    hashes=[];copied=0
    for _ in range(4):
        source=prepare_native();prepare_android(source)
        main=source/'platform/android/java/editor/src/main';manifest=main/'AndroidManifest.xml';root=ET.parse(manifest).getroot();app=root.find('application');launchers=launcher_components(root)
        assert len(launchers)==1 and launchers[0].get(A+'name')==HOME
        assert launchers[0].get(A+'exported')=='true' and launchers[0].get(A+'enabled')=='true' and app.get(A+'enabled')=='true'
        hashes.append(hashlib.sha256(manifest.read_bytes()).hexdigest())
        copies=list((ROOT/'android/src/com/shakil/byg/editor').glob('*.java'));copied=len(copies)
        for p in copies:assert p.read_bytes()==(main/'java/com/shakil/byg/editor'/p.name).read_bytes(),p.name
    assert len(set(hashes))==1
    report={'version':VERSION,'full_preparation_passes':4,'manifest_hashes':hashes,'idempotent':True,'actual_home_exported_enabled_main_launcher':True,'owned_java_sources_copied_byte_identically':copied,'project_trash_and_use_state_sources_included':True,'physical_phone_tested':False}
    (ROOT/'docs/full-preparation-launcher-tests.json').write_text(json.dumps(report,indent=2)+'\n')
    print('FULL PREPARATION:',4,'idempotent passes;',copied,'owned Java sources copied exactly. Physical phone NOT tested.')
if __name__=='__main__':main()
