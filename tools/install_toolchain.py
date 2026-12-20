#!/usr/bin/env python3
"""Install exact checksum-pinned SDK/NDK, OSS Swappy dependency and Gradle."""
from pathlib import Path
import hashlib,json,os,shutil,stat,urllib.request,zipfile
ROOT=Path(__file__).resolve().parent.parent
CACHE=Path(os.environ.get('BYG_BUILD_CACHE',Path.home()/'.cache/byg-build'))

def sha(p):
    h=hashlib.sha256()
    with p.open('rb') as f:
        while block:=f.read(1024*1024):h.update(block)
    return h.hexdigest()

def download(url,path,expected):
    if path.is_file() and sha(path)==expected:return
    tmp=path.with_suffix(path.suffix+'.download')
    with urllib.request.urlopen(urllib.request.Request(url,headers={'User-Agent':'BYG-Source-Builder/1.0'}),timeout=180) as source,tmp.open('wb') as out:shutil.copyfileobj(source,out)
    if sha(tmp)!=expected:tmp.unlink();raise RuntimeError('Toolchain checksum mismatch: '+url)
    tmp.replace(path)

def unpack(archive,stage):
    stage.mkdir(parents=True,exist_ok=True)
    with zipfile.ZipFile(archive) as z:
        for entry in z.infolist():
            if not (stage/entry.filename).resolve().is_relative_to(stage.resolve()):raise RuntimeError('Unsafe pinned package path')
        z.extractall(stage)
        for entry in z.infolist():
            p=stage/entry.filename;mode=entry.external_attr>>16
            if stat.S_ISLNK(mode):
                target=z.read(entry).decode()
                if not (p.parent/target).resolve().is_relative_to(stage.resolve()):raise RuntimeError('Unsafe package link')
                p.unlink();p.symlink_to(target)
            elif not entry.is_dir() and mode&0o777:p.chmod(mode&0o777)

def main():
    CACHE.mkdir(parents=True,exist_ok=True);sdk=CACHE/'sdk';sdk.mkdir(exist_ok=True)
    for row in json.loads((ROOT/'tools/toolchain-lock.json').read_text()):
        package=row['package'];dest=sdk/Path(*package.split(';'));archive=CACHE/row['url'].rsplit('/',1)[1]
        download(row['url'],archive,row['sha256'])
        if not dest.exists():
            stage=CACHE/('sdk-unpack-'+dest.name);unpack(archive,stage);entries=list(stage.iterdir());sub=entries[0] if len(entries)==1 and entries[0].is_dir() else stage
            dest.parent.mkdir(parents=True,exist_ok=True);shutil.move(str(sub),str(dest))
            if stage.exists():shutil.rmtree(stage)
    row=json.loads((ROOT/'tools/swappy-lock.json').read_text());p=CACHE/'godot-swappy.zip';download(row['url'],p,row['sha256'])
    from prepare_native import SOURCE,prepare_native
    prepare_native()
    with zipfile.ZipFile(p) as z:
        for arch in ['arm64-v8a','armeabi-v7a','x86','x86_64']:
            target=SOURCE/'thirdparty/swappy-frame-pacing'/arch/'libswappy_static.a';target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(z.read(arch+'/libswappy_static.a'))
    p=CACHE/'gradle-8.11.1-bin.zip';download('https://services.gradle.org/distributions/gradle-8.11.1-bin.zip',p,'f397b287023acdba1e9f6fc5ea72d22dd63669d59ed4a289a29b1a76eee151c6')
    if not (CACHE/'gradle-8.11.1/bin/gradle').exists():unpack(p,CACHE)
    (CACHE/'gradle-8.11.1/bin/gradle').chmod(0o755)
    print('Verified toolchain ready:',sdk)

if __name__=='__main__':main()
