#!/usr/bin/env python3
"""Regress the real repeat-build launcher-loss bug using pure manifest fixtures."""
from pathlib import Path
import json,tempfile,unittest,xml.etree.ElementTree as ET
from android_manifest import A,APP_ID,HOME,OWNED,configure_manifest,launcher_components
from build_native import ROOT,VERSION

BASE='''<manifest xmlns:android="http://schemas.android.com/apk/res/android"><application><activity android:name=".GodotEditor" android:exported="true"/><activity-alias android:name=".ProjectManager" android:targetActivity=".GodotEditor"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity-alias></application></manifest>'''

class ManifestPreparationTests(unittest.TestCase):
    def setUp(self):self.tmp=tempfile.TemporaryDirectory();self.path=Path(self.tmp.name)/'AndroidManifest.xml';self.path.write_text(BASE)
    def tearDown(self):self.tmp.cleanup()
    def root(self):return ET.parse(self.path).getroot()
    def home(self):return next(a for a in self.root().find('application').findall('activity') if a.get(A+'name')==HOME)
    def check_launcher(self):
        root=self.root();launchers=launcher_components(root);self.assertEqual(1,len(launchers));self.assertEqual(HOME,launchers[0].get(A+'name'));self.assertEqual('true',launchers[0].get(A+'exported'));self.assertEqual('true',launchers[0].get(A+'enabled'));self.assertEqual('true',root.find('application').get(A+'enabled'))
    def test_initial_preparation_creates_one_enabled_exported_launcher(self):configure_manifest(self.path);self.check_launcher()
    def test_second_preparation_keeps_launcher(self):configure_manifest(self.path);configure_manifest(self.path);self.check_launcher()
    def test_ten_repeated_passes_are_byte_identical(self):
        configure_manifest(self.path);first=self.path.read_bytes()
        for _ in range(10):configure_manifest(self.path);self.assertEqual(first,self.path.read_bytes());self.check_launcher()
    def test_repairs_actual_bug_state_existing_home_without_intents(self):
        root=self.root();app=root.find('application');ET.SubElement(app,'activity',{A+'name':HOME,A+'exported':'false'});ET.ElementTree(root).write(self.path);configure_manifest(self.path);self.check_launcher()
    def test_repairs_disabled_application_and_home(self):
        configure_manifest(self.path);root=self.root();root.find('application').set(A+'enabled','false');self.home();home=next(a for a in root.find('application').findall('activity') if a.get(A+'name')==HOME);home.set(A+'enabled','false');ET.ElementTree(root).write(self.path);configure_manifest(self.path);self.check_launcher()
    def test_duplicate_home_declarations_collapse(self):
        root=self.root();app=root.find('application');ET.SubElement(app,'activity',{A+'name':HOME});ET.SubElement(app,'activity',{A+'name':HOME});ET.ElementTree(root).write(self.path);configure_manifest(self.path);self.check_launcher();self.assertEqual(1,sum(a.get(A+'name')==HOME for a in self.root().find('application').findall('activity')))
    def test_other_owned_activities_stay_private(self):
        configure_manifest(self.path)
        for a in self.root().find('application').findall('activity'):
            if a.get(A+'name')!=HOME:self.assertEqual('false',a.get(A+'exported'))
    def test_old_aliases_do_not_create_duplicate_launcher_entries(self):configure_manifest(self.path);self.assertEqual([],self.root().find('application').findall('activity-alias'));self.check_launcher()
    def test_tts_query_remains_single_and_actual_packages_are_present(self):
        for _ in range(5):configure_manifest(self.path)
        queries=self.root().find('queries');self.assertEqual(1,sum(x.get(A+'name')=='android.intent.action.TTS_SERVICE' for intent in queries.findall('intent') for x in intent.findall('action')));self.assertTrue(any(x.get(A+'name')=='com.reecedunn.espeak' for x in queries.findall('package')))
    def test_mutated_missing_launcher_state_is_detected(self):
        configure_manifest(self.path);root=self.root();home=next(a for a in root.find('application').findall('activity') if a.get(A+'name')==HOME)
        for intent in list(home.findall('intent-filter')):home.remove(intent)
        home.set(A+'exported','false');self.assertEqual([],launcher_components(root))

if __name__=='__main__':
    suite=unittest.defaultTestLoader.loadTestsFromTestCase(ManifestPreparationTests);result=unittest.TextTestRunner(verbosity=2).run(suite)
    if not result.wasSuccessful():raise SystemExit(1)
    (ROOT/'docs/launcher-preparation-tests.json').write_text(json.dumps({'version':VERSION,'tests_passed':result.testsRun,'real_repeat_preparation_regression':True,'actual_binary_apk_checked_separately':True,'physical_phone_tested':False},indent=2)+'\n')
