#!/usr/bin/env python3
"""Real native text/binary Godot resource generation, archive roundtrip and reload."""
from pathlib import Path
import hashlib,json,os,re,shutil,subprocess,zipfile
from build_native import ROOT,CACHE,VERSION,dependency_classpath

def main():
    work=CACHE/'native-format-acceptance';shutil.rmtree(work,ignore_errors=True);project=work/'Source';project.mkdir(parents=True);classes=work/'classes';classes.mkdir()
    (project/'project.godot').write_text('config_version=5\n[application]\nconfig/name="BYG Native Formats"\n')
    engine=CACHE/'linux/Godot_v4.7.2-stable_linux.x86_64';env={**os.environ,'GODOT_SILENCE_ROOT_WARNING':'1','XDG_DATA_HOME':str(work/'data'),'XDG_CONFIG_HOME':str(work/'config'),'XDG_CACHE_HOME':str(work/'cache')}
    subprocess.run([str(engine),'--headless','--path',str(project),'--script',str(ROOT/'tests/native_formats.gd'),'--','make'],check=True,env=env,timeout=120)
    paths=['scene.tscn','scene.scn','material.tres','material.res','logic.gd','surface.gdshader']
    before={p:hashlib.sha256((project/p).read_bytes()).hexdigest() for p in paths}
    archive=work/'ordinary-source.zip'
    with zipfile.ZipFile(archive,'w') as z:
        for p in ['project.godot']+paths:z.write(project/p,'Source/'+p)
    cp=dependency_classpath('/usr/share/java/com.android.json.jar');names=['ArchiveIO','ExtendedArchiveIO','AiContext','AiWorkspace','BygProjectArchive','ProjectBackup','ProjectFactory']
    subprocess.run(['javac','-J-Xmx192m','--release','8','-encoding','UTF-8','-cp',cp,'-d',str(classes),*[str(ROOT/'android/src/com/shakil/byg/editor'/f'{n}.java') for n in names],str(ROOT/'tests/NativeFormatArchiveTest.java')],check=True)
    output=subprocess.check_output(['java','-Xmx128m','-cp',str(classes)+os.pathsep+cp,'com.shakil.byg.editor.NativeFormatArchiveTest',str(archive),str(work/'Projects'),str(work/'Export.byg')],text=True,stderr=subprocess.STDOUT,timeout=120);print(output)
    restored=Path(re.search(r'NATIVE_ROUNDTRIP_PROJECT (.+)',output)[1]);checks=[]
    for p in paths:
        assert hashlib.sha256((restored/p).read_bytes()).hexdigest()==before[p];checks.append('Actual native '+p+' bytes survive ZIP import / BYG export / import unchanged')
    result=subprocess.check_output([str(engine),'--headless','--path',str(restored),'--script',str(ROOT/'tests/native_formats.gd')],env=env,stderr=subprocess.STDOUT,text=True,timeout=120);print(result)
    for p in paths:
        assert 'BYG_NATIVE_FORMAT_OK '+p in result;checks.append('Real native ResourceLoader reloads '+p)
    assert 'BYG_NATIVE_FORMAT_ROUNDTRIP_OK' in result and 'ERROR:' not in result
    report={'brand':'BYG','version':VERSION,'passed':len(checks),'checks':checks,'actual_native_generation_binary_and_text':True,'actual_zip_byg_roundtrip':True,'compatible_pinned_linux_loader':True,'physical_android_tested':False}
    (ROOT/'docs/native-format-tests.json').write_text(json.dumps(report,indent=2)+'\n');print('NATIVE FORMAT CHECKS:',len(checks),'passed.')
if __name__=='__main__':main()
