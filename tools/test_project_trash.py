#!/usr/bin/env python3
"""Real scoped project Trash filesystem tests, using only fresh disposable cache fixtures."""
from pathlib import Path
import json,os,re,shutil,subprocess
from build_native import ROOT,CACHE,VERSION,dependency_classpath

def main():
    work=CACHE/'project-trash-tests';shutil.rmtree(work,ignore_errors=True);(work/'classes').mkdir(parents=True)
    cp=dependency_classpath('/usr/share/java/com.android.json.jar')
    names=['ProjectTrash','AiWorkspace','ConversationStore','ChatProtocol','AiContext','AiProtocol','ApiAdapter','ApiConnection','AiEndpoint','AgentConfig','ProviderPreset']
    command=['javac','--release','8','-encoding','UTF-8','-cp',cp,'-d',str(work/'classes')]+[str(ROOT/'android/src/com/shakil/byg/editor'/f'{n}.java') for n in names]+[str(ROOT/'tests/ProjectTrashTest.java')]
    subprocess.run(command,check=True,timeout=120)
    result=subprocess.run(['java','-Xmx128m','-cp',str(work/'classes')+os.pathsep+cp,'ProjectTrashTest',str(work/'data')],text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=120)
    print(result.stdout);result.check_returncode();checks=re.findall(r'^PASS (.+)$',result.stdout,re.M);assert len(checks)>=40
    report={'version':VERSION,'filesystem_checks_passed':len(checks),'checks':checks,'real_temporary_disk_rename_restore_permanent_delete_executed':True,'real_user_projects_touched':False,'android_phone_or_gallery_app_tested':False,'scope':'Same-parent atomic Trash move, no copy/delete fallback, durable private current/previous journals and crash-state recovery, path/root/config/symlink/owner guards, no-overwrite restore, separate bounded permanent tree deletion, partial error/retry, original-path recreation isolation, active writer checks and stale AI-draft refusal. Disposable host filesystem tests; not a hostile-local-process filesystem sandbox.'}
    (ROOT/'docs/project-trash-tests.json').write_text(json.dumps(report,indent=2)+'\n')
    print('PROJECT TRASH FILESYSTEM:',len(checks),'passed. Physical phone NOT tested.')
if __name__=='__main__':main()
