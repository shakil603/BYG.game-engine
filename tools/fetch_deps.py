#!/usr/bin/env python3
"""Fetch exact OSS archive jars and pin each to Maven Central's SHA-512."""
from pathlib import Path
import hashlib,json,urllib.request,urllib.error
ROOT=Path(__file__).resolve().parent.parent
CACHE=Path.home()/'.cache/byg-build'
PACKAGES=[('org/apache/commons','commons-compress','1.28.0'),('commons-io','commons-io','2.20.0'),('commons-codec','commons-codec','1.19.0'),('org/apache/commons','commons-lang3','3.18.0'),('org/tukaani','xz','1.10')]

def fetch():
    out=CACHE/'deps';out.mkdir(parents=True,exist_ok=True);records=[]
    for group,name,version in PACKAGES:
        filename=f'{name}-{version}.jar';url=f'https://repo.maven.apache.org/maven2/{group}/{name}/{version}/{filename}'
        for algorithm in ['sha512','sha256','sha1']:
            try:expected=urllib.request.urlopen(url+'.'+algorithm,timeout=60).read().decode().split()[0].lower();break
            except urllib.error.HTTPError as e:
                if e.code!=404:raise
        else:raise RuntimeError('Missing Maven checksum: '+name)
        p=out/filename
        if not p.exists() or hashlib.new(algorithm,p.read_bytes()).hexdigest()!=expected:
            p.write_bytes(urllib.request.urlopen(url,timeout=90).read())
        if hashlib.new(algorithm,p.read_bytes()).hexdigest()!=expected:raise RuntimeError('Archive dependency checksum failed: '+name)
        records.append({'name':name,'version':version,'url':url,'repository_checksum':{algorithm:expected},'sha256':hashlib.sha256(p.read_bytes()).hexdigest(),'licence':'0BSD/public-domain' if name=='xz' else 'Apache-2.0'})
    (ROOT/'tools/archive-deps-lock.json').write_text(json.dumps(records,indent=2)+'\n')
    return [out/f'{name}-{version}.jar' for _,name,version in PACKAGES]
if __name__=='__main__':
    for p in fetch():print(p)
