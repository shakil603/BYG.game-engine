#!/usr/bin/env python3
"""Build BYG 1.0 from pinned native C++ AND Android Java/Kotlin source.

Default builds compile the full native tree. An explicit launcher/Java hotfix may
reuse unchanged native bytes from a verified source-built BYG release; its Android
manifest/resources/Java are rebuilt. No binary identity or bytecode patching.
"""
from pathlib import Path
import argparse,hashlib,json,os,shutil,subprocess,sys,tarfile,urllib.request,zipfile
ROOT=Path(__file__).resolve().parent.parent
CACHE=Path(os.environ.get('BYG_BUILD_CACHE',Path.home()/'.cache/byg-build'))
APP_ID='com.shakil.byg.editor'
VERSION='1.1.0'
VERSION_CODE=10100
UPSTREAM='4.7.2-stable'
COMMIT='ed1daf0bf001b61586d9930840f2f1394092c079'
ARTIFACTS={
 'godot-source.tar.xz':('https://github.com/godotengine/godot/releases/download/4.7.2-stable/godot-4.7.2-stable.tar.xz','a18ce0ccec3ecc40b0dd6c4f5132ca934e9fb7c2979717940ff32aee1eb35481'),
 'android.jar':('https://raw.githubusercontent.com/Reginer/aosp-android-jar/8de63eed046f52fc76f9e4aae7a283768214e2e4/android-35/android.jar','60be6880d7b2b526d654460d4ce6fa81bf23efaa28b02d901d0b63a01ccf4671'),
 'r8.jar':('https://dl.google.com/dl/android/maven2/com/android/tools/r8/8.3.37/r8-8.3.37.jar','59753e70a74f918389cc87f1b7d66b5c0862932559167425708ded159e3de439'),
}

def sha(path):
    h=hashlib.sha256()
    with Path(path).open('rb') as f:
        while b:=f.read(1024*1024):h.update(b)
    return h.hexdigest()

def artifact(name):
    url,expected=ARTIFACTS[name];CACHE.mkdir(parents=True,exist_ok=True)
    candidates=[ROOT/'upstream/godot-4.7.2-stable.tar.xz',CACHE/'godot-4.7.2-stable.tar.xz'] if name=='godot-source.tar.xz' else []
    for p in candidates+[CACHE/name]:
        if p.is_file() and sha(p)==expected:return p
    p=CACHE/name;temporary=p.with_suffix(p.suffix+'.download')
    with urllib.request.urlopen(urllib.request.Request(url,headers={'User-Agent':'BYG-Source-Builder/1.0'}),timeout=180) as source,temporary.open('wb') as dest:shutil.copyfileobj(source,dest)
    if sha(temporary)!=expected:temporary.unlink();raise RuntimeError('Pinned artifact checksum mismatch: '+name)
    temporary.replace(p);return p

def dependency_classpath(*extra):
    from fetch_deps import PACKAGES
    files=[CACHE/'deps'/f'{name}-{version}.jar' for _,name,version in PACKAGES]
    if not all(p.is_file() for p in files):
        from fetch_deps import fetch
        files=fetch()
    return os.pathsep.join([str(p) for p in extra]+[str(p) for p in files])

def run(*args,env=None,cwd=None,log=None):
    print('+',' '.join(str(x) for x in args),flush=True)
    if log:
        with Path(log).open('w') as output:subprocess.run([str(x) for x in args],cwd=cwd,env=env,check=True,stdout=output,stderr=subprocess.STDOUT)
    else:subprocess.run([str(x) for x in args],cwd=cwd,env=env,check=True)

