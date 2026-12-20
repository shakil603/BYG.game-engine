#!/usr/bin/env python3
"""Run real JVM tests of the editor-only loading completion policy, not Android UI."""
import json
import os
from pathlib import Path
import re
import shutil
import subprocess
from build_native import ROOT,CACHE,VERSION


def main():
    work=CACHE/'loading-policy-tests';shutil.rmtree(work,ignore_errors=True);work.mkdir(parents=True)
    env=os.environ.copy();env.update({'LANG':'C.UTF-8','LC_ALL':'C.UTF-8'})
    subprocess.run(['javac','--release','8','-encoding','UTF-8','-d',str(work),str(ROOT/'android/src/com/shakil/byg/editor/EditorLoadingState.java'),str(ROOT/'android/src/com/shakil/byg/editor/BygBrand.java'),str(ROOT/'tests/EditorLoadingStateTest.java')],env=env,check=True)
    output=subprocess.run(['java','-cp',str(work),'EditorLoadingStateTest'],env=env,check=True,stdout=subprocess.PIPE,text=True).stdout;print(output)
    checks=re.findall(r'^PASS (.+)$',output,re.M);assert len(checks)==20
    (ROOT/'docs/loading-policy-tests.json').write_text(json.dumps({'version':VERSION,'passed':len(checks),'checks':checks,'real_jvm_execution':True,'android_ui_or_gpu_executed':False,'scope':'Synchronized host/renderer lifecycle policy only, plus exact branding constants. Static assets and actual upstream plugin ABI are checked separately in APK verification.'},ensure_ascii=False,indent=2)+'\n')


if __name__=='__main__':main()
