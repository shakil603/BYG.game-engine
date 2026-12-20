#!/usr/bin/env python3
"""Real cold-store/archive/project-task/package round-trip tests. Not a phone or inference."""
import hashlib,json,os,re,shutil,subprocess
from pathlib import Path
from build_native import ROOT,CACHE,VERSION,dependency_classpath

def run(*args,env=None):
    p=subprocess.run([str(a) for a in args],stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,timeout=150,env=env or {**os.environ,'LANG':'C.UTF-8','LC_ALL':'C.UTF-8'})
    print(p.stdout)
    if p.returncode:raise RuntimeError('Memory/project command failed')
    return p.stdout

def main():
    work=CACHE/'memory-project-tests';shutil.rmtree(work,ignore_errors=True);(work/'classes').mkdir(parents=True)
    jar=dependency_classpath('/usr/share/java/com.android.json.jar')
    names=['ArchiveIO','ExtendedArchiveIO','ConversationStore','ConversationMemory','ProjectTask','BygProjectArchive','ProjectFactory','ProjectBackup','AiWorkspace','AiContext','ChatProtocol','AiProtocol','AgentConfig','AgentRunner','AiEndpoint','ProviderPreset','ApiConnection','ApiAdapter']
    run('javac','--release','8','-encoding','UTF-8','-cp',jar,'-d',work/'classes',*[ROOT/'android/src/com/shakil/byg/editor'/f'{n}.java' for n in names],ROOT/'tests/MemoryProjectsTest.java')
    output=run('java','-cp',str(work/'classes')+os.pathsep+str(jar),'MemoryProjectsTest',work/'data',ROOT/'branding/icon.svg')
    checks=re.findall(r'^PASS (.+)$',output,re.M)
    native=[];engine=CACHE/'linux/Godot_v4.7.2-stable_linux.x86_64'
    if engine.is_file():
        env={**os.environ,'GODOT_SILENCE_ROOT_WARNING':'1','XDG_DATA_HOME':str(work/'native-data'),'XDG_CONFIG_HOME':str(work/'native-config'),'XDG_CACHE_HOME':str(work/'native-cache')}
        for label,path in re.findall(r'^(ROUNDTRIP_PROJECT|AI_CREATED_PROJECT) (.+)$',output,re.M):
            result=run(engine,'--headless','--editor','--path',path,'--import','--quit',env=env)
            if 'ERROR:' in result or 'SCRIPT ERROR:' in result:raise RuntimeError('Real native project import failed: '+label)
            native.append(label+': real native editor opens/imports actual restored/generated project')
    report={'version':VERSION,'checks_passed':len(checks),'checks':checks,'real_linux_native_integration_checks':native,'actual_provider_inference':False,'physical_android_keystore_gpu_or_phone':False,'scope':'Actual disk writes/cold reopen/corruption recovery and exact recall, real existing/new project file writes and conflict-aware restore, portable .byg manifest mapping/import with legacy .byg compatibility, malicious package refusal. Host fixtures only; no universal never-forget claim.'}
    (ROOT/'docs/memory-project-tests.json').write_text(json.dumps(report,indent=2,ensure_ascii=False)+'\n')
    print('MEMORY/PROJECT:',len(checks),'passed; native round trips:',len(native),'; phone/inference NOT tested.')
if __name__=='__main__':main()
