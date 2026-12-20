#!/usr/bin/env python3
"""Execute real bounded archive/project filesystem tests with the packaged OSS codecs."""
from pathlib import Path
import json,os,re,shutil,subprocess
from build_native import ROOT,CACHE,VERSION,dependency_classpath

def main():
    work=CACHE/'archive-acceptance';shutil.rmtree(work,ignore_errors=True);(work/'classes').mkdir(parents=True)
    cp=dependency_classpath('/usr/share/java/com.android.json.jar')
    names=['ArchiveIO','ExtendedArchiveIO','AiContext','AiWorkspace','BygProjectArchive','ProjectBackup','ProjectFactory']
    subprocess.run(['javac','-J-Xmx192m','--release','8','-encoding','UTF-8','-cp',cp,'-d',str(work/'classes'),*[str(ROOT/'android/src/com/shakil/byg/editor'/f'{n}.java') for n in names],str(ROOT/'tests/ArchiveFormatsTest.java')],check=True)
    output=subprocess.check_output(['java','-Xmx160m','-cp',str(work/'classes')+os.pathsep+cp,'com.shakil.byg.editor.ArchiveFormatsTest',str(work/'data')],stderr=subprocess.STDOUT,text=True,timeout=120)
    print(output);checks=re.findall(r'^PASS (.+)$',output,re.M);assert len(checks)==32
    (ROOT/'docs/archive-format-tests.json').write_text(json.dumps({'brand':'BYG','version':VERSION,'passed':len(checks),'checks':checks,'actual_oss_zip_7z_tar_gzip_codecs_executed':True,'actual_filesystem_import_export':True,'physical_android_tested':False},indent=2)+'\n')
if __name__=='__main__':main()
