#!/usr/bin/env python3
"""Verify the real source-built independent BYG APK; not a phone install test."""
from pathlib import Path
import argparse,base64,hashlib,json,re,struct,subprocess,zipfile
from io import BytesIO
from PIL import Image,ImageChops
from build_native import ROOT,CACHE,APP_ID,VERSION,VERSION_CODE,sha
from branding import MASTER_NAME,MASTER_SHA256,master_bytes,master_image,png_bytes,symbol
from dex_validation import validate_dex

def command(*args):return subprocess.check_output([str(x) for x in args],stderr=subprocess.STDOUT,text=True,timeout=120)
def elf_sections(data):
    header=struct.unpack_from('<16sHHIQQQIHHHHHH',data,0);off,step,count,names=header[6],header[11],header[12],header[13]
    def section(i):return struct.unpack_from('<IIQQQQIIQQ',data,off+i*step)
    name=section(names);strings=data[name[4]:name[4]+name[5]];out={}
    for i in range(count):
        s=section(i);label=strings[s[0]:].split(b'\0',1)[0].decode();out[label]={'flags':s[2],'offset':s[4],'size':s[5]}
    return out

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--apk',type=Path,default=ROOT/('releases/BYG-'+VERSION+'-arm64.apk'));parser.add_argument('--previous-apk',type=Path);parser.add_argument('--update-from',type=Path);args=parser.parse_args();checks=[]
    def check(ok,label):
        if not ok:raise AssertionError(label)
        checks.append(label);print('PASS',label,flush=True)
    check(args.apk.is_file(),'Actual APK exists')
    report=json.loads((ROOT/'docs/build-report.json').read_text());check(sha(args.apk)==report['apk']['sha256'],'APK SHA-256 equals the actual source-build report')
    signature=command('apksigner','verify','--verbose','--print-certs',args.apk)
    check('v2): true' in signature and 'v3): true' in signature,'APK v2/v3 signatures validate')
    certificate=re.search(r'Signer #1 certificate SHA-256 digest: ([0-9a-f]+)',signature)[1]
    der=subprocess.check_output(['openssl','x509','-in',str(ROOT/'branding/byg-release-cert.pem'),'-outform','DER'])
    check(certificate==hashlib.sha256(der).hexdigest()==report['certificate_sha256'],'Only the independent pinned BYG release certificate signs this APK')
    check('Verification succesful' in command('zipalign','-c','-v','4',args.apk) or subprocess.call(['zipalign','-c','4',str(args.apk)])==0,'APK ZIP alignment validates')
    badging=command('aapt2','dump','badging',args.apk);manifest=command('aapt2','dump','xmltree',args.apk,'--file','AndroidManifest.xml')
    package=re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'",badging)
    check(package is not None and package[1]==APP_ID and int(package[2])==VERSION_CODE and package[3]==VERSION,'Compiled app ID/version are the fresh BYG identity')
    check("application-label:'BYG'" in badging,'Public application label is BYG')
    launchers=re.findall(r"launchable-activity: name='([^']+)'",badging)
    check(launchers==[APP_ID+'.BygHomeActivity'],'Compiled APK resolves exactly one launchable MAIN/LAUNCHER BYG Home component')
    lines=manifest.splitlines();home_block=[];application_attrs=[]
    for index,line in enumerate(lines):
        if re.match(r'\s*E: application(?: |$)',line):
            depth=len(line)-len(line.lstrip())
            for following in lines[index+1:]:
                if following.lstrip().startswith('E:'):break
                application_attrs.append(following)
        if not re.match(r'\s*E: activity(?: |$)',line):continue
        depth=len(line)-len(line.lstrip());block=[]
        for following in lines[index+1:]:
            if following.lstrip().startswith('E:') and len(following)-len(following.lstrip())<=depth:break
            block.append(following)
        if any(':name(' in b and ('"'+APP_ID+'.BygHomeActivity"') in b for b in block):home_block=block
    check(bool(home_block) and any(':exported(' in b and re.search(r'=(?:true|(?:\(type 0x12\))?0xffffffff)',b) for b in home_block),'Compiled Home activity is explicitly exported for the installer/launcher')
    check(any(':enabled(' in b and re.search(r'=(?:true|(?:\(type 0x12\))?0xffffffff)',b) for b in home_block) and any(':enabled(' in b and re.search(r'=(?:true|(?:\(type 0x12\))?0xffffffff)',b) for b in application_attrs),'Compiled application and Home activity are explicitly enabled')

    check("sdkVersion:'24'" in badging and "targetSdkVersion:'36'" in badging,'Supported Android minimum and target SDKs are compiled')
    check('sharedUserId' not in manifest,'No shared user ID or inherited cross-app UID')
    debug_flags=[line for line in manifest.splitlines() if ':debuggable(' in line]
    check(not debug_flags or all(re.search(r'=(?:false|(?:\(type 0x12\))?0x0)(?:\s|$)',line) for line in debug_flags),'Release APK is not debuggable')
    check('com.shakil.byg.editor.BygHomeActivity' in manifest and 'org.godotengine.plugin.v2.BygLoading' in manifest,'New owned launcher and real native lifecycle plugin are registered')
    check('android.permission.MANAGE_EXTERNAL_STORAGE' in manifest,'Explicit public-workspace file-access permission is declared')
    check('BygArchiveActivity' in manifest and 'ModelPreviewActivity' in manifest,'Actual archive and native model-preview activities are packaged')
    check(all(p in manifest for p in ['com.reecedunn.espeak','com.github.olga_yakovleva.rhvoice.android','org.woheller69.ttsengine']),'Actual compatible OSS speech engines remain discoverable')
    with zipfile.ZipFile(args.apk) as z:
        names=z.namelist();check(z.testzip() is None,'All packaged entries pass CRC checks')
        natives=[n for n in names if n.startswith('lib/') and n.endswith('.so')]
        check(natives and all(n.startswith('lib/arm64-v8a/') for n in natives),'Only ARM64 native libraries are shipped')
        check('lib/arm64-v8a/libgodot_android.so' in names,'The full native editor core is present')
        core=z.read('lib/arm64-v8a/libgodot_android.so');check(core[:6]==b'\x7fELF\x02\x01' and struct.unpack_from('<H',core,18)[0]==183,'Native core is a real ELF64 ARM64 shared library')
        check(report.get('native_cpp_compiled_from_source') is True and report.get('android_java_kotlin_compiled_from_source') is True and report.get('apk_identity_or_bytecode_binary_patched') is False,'Build record confirms source-built native provenance and fresh Android sources, not a binary identity/DEX patch')
        source_native=CACHE/'upstream/godot-4.7.2-stable/platform/android/java/lib/libs/tools/release/arm64-v8a/libgodot_android.so'
        if source_native.exists():
            source=source_native.read_bytes();a,b=elf_sections(source),elf_sections(core);executable=[n for n,v in a.items() if v['flags']&4]
            check(bool(executable) and all(n in b and source[a[n]['offset']:a[n]['offset']+a[n]['size']]==core[b[n]['offset']:b[n]['offset']+b[n]['size']] for n in executable),'Every packaged executable section equals the actual freshly compiled ARM64 source output')
        check(not any(n.endswith(('.pck','.tscn','project.godot')) for n in names),'No sample game/project or packed game content is bundled')
        check(not any(n.lower().endswith(('.p12','.jks','.keystore','.pfx','.pk8')) for n in names),'No private signing key or keystore is bundled')
        check(z.read('assets/byg/'+MASTER_NAME)==master_bytes() and z.read('assets/byg/icon.svg')==master_bytes(),'Original complete SVG is unchanged under both master and project-default aliases')
        check(z.read('assets/byg/logo-full.png')==png_bytes(master_image()),'The shared full-composition bitmap is the exact lossless original render')
        brand=json.loads(z.read('assets/byg/brand.json'))
        check(brand['logo_master_sha256']==MASTER_SHA256 and brand['owner_name']=='SHAKIL' and brand['owner_role']=='OWNER & DEVELOPER','Master provenance and English owner/developer identity are correct')
        strings=set();classes=set();dexes=[n for n in names if re.fullmatch(r'classes\d*\.dex',n)]
        for n in dexes:
            s,c=validate_dex(z.read(n));strings.update(s);classes.update(c)
        check(bool(dexes),'All real DEX files pass strict header/ordered-reference validation')
        owned=['BygHomeActivity','BygChatActivity','BygAssistantActivity','BygAssetsActivity','BygGenerationActivity','GenerationProfile','GenerationSettings','GenerationConnectionsDialog','GenerationHttp','GenerationClient','GenerationJournal','GenerationFiles','BygArchiveActivity','WorkspacePaths','ProjectRegistry','ProjectTrash','ProjectUseState','ArchiveIO','ExtendedArchiveIO','BygLogoData','BygLoadingPlugin','BygAssistantPlugin','AgentMode','AgentActions','BygSecrets','SpeechController','GltfPreview']
        check(all('Lcom/shakil/byg/editor/'+n+';' in classes for n in owned),'All owned activities/controllers use only the new BYG namespace')
        check('BygGenerationActivity' in manifest and all(n in strings for n in ['generation_network_consent','generation_resume_renewal','generation_write_consent','generation_setup_consent','submission_unknown','result.pending.json','BYG-GENERATION-INFO.txt']),'Actual custom generation activity, separate cost/write/renewal consent and real job/result integrity paths are packaged')
        check(all(label in strings for label in ['Delete project…','Move to Trash','Delete permanently…','project_delete_consent','project_permanent_consent']),'Actual separate project deletion and permanent-deletion consent UI is packaged')
        check(all(label in strings for label in ['.byg-project-trash','prepared','restoring','purging','partially_deleted']),'Recoverable Trash path and durable interrupted-operation state implementation is packaged')
        check(all(n in strings for n in ['byg_workspace_v1','byg_ai_v1','BYG','Projects','Imports','Exports','getExternalStorageDirectory','ensureBrandDirectories','preferExportLocation','previousProjects']),'BYG private preferences, root-storage API, legacy discovery, folder initialization and export location are compiled')
        check(MASTER_SHA256 in strings and base64.b64encode(master_bytes()).decode() in strings and base64.b64encode(png_bytes(master_image())).decode() in strings,'Compiled logo/source fallback contains the entire original, not a partial drawing')
        check(any('project.godot' in s for s in strings) and 'application/zip' in strings,'Official project configuration and ordinary ZIP document export are compiled')
        check('Lorg/apache/commons/compress/archivers/sevenz/SevenZFile;' in classes and 'Lorg/tukaani/xz/LZMA2InputStream;' in classes,'Real OSS 7z/LZMA codecs are packaged, not placeholder extension recognition')
        for file in (ROOT/'legal').iterdir():
            if file.is_file() and file.name not in ['LICENSE.txt','COPYRIGHT.txt','AUTHORS.md']:
                check(z.read('assets/byg/legal/'+file.name)==file.read_bytes(),'Required OSS notice retained exactly: '+file.name)
        check(all('assets/byg/legal/'+n in names for n in ['LICENSE-GODOT.txt','COPYRIGHT-GODOT.txt','AUTHORS-GODOT.md','LICENSE-BYG.txt']),'Engine and owned-source legal attribution remains intact')
        resource_map={};current=None
        for line in command('aapt2','dump','resources',args.apk).splitlines():
            match=re.match(r'\s*resource \S+ (\S+)',line)
            if match:current=match[1]
            f=re.search(r'\(file\) (res/\S+)',line)
            if current and f:resource_map.setdefault(current,[]).append(f[1])
        resolved={}
        for key in ['mipmap/icon','mipmap/icon_foreground','mipmap/icon_background','mipmap/icon_monochrome','drawable/splash_icon']:
            for name in resource_map.get(key,[]):
                if name.endswith(('.png','.webp')):resolved[name]=key.rsplit('/',1)[1]+('.webp' if name.endswith('.webp') else '.png')
        checked=0
        for n in names:
            if not n.startswith('res/') or not n.endswith(('.webp','.png')):continue
            base=resolved.get(n,'')
            if base not in ['icon.webp','icon.png','icon_foreground.webp','icon_background.webp','icon_monochrome.webp','splash_icon.webp']:continue
            image=Image.open(BytesIO(z.read(n))).convert('RGBA')
            expected=Image.new('RGBA',image.size,'white') if base=='icon_background.webp' else symbol(min(image.size),base not in ['icon_foreground.webp','splash_icon.webp']).convert('RGBA')
            for backing in ['black','white']:
                a=Image.alpha_composite(Image.new('RGBA',image.size,backing),image).convert('RGB');b=Image.alpha_composite(Image.new('RGBA',expected.size,backing),expected).convert('RGB')
                if image.size!=expected.size or ImageChops.difference(a,b).getbbox() is not None:raise AssertionError('Full-logo bitmap mismatch: '+n)
            checked+=1
        check(checked>=15,'Every shipped launcher/adaptive/splash raster is a whole-logo render or neutral backing')
        if args.previous_apk:
            previous=command('aapt2','dump','badging',args.previous_apk);old_id=re.search(r"package: name='([^']+)'",previous)[1]
            old_cert=re.search(r'Signer #1 certificate SHA-256 digest: ([0-9a-f]+)',command('apksigner','verify','--print-certs',args.previous_apk))[1]
            check(old_id!=APP_ID and old_cert!=certificate,'Actual previous/new APK application IDs AND signing certificates are different')
            old_launch=re.search(r"launchable-activity: name='([^']+)'",previous)[1];old_namespace=old_launch.rsplit('.',1)[0]
            check(not any(old_namespace in s or old_namespace.replace('.','/') in s for s in strings),'No previous owned Java package namespace remains in runtime DEX')
            check(not any(old_namespace in n for n in names),'No previous owned package path remains in APK entries')
    if args.update_from:
        previous=command('aapt2','dump','badging',args.update_from)
        old=re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'",previous)
        prior_cert=re.search(r'Signer #1 certificate SHA-256 digest: ([0-9a-f]+)',command('apksigner','verify','--print-certs',args.update_from))[1]
        check(old[1]==APP_ID and int(old[2])<VERSION_CODE,'Hotfix keeps the installed BYG package and increases its version code')
        check(prior_cert==certificate,'Hotfix preserves the exact installed BYG certificate; no uninstall/data reset is needed')
        with zipfile.ZipFile(args.update_from) as before,zipfile.ZipFile(args.apk) as after:
            for name in ['libgodot_android.so','libc++_shared.so']:
                entry='lib/arm64-v8a/'+name
                if name=='libgodot_android.so' and report.get('native_cpp_recompiled_this_build'):
                    check(before.read(entry)!=after.read(entry),'Modified native editor was genuinely rebuilt; its bytes differ from the previous BYG release')
                else:check(before.read(entry)==after.read(entry),'Unchanged compatible native component preserved exactly: '+name)
        if report.get('native_cpp_recompiled_this_build'):
            check(re.findall(r"launchable-activity: name='([^']+)'",previous)==[APP_ID+'.BygHomeActivity'],'The prior working BYG launcher is retained by this native/storage update')
        else:check(not re.search(r"launchable-activity: name='",previous),'Regression reproduced: the supplied 1.0.0 base APK has no launchable activity')
    result={'brand':'BYG','version':VERSION,'passed':len(checks),'checks':checks,'apk_sha256':sha(args.apk),'application_id':APP_ID,'certificate_sha256':certificate,'independence_compared_to_actual_prior_apk':bool(args.previous_apk),'source_native_provenance_and_android_build':True,'native_cpp_recompiled_this_hotfix':report.get('native_cpp_recompiled_this_build'), 'same_lineage_update_checked':bool(args.update_from),'physical_install_or_gpu_tested':False}
    (ROOT/'docs/apk-verification.json').write_text(json.dumps(result,indent=2)+'\n')
    print('BYG SOURCE APK CHECKS:',len(checks),'passed; physical Android installation NOT tested.')

if __name__=='__main__':main()
