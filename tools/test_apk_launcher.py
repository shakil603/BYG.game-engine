#!/usr/bin/env python3
"""Parse real compiled APKs and exercise host Android launch-intent resolution."""
from pathlib import Path
import argparse,json,os,subprocess,xml.etree.ElementTree as ET
from build_native import ROOT,CACHE,VERSION

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--apk',type=Path,required=True);parser.add_argument('--baseline-apk',type=Path,required=True);args=parser.parse_args()
    command=['mvn','-B',f'-Dmaven.repo.local={CACHE/"chat-ui-maven"}','-f',str(ROOT/'tests/android-ui/pom.xml'),'-Dtest=LauncherApkVerification',f'-Dbyg.launcher.apk={args.apk.resolve()}',f'-Dbyg.launcher.baselineApk={args.baseline_apk.resolve()}','test']
    result=subprocess.run(command,cwd=ROOT,env={**os.environ,'LANG':'C.UTF-8','LC_ALL':'C.UTF-8'},timeout=300)
    if result.returncode:raise SystemExit(result.returncode)
    suite=ET.parse(ROOT/'tests/android-ui/target/surefire-reports/TEST-com.shakil.byg.editor.LauncherApkVerification.xml').getroot()
    assert suite.get('failures')=='0' and suite.get('errors')=='0' and suite.get('skipped')=='0' and int(suite.get('tests'))==8
    report={'version':VERSION,'tests_passed':8,'baseline_apk_sha256':__import__('hashlib').sha256(args.baseline_apk.read_bytes()).hexdigest(),'tests':[t.get('name') for t in suite.findall('testcase')],'actual_binary_apk_manifest_parsed':True,'parser':'Android framework PackageParser, APIs 24 and 28','resolver':'Host Android package manager with components/filters taken from the actual parsed APK; no synthetic ResolveInfo fixture','prior_working_launcher_preserved':True,'baseline_apk':args.baseline_apk.name,'real_version_code_upgrade_from_baseline':True,'new_apk_package_launch_intent_and_app_drawer_resolve':True,'resolved_intent_launches_production_home_widgets':True,'physical_phone_installation_or_launcher_tested':False}
    (ROOT/'docs/apk-launcher-tests.json').write_text(json.dumps(report,indent=2)+'\n')
    print('REAL APK MANIFEST + HOST ANDROID LAUNCHER:',8,'passed; physical phone NOT tested.')
if __name__=='__main__':main()
