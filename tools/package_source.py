#!/usr/bin/env python3
"""Package BYG-owned source AND the complete prepared/branded native source tree."""
from pathlib import Path
import argparse,hashlib,tarfile,zipfile,json
from build_native import ROOT,VERSION,artifact,sha
from prepare_native import SOURCE

EXCLUDE={'.git','.cache','.venv','__pycache__','node_modules','target','build','.gradle','releases'}
PRIVATE={'.p12','.jks','.keystore','.pfx','.pk8'}
def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--out-dir',type=Path,default=ROOT/'releases',help='Stage the matching APK/source pair here before publishing; defaults to releases.');args=parser.parse_args()
    release=args.out_dir.resolve();release.mkdir(parents=True,exist_ok=True);out=release/('BYG-Source-'+VERSION+'.zip');prefix='BYG-Source-'+VERSION
    files=[]
    for name in ['README.md','LICENSE','requirements-build.txt','android','branding','tools','tests','legal','docs']:
        p=ROOT/name
        if p.is_file():files.append(p)
        elif p.is_dir():files.extend(x for x in p.rglob('*') if x.is_file() and not any(part in EXCLUDE for part in x.relative_to(ROOT).parts))
    # Exact original source member paths distinguish real vendored source/assets
    # from generated objects/headers/cache. Package the MODIFIED prepared copy,
    # not an unbranded archive or an existing APK/core binary.
    with tarfile.open(artifact('godot-source.tar.xz')) as t:
        tracked={Path(*Path(m.name).parts[1:]).as_posix() for m in t if m.isfile()}
    native=[]
    for p in SOURCE.rglob('*'):
        if not p.is_file():continue
        rel=p.relative_to(SOURCE)
        if p.suffix.lower() in PRIVATE or any(x in EXCLUDE for x in rel.parts):continue
        path=rel.as_posix()
        added=(path.startswith('platform/android/java/editor/src/main/java/com/shakil/byg/editor/') or path.startswith('platform/android/java/editor/src/main/assets/byg/') or path.startswith('platform/android/java/editor/libs/') or '/res/' in path and p.name.startswith('byg_'))
        if path in tracked or added:native.append(p)
    if not native:raise RuntimeError('Prepared complete native source tree is missing')
    prepared=SOURCE.parent/'byg-prepared-native-source.tar.xz'
    with tarfile.open(prepared,'w:xz',preset=6) as tar:
        for p in sorted(native):
            info=tar.gettarinfo(str(p),'native-source/'+p.relative_to(SOURCE).as_posix());info.uid=info.gid=0;info.uname=info.gname='';info.mtime=0
            with p.open('rb') as content:tar.addfile(info,content)
    lock=ROOT/'tools/native-source-lock.json';lock.write_text(json.dumps({'brand':'BYG','version':VERSION,'sha256':sha(prepared),'native_files':len(native),'source':'complete prepared/branded native source, no existing APK or keystore input'},indent=2)+'\n')
    if lock not in files:files.append(lock)
    with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED,compresslevel=9) as z:
        for p in sorted(files):z.write(p,prefix+'/'+p.relative_to(ROOT).as_posix())
        z.write(prepared,prefix+'/native-source.tar.xz',compress_type=zipfile.ZIP_STORED)
    with zipfile.ZipFile(out) as z:
        if z.testzip() is not None:raise RuntimeError('Source archive CRC failure')
        if any(Path(n).suffix.lower() in PRIVATE for n in z.namelist()):raise RuntimeError('Private keystore would leak into source archive')
    artifacts=[release/('BYG-'+VERSION+'-arm64.apk'),out]
    for p in artifacts:
        if not p.is_file():raise RuntimeError('Missing current deliverable: '+str(p))
    (release/'SHA256SUMS.txt').write_text(''.join(sha(p)+'  '+p.name+'\n' for p in artifacts))
    print('COMPLETE BRANDED NATIVE SOURCE:',len(native),'native files;',out.stat().st_size,'bytes')
    print((release/'SHA256SUMS.txt').read_text())
if __name__=='__main__':main()
