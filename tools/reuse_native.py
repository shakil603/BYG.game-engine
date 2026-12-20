#!/usr/bin/env python3
"""Reuse unchanged native output from a verified source-built BYG release.

For manifest/Java-only hotfixes, not a claim of a new C++ compilation. This does
not patch/reindex/reuse the old Android manifest, resources, DEX or signature.
"""
from pathlib import Path
import hashlib,json,re,shutil,subprocess,zipfile
from build_native import ROOT,APP_ID,sha

def restore(apk,base_report,source):
    apk=Path(apk);base_report=Path(base_report);source=Path(source)
    report=json.loads(base_report.read_text())
    if report.get('application_id')!=APP_ID or not report.get('native_cpp_compiled_from_source') or sha(apk)!=report['apk']['sha256']:raise RuntimeError('Native reuse requires the exact verified source-built BYG release and its actual build report.')
    signature=subprocess.check_output(['apksigner','verify','--print-certs',str(apk)],text=True,stderr=subprocess.STDOUT)
    actual=re.search(r'Signer #1 certificate SHA-256 digest: ([0-9a-f]+)',signature)[1]
    der=subprocess.check_output(['openssl','x509','-in',str(ROOT/'branding/byg-release-cert.pem'),'-outform','DER'])
    if actual!=report['certificate_sha256'] or actual!=hashlib.sha256(der).hexdigest():raise RuntimeError('Native base APK must retain the current BYG release certificate.')
    badging=subprocess.check_output(['aapt2','dump','badging',str(apk)],text=True)
    identity=re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'",badging)
    if identity[1]!=APP_ID:raise RuntimeError('Cannot reuse a native library from a different application lineage.')
    libraries={}
    with zipfile.ZipFile(apk) as z:
        for name in ['libgodot_android.so','libc++_shared.so']:
            path=source/'platform/android/java/lib/libs/tools/release/arm64-v8a'/name;path.parent.mkdir(parents=True,exist_ok=True)
            with z.open('lib/arm64-v8a/'+name) as src,path.open('wb') as dst:shutil.copyfileobj(src,dst)
            libraries[name]=sha(path)
    return {'source_built_byg_release_version':identity[3],'source_built_byg_release_code':int(identity[2]),'base_apk_sha256':sha(apk),'base_certificate_sha256':actual,'unchanged_native_libraries':libraries,'base_native_compiled_objects':report.get('compiled_object_files',0),'base_native_compile_command':report.get('native_build_command'),'cpp_recompiled_for_this_hotfix':False,'android_manifest_resources_and_java_kotlin_rebuilt':True}
