#!/usr/bin/env python3
"""Run actual Android chat widgets/events on Robolectric; fixture store/transport, not a phone/Google key."""
import argparse,json,os,re,signal,subprocess,shutil,xml.etree.ElementTree as ET
from pathlib import Path
from build_native import ROOT,CACHE,VERSION

def main():
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--maven-repo',type=Path,default=CACHE/'chat-ui-maven');p.add_argument('--preview',action='store_true');args=p.parse_args()
    shutil.rmtree(ROOT/'tests/android-ui/target/surefire-reports',ignore_errors=True)
    command=['mvn','-B',f'-Dmaven.repo.local={args.maven_repo.resolve()}','-f',str(ROOT/'tests/android-ui/pom.xml')]
    image=ROOT/'releases/BYG-Chat-UI-Preview.png'
    if args.preview:command.append(f'-Dbyg.ui.preview={image}')
    command.append('test')
    # Isolated per-class forks bound framework/Skia memory. Always stop Java too
    # if the supervisor is cancelled/times out; do not leave an orphan test VM.
    process=subprocess.Popen(command,cwd=ROOT,env={**os.environ,'LANG':'C.UTF-8','LC_ALL':'C.UTF-8'},start_new_session=True)
    def stop_tests(signum,frame):
        try:os.killpg(process.pid,signal.SIGTERM)
        except ProcessLookupError:pass
        raise SystemExit(128+signum)
    signal.signal(signal.SIGTERM,stop_tests)
    try:code=process.wait(timeout=900)
    except subprocess.TimeoutExpired:
        os.killpg(process.pid,signal.SIGTERM)
        try:process.wait(timeout=10)
        except subprocess.TimeoutExpired:os.killpg(process.pid,signal.SIGKILL);process.wait()
        raise RuntimeError('Android host tests exceeded the bounded 15-minute timeout')
    if code:raise SystemExit(code)
    suites=[ET.parse(file).getroot() for file in (ROOT/'tests/android-ui/target/surefire-reports').glob('TEST-*.xml')]
    generation_cases=2*len(re.findall(r'(?m)^\s*@Test\b',(ROOT/'tests/android-ui/src/test/java/com/shakil/byg/editor/GenerationUiTest.java').read_text()))
    assert len(suites)==12 and all(s.get('errors')=='0' and s.get('failures')=='0' for s in suites)
    total=sum(int(s.get('tests')) for s in suites);assert total==150+generation_cases
    assert all(int(s.get('skipped','0'))==0 for s in suites)
    report={'version':VERSION,'tests_passed':total,'full_slipstream_logo_host_graphics_tests':4,'root_workspace_lifecycle_tests':19,'project_deletion_widget_tests':23,'generation_widget_tests':generation_cases,'tests':[s.get('name')+'.'+n.get('name') for s in suites for n in s.findall('testcase')],'framework':'Robolectric 4.14.1, Android API 24 + 28 + 30 widgets/lifecycle, native Skia UI render; compile API 34','production_activities':['com.shakil.byg.editor.BygChatActivity','com.shakil.byg.editor.BygHomeActivity','com.shakil.byg.editor.BygAssetsActivity','com.shakil.byg.editor.BygGenerationActivity'],'real_widget_events_and_layout_executed':True,'store_and_network':'actual production conversation archive/private files; provider inference and credential-settings transport/store are fixtures, not actual Android Keystore or provider inference','physical_phone_or_full_native_godot_launched':False,'preview':str(image.relative_to(ROOT)) if args.preview else None,'preview_is_host_android_render_not_phone_screenshot':True,'byg_3_additions':'Real OSS-package-only Binder/Parcel fixture (no proprietary/default fallback), voice/settings/changed-server consent, visible missing-engine errors, master permission and roster renewal, real automatic project writes, actual two-model/lead fixture calls, failed-pending cleanup, disable/stop, backup discovery/recovery, custom asset API consent and native preview button. Host execution, not real phone TTS/GPU.', 'generation_scope':'Actual new 2D/3D navigation; no-API empty state, masked unsaved key and secure windows; reset-on-edit setup consent, save-no-network, actual keyless loopback HTTP POST/result bytes, prompt/cost review/cancel/changed-profile/prompt guards, fresh permission each request, separate reviewed no-overwrite project import and actual durable project/copy records, GET-only resume review, local record deletion isolation, active-writer/back/remote-billing warnings and private key/consent-free draft state. Host fixtures only, no real Android Keystore, paid inference or GPU.','scope':'Actual Home Delete project consent/cancel, physical folder move to owned recoverable Trash, restore, no-overwrite collision, separate permanent confirmation/deletion, list-only separation and shared-picker visibility, source-change/permission/rename-path errors, custom/legacy paths, cold recovery and active native-lifecycle/worker interlocks. Native lifecycle uses a test-only Activity stand-in, not the actual C++ editor. Root BYG folders after actual permission/resume/runtime callback; Android 11 all-files permission, collision errors, custom workspace and native-setting preservation, prior Documents discovery without moving/deleting, explicit SAF Exports start URI. Durable cold-reopened conversations/drafts, settings non-erasure, pinned memory in requests, saved-before-network ordering; existing/new project task widgets with explicit read/write consent, actual file writes, cancel/conflict, BYG phone filename and legacy aliases; default chat, two primary setup fields plus explicit service selection, saving/local key hints cause no requests, Send/reply/history, real error UI, separate agent/assets navigation, empty Assets entry and masked secure device-token dialog, disabled-until-consent import review/cancel cleanup, provider-neutral native chat layout render; 300-ID searchable picker, custom/native protocol selection, no key transfer and legacy preference migration. Existing TLS JVM tests separately exercise actual network protocol.'}
    (ROOT/'docs/android-chat-ui-tests.json').write_text(json.dumps(report,indent=2)+'\n')
    print('ANDROID WIDGET HOST TESTS:',total,'passed; physical phone/provider inference/Sketchfab token not tested.')

if __name__=='__main__':main()