def native_command(jobs=1):
    return [CACHE/'venv/bin/scons','-j'+str(jobs),'platform=android','target=editor','arch=arm64','production=yes','store_release=yes','optimize=size','lto=none','debug_symbols=no','generate_android_binaries=no']

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--skip-native',action='store_true',help='Only reuse an already successful source compilation in this build cache, never a released APK.');parser.add_argument('--reuse-native-from',type=Path,help='Explicit manifest/Java hotfix: exact signed source-built BYG base APK, never an unrelated editor.');parser.add_argument('--base-build-report',type=Path);parser.add_argument('--jobs',type=int,default=1);parser.add_argument('--out',type=Path,default=ROOT/'releases/BYG-1.1.0-arm64.apk');args=parser.parse_args()
    from prepare_native import prepare_native
    from prepare_android import prepare_android
    from signing import identity
    from zip_compression import install
    source=prepare_native();sdk=CACHE/'sdk';env={**os.environ,'ANDROID_HOME':str(sdk),'ANDROID_SDK_ROOT':str(sdk),'BUILD_NAME':'byg','GRADLE_USER_HOME':str(CACHE/'gradle-cache'),'PATH':str(CACHE/'venv/bin')+os.pathsep+os.environ['PATH']}
    log=CACHE/'native-compile.log';reused=None
    if args.reuse_native_from:
        if args.base_build_report is None:raise RuntimeError('--base-build-report is mandatory for verified native reuse.')
        from reuse_native import restore
        reused=restore(args.reuse_native_from,args.base_build_report,source)
    else:
        if not args.skip_native:run(*native_command(args.jobs),cwd=source,env=env,log=log)
        if not log.is_file() or 'scons: done building targets.' not in log.read_text():raise RuntimeError('A successful complete C++ source build is required. Use explicit verified BYG native reuse only for a manifest/Java hotfix.')
    native=source/'platform/android/java/lib/libs/tools/release/arm64-v8a/libgodot_android.so'
    if not native.is_file():raise RuntimeError('Missing verified source-built native ARM64 output.')
    key,alias,sign_env,certificate=identity();prepare_android(source)
    env.update({k:v for k,v in sign_env.items() if k.startswith("BYG_")})
    env.update({'BYG_ANDROID_SIGN_KEYSTORE':str(key),'BYG_ANDROID_KEYSTORE_ALIAS':alias,'BYG_ANDROID_SIGN_PASSWORD':sign_env['BYG_KEYSTORE_PASSWORD']})
    gradle=CACHE/'gradle-8.11.1/bin/gradle';gradle_log=CACHE/'android-source-build.log'
    run(gradle,'--no-daemon','--max-workers=1','-Dorg.gradle.jvmargs=-Xmx512m -XX:MaxMetaspaceSize=320m','-Pkotlin.compiler.execution.strategy=in-process','-Pandroid.suppressUnsupportedCompileSdk=36',':editor:assembleAndroidRelease',cwd=source/'platform/android/java',env=env,log=gradle_log)
    candidates=list((source/'platform/android/java/editor/build/outputs/apk/android/release').glob('*.apk'))
    if len(candidates)!=1:raise RuntimeError('Expected one freshly built ARM64 editor APK, got '+str(candidates))
    # Recompress only the newly source-built APK; no bytecode/identity rewriting.
    install();unsigned=CACHE/'byg-unsigned.apk'
    with zipfile.ZipFile(candidates[0]) as original,zipfile.ZipFile(unsigned,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as out:
        for info in original.infolist():
            if info.filename.startswith('META-INF/') and info.filename.rsplit('/',1)[-1].upper().endswith(('.RSA','.SF','.MF','.DSA','.EC')):continue
            entry=zipfile.ZipInfo(info.filename,info.date_time);entry.compress_type=zipfile.ZIP_STORED if info.filename=='resources.arsc' else zipfile.ZIP_DEFLATED;entry._compresslevel=12 if info.filename.endswith('/libgodot_android.so') else 9;entry.external_attr=info.external_attr
            with original.open(info) as src,out.open(entry,'w',force_zip64=info.file_size>2**31) as dst:shutil.copyfileobj(src,dst,1024*1024)
    aligned=CACHE/'byg-aligned.apk';run('zipalign','-f','4',unsigned,aligned)
    args.out.parent.mkdir(parents=True,exist_ok=True)
    run('apksigner','sign','--ks',key,'--ks-key-alias',alias,'--ks-pass','env:BYG_KEYSTORE_PASSWORD','--key-pass','env:BYG_KEY_PASSWORD','--v4-signing-enabled','false','--out',args.out,aligned,env=sign_env)
    run('apksigner','verify','--verbose',args.out);run('zipalign','-c','4',args.out)
    from branding import MASTER_NAME,MASTER_SHA256
    report={'brand':'BYG','version':VERSION,'version_code':VERSION_CODE,'application_id':APP_ID,'certificate_sha256':certificate,'independent_application':True,'previous_app_data_or_keys_imported':False,'native_cpp_compiled_from_source':True,'android_java_kotlin_compiled_from_source':True,'existing_apk_or_binary_patch_input':bool(reused),'apk_identity_or_bytecode_binary_patched':False,'native_cpp_recompiled_this_build':not bool(reused),'native_reuse':reused,'native_build_command':None if reused else [str(x) for x in native_command(args.jobs)],'source_tar_sha256':ARTIFACTS['godot-source.tar.xz'][1],'source_commit':COMMIT,'source_native_sha256':sha(native),'compiled_object_files':0 if reused else sum(1 for _ in (source/'bin/obj').rglob('*.o*')),'swappy':'official checksum-pinned OSS static dependency; unchanged BYG source-build provenance','native_features':'full editor, English editor UI, 2D/3D, Vulkan and GLES3, Unicode project data, no bundled demo project','abi':['arm64-v8a'],'min_sdk':24,'target_sdk':36,'logo':{'file':MASTER_NAME,'sha256':MASTER_SHA256,'complete_original_unchanged':True},'project_workspace':'Internal storage/BYG/Projects, explicit storage permission; custom filesystem folder optional','archive_capabilities':{'zip_byg':'import/extract/export; official project.godot retained','extended':'7z/TAR/TAR.GZ/TGZ/GZIP extraction on Android 8+; export as ZIP','not_supported':['encrypted archives','RAR','PCK source recovery']},'apk':{'filename':args.out.name,'bytes':args.out.stat().st_size,'sha256':sha(args.out)},'android_lint_vital_run':False,'lint_note':'Lint analysis omitted on constrained build host; actual compilation, widget tests and signed-APK verification remain separate','custom_generation_api':{'protocol':'user-configured HTTP JSON POST/result mapping or binary output; same-origin async GET jobs','formats':['png','jpeg','webp','glb','gltf','gltf_zip'],'prompt_cost_consent_each_request':True,'separate_reviewed_no_overwrite_project_import':True,'device_keystore_bound_credentials':True,'automatic_agent_spending':False,'universal_arbitrary_api_compatibility_claimed':False,'live_generation_inference_tested':False},'physical_phone_or_gpu_tested':False}
    (ROOT/'docs/build-report.json').write_text(json.dumps(report,indent=2)+'\n')
    print('ANDROID SOURCE-BUILT BYG APK:',args.out,sha(args.out))

if __name__=='__main__':main()
