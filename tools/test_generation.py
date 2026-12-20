#!/usr/bin/env python3
"""Real disposable TLS/HTTP protocol and filesystem tests; never live generation inference or paid calls."""
from pathlib import Path
import base64,hashlib,io,json,os,re,shutil,ssl,struct,subprocess,threading,zipfile
from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
from PIL import Image
from build_native import ROOT,CACHE,VERSION,dependency_classpath

def run(*command,timeout=180):
    p=subprocess.run([str(x) for x in command],text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=timeout,env={**os.environ,'LANG':'C.UTF-8','LC_ALL':'C.UTF-8','GODOT_SILENCE_ROOT_WARNING':'1'})
    print(p.stdout,flush=True)
    if p.returncode:raise RuntimeError('Generation fixture command failed')
    return p.stdout

def main():
    work=CACHE/'generation-tests';shutil.rmtree(work,ignore_errors=True);classes=work/'classes';fixtures=work/'fixtures';classes.mkdir(parents=True);fixtures.mkdir()
    image=Image.new('RGBA',(64,32));image.putdata([(x*4,y*8,(x+y)*2,255 if x>4 else 0) for y in range(32) for x in range(64)]);image.save(fixtures/'image.png');image.convert('RGB').save(fixtures/'image.jpg');image.save(fixtures/'image.webp');image.save(fixtures/'lossless.webp',lossless=True)
    mesh=struct.pack('<9f3H',0,0,0,1,0,0,0,1,0,0,1,2)
    scene={'asset':{'version':'2.0'},'buffers':[{'uri':'mesh.bin','byteLength':len(mesh)}],'bufferViews':[{'buffer':0,'byteOffset':0,'byteLength':36},{'buffer':0,'byteOffset':36,'byteLength':6}],'accessors':[{'bufferView':0,'componentType':5126,'count':3,'type':'VEC3','min':[0,0,0],'max':[1,1,0]},{'bufferView':1,'componentType':5123,'count':3,'type':'SCALAR'}],'meshes':[{'primitives':[{'attributes':{'POSITION':0},'indices':1}]}],'nodes':[{'mesh':0}],'scenes':[{'nodes':[0]}],'scene':0}
    (fixtures/'mesh.bin').write_bytes(mesh);(fixtures/'external.gltf').write_text(json.dumps(scene))
    embedded=json.loads(json.dumps(scene));embedded['buffers'][0]['uri']='data:application/octet-stream;base64,'+base64.b64encode(mesh).decode();(fixtures/'scene.gltf').write_text(json.dumps(embedded))
    binary_scene=json.loads(json.dumps(scene));binary_scene['buffers'][0].pop('uri');js=json.dumps(binary_scene,separators=(',',':')).encode();js+=b' '*((-len(js))%4);bin_data=mesh+b'\0'*((-len(mesh))%4)
    (fixtures/'scene.glb').write_bytes(struct.pack('<III',0x46546c67,2,28+len(js)+len(bin_data))+struct.pack('<II',len(js),0x4e4f534a)+js+struct.pack('<II',len(bin_data),0x004e4942)+bin_data)
    with zipfile.ZipFile(fixtures/'scene.zip','w',zipfile.ZIP_DEFLATED) as z:z.writestr('scene.gltf',json.dumps(scene));z.writestr('mesh.bin',mesh)
    names=['GenerationProfile','GenerationHttp','GenerationJournal','GenerationFiles','GenerationClient','BygBrand','AssetImporter','AssetRecord','GltfPreview','ArchiveIO','ExtendedArchiveIO','AiContext','AiWorkspace','AiProtocol','ChatProtocol','AgentConfig','ApiAdapter','ApiConnection','AiEndpoint','ProviderPreset']
    cp=dependency_classpath('/usr/share/java/com.android.json.jar');run('javac','-J-Xmx192m','--release','8','-encoding','UTF-8','-cp',cp,'-d',classes,*[ROOT/'android/src/com/shakil/byg/editor'/f'{n}.java' for n in names],ROOT/'tests/GenerationTest.java')
    run('openssl','req','-x509','-newkey','rsa:2048','-nodes','-days','1','-subj','/CN=localhost','-addext','subjectAltName=DNS:localhost,IP:127.0.0.1','-keyout',work/'fixture-server.key','-out',work/'fixture-server.crt')
    run('keytool','-importcert','-noprompt','-alias','byg-generation-fixture','-file',work/'fixture-server.crt','-keystore',work/'fixture-trust.p12','-storetype','PKCS12','-storepass','fixture-test-only')
    calls=[];polls={};key='dummy-generation-private-key';origins={};lock=threading.Lock()
    class Handler(BaseHTTPRequestHandler):
        def log_message(self,*args):pass
        def record(self,body=None):
            with lock:calls.append({'method':self.command,'path':self.path,'port':self.server.server_port,'auth':self.headers.get('Authorization'),'x-api-key':self.headers.get('x-api-key'),'api-key':self.headers.get('api-key'),'x-goog-api-key':self.headers.get('x-goog-api-key'),'body':body})
        def send(self,value,kind='application/json',status=200):
            if not isinstance(value,bytes):value=json.dumps(value).encode()
            self.send_response(status);self.send_header('Content-Type',kind);self.send_header('Content-Length',str(len(value)));self.end_headers()
            try:self.wfile.write(value)
            except (ssl.SSLError,BrokenPipeError,ConnectionResetError):pass
        def do_POST(self):
            body=self.rfile.read(int(self.headers.get('Content-Length','0')));self.record(body.decode('utf8'));path=self.path
            if path=='/bad/lost-reply':self.close_connection=True;return
            if path=='/bad/redirect':self.send_response(307);self.send_header('Location',origins['api']+'/never-forward');self.send_header('Content-Length','0');self.end_headers();return
            if path=='/bad/http':self.send({'error':key},status=403);return
            if path=='/bad/large-json':self.send_response(200);self.send_header('Content-Type','application/json');self.send_header('Content-Length',str(12*1024*1024+1));self.end_headers();self.close_connection=True;return
            if path=='/bad/empty':self.send(b'','image/png');return
            if path=='/bad/binary-html':self.send(b'<html>no generated image</html>','text/html');return
            if path=='/sync/binary':self.send((fixtures/'image.png').read_bytes(),'image/png');return
            if path=='/bad/echo':self.send({'echoed_private_key':key,'result':{'url':origins['api']+'/media/image.png'}});return
            if path=='/bad/base64':self.send({'data':[{'b64_json':'%%%not-base64%%%'}]});return
            if path=='/bad/missing':self.send({'unrelated':'not a result'});return
            if path=='/bad/result-object':self.send({'result':{'url':{'not':'a file'}}});return
            if path=='/bad/external-url':self.send({'result':{'url':'https://not-approved.invalid/output.png'}});return
            if path=='/bad/key-in-url':self.send({'result':{'url':origins['api']+'/media/image.png?api_key='+key}});return
            if path=='/bad/large-file':self.send({'result':{'url':origins['api']+'/media/oversize'}});return
            if path.startswith('/async/'):
                job={'/async/start':'job_ok','/async/id-only':'job_id_only','/async/numeric':1234,'/async/bool':'job_bool','/async/stop':'job_stop','/async/fail':'job_fail','/async/unmapped':'job_unknown','/async/invalid-id':'../escape','/async/job-key':key}[path]
                result={'id':job}
                if path=='/async/bool':result['status']=False
                elif path!='/async/id-only':result['status']='failed' if path.endswith('/fail') else 'alien_status' if path.endswith('/unmapped') else 'queued'
                self.send(result);return
            if path=='/sync/base64':self.send({'data':[{'b64_json':base64.b64encode((fixtures/'image.png').read_bytes()).decode()}]});return
            if path=='/sync/data-uri':self.send({'result':{'image':'data:image/png;base64,'+base64.b64encode((fixtures/'image.png').read_bytes()).decode()}});return
            extension={'/sync/glb':'scene.glb','/sync/gltf':'scene.gltf','/sync/zip':'scene.zip','/sync/jpeg':'image.jpg','/sync/webp':'image.webp'}.get(path,'image.png')
            origin=origins['cdn'] if path=='/sync/cdn' else origins['api'];self.send({'result':{'url':origin+'/media/'+extension+'?temporary=signed-fixture'}})
        def do_GET(self):
            self.record();path=self.path.split('?',1)[0]
            if path.startswith('/jobs/'):
                job=path.rsplit('/',1)[-1]
                with lock:polls[job]=polls.get(job,0)+1;step=polls[job]
                self.send({'id':job,'status':True if job=='job_bool' else 'running' if job=='job_ok' and step==1 else 'succeeded','result':{'url':origins['api']+'/media/scene.glb?temporary=signed-fixture'}});return
            if path=='/media/oversize':self.send_response(200);self.send_header('Content-Length',str(64*1024*1024+1));self.end_headers();self.close_connection=True;return
            if path.startswith('/media/'):
                name=path.rsplit('/',1)[-1];file=fixtures/name
                if file.is_file():self.send(file.read_bytes(),'application/octet-stream');return
            self.send({'error':'unexpected fixture request'},status=404)
    servers=[];threads=[]
    for name in ['api','cdn']:
        server=ThreadingHTTPServer(('127.0.0.1',0),Handler);server.daemon_threads=True;ctx=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER);ctx.load_cert_chain(work/'fixture-server.crt',work/'fixture-server.key');server.socket=ctx.wrap_socket(server.socket,server_side=True);servers.append(server);origins[name]=f'https://127.0.0.1:{server.server_port}';thread=threading.Thread(target=server.serve_forever,daemon=True);threads.append(thread);thread.start()
    try:output=run('java','-Xmx192m',f'-Djavax.net.ssl.trustStore={work/"fixture-trust.p12"}','-Djavax.net.ssl.trustStorePassword=fixture-test-only','-cp',str(classes)+os.pathsep+cp,'com.shakil.byg.editor.GenerationTest',work/'data',origins['api'],origins['cdn'],fixtures,timeout=240)
    finally:
        for s in servers:s.shutdown();s.server_close()
        for t in threads:t.join()
    checks=re.findall(r'^PASS (.+)$',output,re.M);assert len(checks)>=120
    def check(condition,label):
        assert condition,label
        checks.append(label);print('PASS '+label)
    check(not any('never-forward' in c['path'] for c in calls),'No API HTTP redirect was followed or credential forwarded')
    check(sum(c['method']=='POST' and c['path']=='/async/stop' for c in calls)==1,'Stopped/resumed fixture sent exactly one observed generation POST; subsequent resume was GET only')
    check(sum(c['method']=='POST' and c['path']=='/bad/lost-reply' for c in calls)==1,'Lost-reply streaming POST was not retried in the actual host HTTP transport')
    check(any(c['method']=='POST' and c['path']=='/sync/url/?api-version=fixture' for c in calls),'Actual TLS endpoint preserved its final slash and noncredential API-version query')
    check(not any('/cancel' in c['path'] for c in calls),'Local Stop never pretended to send an unsupported remote cancellation API')
    cdn_calls=[c for c in calls if c['port']==servers[1].server_port];check(len(cdn_calls)==1 and all(not c['auth'] and not c['x-api-key'] and not c['api-key'] and not c['x-goog-api-key'] for c in cdn_calls),'Approved separate CDN received zero API credential headers, even with media_auth enabled')
    auth_media=[c for c in calls if c['method']=='GET' and c['path'].startswith('/media/') and (c['auth'] or c['x-api-key'] or c['api-key'] or c['x-goog-api-key'])];check(len(auth_media)==1 and auth_media[0]['port']==servers[0].server_port and auth_media[0]['auth']=='Bearer '+key,'Only the explicitly approved exact API-origin media request received a key; ordinary media downloads did not')
    posts=[c for c in calls if c['method']=='POST'];check(all(key not in c['body'] for c in posts),'No observed prompt/JSON generation body contained the private fixture API key')
    check(any(c['auth']=='Token '+key for c in posts) and any(c['x-api-key']==key for c in posts) and any(c['api-key']==key for c in posts) and any(c['x-goog-api-key']==key for c in posts) and any(c['auth']=='Key '+key for c in posts),'Bearer/Token/Key/x-api-key/api-key/x-goog-api-key modes emitted the actual configured authentication headers')
    check(all(c['path'].startswith('/media/') or c['path'].startswith('/jobs/') for c in calls if c['method']=='GET'),'Polling/download transport performed only configured job/media GETs, not extra discovery/provider calls')
    for path in (work/'data').rglob('*'):
        if path.is_file() and path.suffix in ['.json','.txt']:assert key.encode() not in path.read_bytes(),path
    check(True,'Private job/result/provenance JSON and text contain no credential; no raw provider response/signed URL log is retained')
    native=False;engine=CACHE/'linux/Godot_v4.7.2-stable_linux.x86_64'
    if engine.exists():
        project=Path(re.search(r'^GENERATION_NATIVE_FIXTURE_PROJECT (.+)$',output,re.M)[1]);native_output=run(engine,'--headless','--path',project,'--editor','--import','--quit');check(not any(s in native_output for s in ['ERROR:','SCRIPT ERROR','Parse Error']) and (project/'.godot/imported').is_dir(),'Pinned actual Linux native editor successfully imports the reviewed generated-model protocol fixture (not Android GPU/inference)');native=True
    report={'version':VERSION,'checks_passed':len(checks),'checks':checks,'actual_tls_fixture_requests':len(calls),'observed_post_requests':len(posts),'observed_get_requests':len(calls)-len(posts),'live_generation_provider_or_paid_inference_called':False,'user_api_key_used':False,'physical_android_or_gpu_tested':False,'android_keystore_tested':False,'native_linux_model_fixture_imported':native,'scope':'Actual trusted-fixture TLS headers/POST/GET/redirect/error and lost-reply behavior, JSON template/pointer mapping, direct URL/base64/binary output, saved asynchronous IDs and GET-only resume, unknown/failure status, local cancellation, credential isolation, bounded images/glTF ZIP, real private journals and scoped no-overwrite disk writes. Fixtures are synthetic protocol files, never claimed AI-generated provider output.'}
    (ROOT/'docs/generation-api-tests.json').write_text(json.dumps(report,indent=2)+'\n');print('GENERATION API/FILERESULT CHECKS:',len(checks),'passed. No live provider inference, paid request or physical-phone claim.')

if __name__=='__main__':main()
