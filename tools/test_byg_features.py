#!/usr/bin/env python3
"""BYG 1.0 protocol/action/preview/asset tests. No account credential or phone used.

--live-polyhaven additionally downloads one real free public CC0 reference model
and its dependencies, checks provider checksums, parses actual geometry/textures,
and imports it in the real Linux editor when available. No asset is bundled.
"""
import argparse
from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
import io,json,os,re,shutil,ssl,subprocess,threading,urllib.request,wave
from pathlib import Path
from build_native import ROOT,CACHE,VERSION,dependency_classpath


def run(*args,env=None,timeout=180):
    result=subprocess.run([str(a) for a in args],text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=timeout,env=env or {**os.environ,'LANG':'C.UTF-8','LC_ALL':'C.UTF-8'})
    print(result.stdout,flush=True)
    if result.returncode:raise RuntimeError('BYG feature test command failed.')
    return result.stdout


def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--live-polyhaven',action='store_true');args=parser.parse_args()
    work=CACHE/'byg-feature-tests';shutil.rmtree(work,ignore_errors=True);(work/'classes').mkdir(parents=True)
    jar=dependency_classpath('/usr/share/java/com.android.json.jar')
    sources=[p for p in (ROOT/'android/src/com/shakil/byg/editor').glob('*.java') if not re.search(r'\bandroid\.',p.read_text())]
    run('javac','--release','8','-encoding','UTF-8','-cp',jar,'-d',work/'classes',*sources,ROOT/'tests/BygFeaturesTest.java')
    run('openssl','req','-x509','-newkey','rsa:2048','-nodes','-days','1','-subj','/CN=localhost','-addext','subjectAltName=DNS:localhost,IP:127.0.0.1','-keyout',work/'server.key','-out',work/'server.crt')
    run('keytool','-importcert','-noprompt','-alias','byg-fixture','-file',work/'server.crt','-keystore',work/'trust.p12','-storetype','PKCS12','-storepass','fixture-test-only')
    wav=io.BytesIO()
    with wave.open(wav,'wb') as f:f.setparams((1,2,22050,1000,'NONE','not compressed'));f.writeframes(b'\0\0'*1000)
    audio=wav.getvalue();requests=[]
    class Handler(BaseHTTPRequestHandler):
        def log_message(self,*args):pass
        def send(self,data,status=200,kind='application/json'):
            self.send_response(status);self.send_header('Content-Type',kind);self.send_header('Content-Length',str(len(data)));self.end_headers();self.wfile.write(data)
        def do_GET(self):
            requests.append({'path':self.path,'auth':self.headers.get('Authorization'),'method':'GET'})
            if self.path=='/asset/bytes':return self.send(bytes([1,2,3,4]),kind='application/octet-stream')
            if '/redirect' in self.path:self.send_response(307);self.send_header('Location',f'https://127.0.0.1:{server.server_port}/must-not-receive-token');self.end_headers();return
            if '/foreign/' in self.path:obj={'voices':['bn'],'next':'https://different.example/v1/audio/voices?page=2'}
            elif '/partial/' in self.path:obj={'voices':['bn'],'has_more':True}
            elif '/cycle/' in self.path:obj={'voices':['bn'],'next':'/cycle/v1/audio/voices'}
            elif '/echo/' in self.path:obj={'voices':['dummy-speech-token']}
            elif '?page=2' in self.path:obj={'voices':[{'id':'bn','name':'Bengali','language':'bn'}]}
            else:obj={'voices':['en-one','en-two'],'next':'/tts/v1/audio/voices?page=2'}
            self.send(json.dumps(obj).encode())
        def do_POST(self):
            data=self.rfile.read(int(self.headers.get('Content-Length','0')));obj=json.loads(data);requests.append({'path':self.path,'auth':self.headers.get('Authorization'),'method':'POST','body':obj})
            if '/json/' in self.path:return self.send(b'{"url":"https://never-play.example/a.mp3"}')
            self.send(audio,kind='audio/wav')
    server=ThreadingHTTPServer(('127.0.0.1',0),Handler);context=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER);context.load_cert_chain(work/'server.crt',work/'server.key');server.socket=context.wrap_socket(server.socket,server_side=True);thread=threading.Thread(target=server.serve_forever,daemon=True);thread.start()
    try:
        command=['java',f'-Djavax.net.ssl.trustStore={work/"trust.p12"}','-Djavax.net.ssl.trustStorePassword=fixture-test-only','-cp',str(work/'classes')+os.pathsep+str(jar),'com.shakil.byg.editor.BygFeaturesTest',work/'data',ROOT/'branding/icon.svg',f'https://127.0.0.1:{server.server_port}']
        # Use the default system trust store as well for a real public API.
        if args.live_polyhaven:
            run('keytool','-importkeystore','-noprompt','-srckeystore','/etc/ssl/certs/java/cacerts','-srcstorepass','changeit','-destkeystore',work/'trust.p12','-deststorepass','fixture-test-only','-deststoretype','PKCS12')
            command.append('live-polyhaven')
        output=run(*command)
    finally:server.shutdown();server.server_close();thread.join()
    assert not any('must-not' in r['path'] for r in requests)
    for request in requests:
        if request['auth'] is not None:assert request['auth'] in {'Bearer dummy-speech-token','Bearer dummy-custom-asset-token'}
        if request['method']=='POST':assert not any(k in request['body'] for k in ['api_key','Authorization','asset_token'])
    checks=re.findall(r'^PASS (.+)$',output,re.M);checks.append('TLS fixture verifies exact test-only headers; no redirect target or embedded model/asset key is used')
    native=[];engine=CACHE/'linux/Godot_v4.7.2-stable_linux.x86_64'
    if args.live_polyhaven and engine.exists():
        project=re.search(r'^LIVE_POLYHAVEN_PROJECT (.+)$',output,re.M).group(1)
        env={**os.environ,'GODOT_SILENCE_ROOT_WARNING':'1','XDG_DATA_HOME':str(work/'native-data'),'XDG_CONFIG_HOME':str(work/'native-config'),'XDG_CACHE_HOME':str(work/'native-cache')}
        actual=run(engine,'--headless','--editor','--path',project,'--import','--quit',env=env)
        assert not any(s in actual for s in ['ERROR:','SCRIPT ERROR','Parse Error'])
        native.append('Real Linux editor imports the actual downloaded CC0 Poly Haven glTF model and textures')
    # Execute our included self-hosted OSS adapter, without any proprietary TTS.
    espeak_server=False
    if shutil.which('espeak-ng'):
        process=subprocess.Popen(['python3','-u',str(ROOT/'tools/serve_oss_tts.py'),'--port','0'],stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True)
        try:
            line=process.stdout.readline();print(line,flush=True);port=int(re.search(r':(\d+)\s*$',line).group(1));origin=f'http://127.0.0.1:{port}/v1'
            with urllib.request.urlopen(origin+'/audio/voices',timeout=15) as r:voices=json.load(r)['voices']
            assert len(voices)>1000 and any(v['id']=='bn' for v in voices)
            body=json.dumps({'model':'espeak-ng','voice':'bn','input':'BYG open source voice test.','speed':1,'response_format':'wav'}).encode()
            with urllib.request.urlopen(urllib.request.Request(origin+'/audio/speech',data=body,headers={'Content-Type':'application/json'}),timeout=60) as r:spoken=r.read()
            with wave.open(io.BytesIO(spoken),'rb') as f:assert f.getnframes()>100 and f.getframerate()>0
            checks.append('Included all-OSS eSpeak NG server returns its real language/style inventory and synthesizes valid WAV audio');espeak_server=True
        finally:process.terminate();process.wait(timeout=10)
    report={'version':VERSION,'checks_passed':len(checks),'checks':checks,'tls_fixture_requests':len(requests),'live_public_cc0_polyhaven_model_downloaded_and_parsed':args.live_polyhaven,'live_native_import_checks':native,'included_oss_tts_server_synthesized_real_audio':espeak_server,'physical_android_gpu_tts_service_keystore_or_inference_tested':False,'scope':'Actual finite protocol parsing, bounded team calls/concurrency, failure archival, permission/replay/conflict and filesystem/undo journals, legacy/new archive aliases, real static glTF/GLB geometry parser, HTTPS speech/media safety. Binder engine/widgets are tested separately on host Android; no phone performance claim.'}
    (ROOT/'docs/byg-feature-tests.json').write_text(json.dumps(report,ensure_ascii=False,indent=2)+'\n')
    print('BYG FEATURE CHECKS:',len(checks),'passed; native public-model imports:',len(native),'; physical phone NOT tested.',flush=True)

if __name__=='__main__':main()
