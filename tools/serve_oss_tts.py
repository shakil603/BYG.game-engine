#!/usr/bin/env python3
"""BYG's small MIT-licensed self-hosted TTS adapter for the GPL-3+ eSpeak NG CLI.

No proprietary SDK/voice model is used. Install `espeak-ng`. This is a separate
optional server, not an APK-bundled speech runtime. Default bind is loopback;
for a phone on a trusted LAN use --host 0.0.0.0 and its numeric private address.
Internet deployment requires your own HTTPS/authentication reverse proxy.
"""
import argparse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
from pathlib import Path
import re
import shutil
import subprocess
import tempfile
import threading


def catalogue(binary):
    def table(flag):
        text=subprocess.check_output([binary,flag],text=True,timeout=15)
        return [line.split() for line in text.splitlines()[1:] if len(line.split())>=5]
    languages=table('--voices');variants=table('--voices=variant');voices={}
    for row in languages:
        code,name=row[1],row[3].replace('_',' ');engine_voice=row[4]
        if engine_voice.startswith('mb/') or not re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9_/-]*',engine_voice):continue
        if not re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9_-]*',code):continue
        voices[code]={'id':code,'name':name,'language':code,'license':'GPL-3.0-or-later','engine_voice':engine_voice}
        for variant in variants:
            style=variant[4].split('/')[-1]
            if not re.fullmatch(r'[A-Za-z0-9][A-Za-z0-9_-]*',style):continue
            key=code+'+'+style
            voices[key]={'id':key,'name':name+' / '+variant[3].replace('_',' '),'language':code,'license':'GPL-3.0-or-later','engine_voice':engine_voice+'+'+style}
    if len(voices)>20000:raise RuntimeError('Voice catalogue exceeds the explicit 20,000-entry bound; no partial catalogue will be advertised.')
    return voices


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--host',default='127.0.0.1');parser.add_argument('--port',default=8880,type=int)
    args=parser.parse_args();binary=shutil.which('espeak-ng')
    if not binary:raise SystemExit('Install the open-source espeak-ng package first.')
    voices=catalogue(binary);gate=threading.BoundedSemaphore(2)
    class Handler(BaseHTTPRequestHandler):
        def log_message(self,*args):pass  # No reply text, token or path/query request logging.
        def send(self,status,data,kind='application/json'):
            self.send_response(status);self.send_header('Content-Type',kind);self.send_header('Content-Length',str(len(data)));self.send_header('Cache-Control','no-store');self.end_headers();self.wfile.write(data)
        def error(self,status,message):self.send(status,json.dumps({'error':message}).encode())
        def do_GET(self):
            if self.path!='/v1/audio/voices':return self.error(404,'No such read endpoint.')
            self.send(200,json.dumps({'voices':list(voices.values())},ensure_ascii=False).encode())
        def do_POST(self):
            if self.path!='/v1/audio/speech':return self.error(404,'No such speech endpoint.')
            if not gate.acquire(blocking=False):return self.error(429,'Two syntheses are already in progress.')
            try:
                size=int(self.headers.get('Content-Length','0'))
                if not 0<size<=32768:return self.error(413,'Speech request exceeds its limit.')
                data=json.loads(self.rfile.read(size));text=data['input'];voice=data['voice'];speed=float(data.get('speed',1))
                if data.get('model')!='espeak-ng' or voice not in voices or not isinstance(text,str) or not 0<len(text)<=3900 or not 0.5<=speed<=2:return self.error(400,'Invalid model, voice, text length or speed.')
                with tempfile.TemporaryDirectory(prefix='byg-tts-') as folder:
                    output=Path(folder)/'speech.wav'
                    subprocess.run([binary,'--stdin','-v',voices[voice]['engine_voice'],'-s',str(round(175*speed)),'-w',str(output)],input=text.encode('utf-8'),stdout=subprocess.DEVNULL,stderr=subprocess.DEVNULL,check=True,timeout=45)
                    if output.stat().st_size>16*1024*1024:return self.error(413,'Synthesized audio exceeds 16 MiB.')
                    self.send(200,output.read_bytes(),'audio/wav')
            except (ValueError,KeyError,TypeError,json.JSONDecodeError):self.error(400,'Invalid speech JSON.')
            except (subprocess.SubprocessError,OSError):self.error(503,'Open-source synthesis did not complete.')
            finally:gate.release()
    server=ThreadingHTTPServer((args.host,args.port),Handler)
    print(f'BYG OSS TTS: {len(voices)} real language/style choices; model=espeak-ng; listening on {args.host}:{server.server_port}',flush=True)
    try:server.serve_forever()
    except KeyboardInterrupt:pass
    finally:server.server_close()

if __name__=='__main__':main()
