#!/usr/bin/env python3
"""Host Java + actual Godot integration tests. No sample project enters the APK."""
import argparse
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
import sys
from build_native import VERSION

# Android paths are UTF-8. Keep host JVM filesystem encoding consistent too;
# an unavailable en_US locale otherwise falls back to ASCII on fresh Linux hosts.
os.environ['LANG']='C.UTF-8'
os.environ['LC_ALL']='C.UTF-8'
ROOT=Path(__file__).resolve().parent.parent
CACHE=Path(os.environ.get('BYG_BUILD_CACHE',Path.home()/'.cache/byg-build'))

def run(*args,env=None):
    result=subprocess.run([str(a) for a in args],text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=120,env=env)
    print(result.stdout)
    if result.returncode:raise RuntimeError('Command failed: '+' '.join(str(a) for a in args))
    return result.stdout

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--godot',type=Path,default=CACHE/'linux/Godot_v4.7.2-stable_linux.x86_64');args=parser.parse_args()
    if not args.godot.is_file():raise RuntimeError('Pass --godot with an actual Godot 4.7.2 desktop editor executable. See README for the verified official download.')
    work=CACHE/'test-run';shutil.rmtree(work,ignore_errors=True);(work/'classes').mkdir(parents=True)
    run('javac','--release','8','-encoding','UTF-8','-d',work/'classes',ROOT/'android/src/com/shakil/byg/editor/ProjectFactory.java',ROOT/'android/src/com/shakil/byg/editor/ProjectBackup.java',ROOT/'tests/ProjectFactoryTest.java',ROOT/'tests/ProjectBackupTest.java')
    creation=run('java','-cp',work/'classes','ProjectFactoryTest',work/'projects',ROOT/'branding/icon.svg')
    backup=run('java','-cp',work/'classes','ProjectBackupTest',work/'backup')
    java_checks=re.findall(r'^PASS (.+)$',creation+'\n'+backup,re.M)
    folder=work/'config/godot';folder.mkdir(parents=True);custom=folder/'byg_theme.tres';custom.write_text((ROOT/'branding/byg_theme.tres').read_text())
    settings=folder/'editor_settings-4.7.tres';settings.write_text((ROOT/'branding/editor_settings-4.7.tres').read_text().replace('@BYG_THEME@',str(custom)).replace('@BYG_PROJECTS@',str(work/'projects')))
    env=os.environ.copy();env.update({'GODOT_SILENCE_ROOT_WARNING':'1','XDG_CONFIG_HOME':str(folder.parent),'XDG_DATA_HOME':str(work/'data'),'XDG_CACHE_HOME':str(work/'cache'),'BYG_TEST_THEME_PATH':str(custom)})
    version=run(args.godot,'--headless','--version',env=env).strip()
    if not version.startswith('4.7.2.'):raise RuntimeError('Use Godot 4.7.2 to validate the exact project/profile format.')
    native_checks=[]
    for kind,path in re.findall(r'^PROJECT_(\w+) (.+)$',creation,re.M):
        output=run(args.godot,'--headless','--editor','--path',path,'--import','--quit',env=env)
        if 'ERROR:' in output or 'SCRIPT ERROR:' in output:raise RuntimeError('Native editor import reported errors for '+kind)
        native_checks.append(kind+': native editor opens/imports the genuinely empty project')
        output=run(args.godot,'--headless','--path',path,'--script',ROOT/'tests/validate_engine.gd',env=env)
        if 'BYG_NATIVE_ENGINE_OK' not in output or 'ERROR:' in output:raise RuntimeError('Native runtime/resource validation failed for '+kind)
        native_checks.append(kind+': native 2D/3D, GDScript, physics, animation, GLTF and empty root validate')
    normalized=settings.read_text()
    for expected in ['interface/theme/color_preset = "Custom"','interface/theme/spacing_preset = "Spacious"','interface/theme/base_color = Color(0.045, 0.045, 0.045, 1)','interface/touchscreen/enable_touch_optimizations = true','interface/theme/custom_theme = "'+str(custom)+'"']:
        if expected not in normalized:raise RuntimeError('Native editor did not retain setting: '+expected)
    native_checks.append('Godot reads, retains and writes the monochrome/touch editor profile')
    result={'version':VERSION,'java_passed':len(java_checks),'java_checks':java_checks,'godot_host_version':version,'native_integration_passed':len(native_checks),'native_integration_checks':native_checks,'android_device_tested':False,'scope':'Host JVM tests + real Linux Godot editor/runtime integration. This does not certify Android UI, installation, GPU performance, touch or phone export.'}
    (ROOT/'docs/native-tests.json').write_text(json.dumps(result,indent=2,ensure_ascii=False)+'\n')
    print('JAVA:',len(java_checks),'passed | NATIVE GODOT:',len(native_checks),'passed | ANDROID DEVICE: not tested')

if __name__=='__main__':
    try:main()
    except Exception as e:print('Test failed:',e,file=sys.stderr);sys.exit(1)
