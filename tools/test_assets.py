#!/usr/bin/env python3
"""Read/download-only asset TLS + actual guarded filesystem fixtures. No user token/Sketchfab download."""
import argparse,io,json,os,re,shutil,ssl,struct,subprocess,threading,zipfile
from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
from pathlib import Path
from build_native import ROOT,CACHE,VERSION,dependency_classpath

def run(*cmd):
    p=subprocess.run([str(x) for x in cmd],stdout=subprocess.PIPE,stderr=subprocess.STDOUT,text=True,timeout=120,env={**os.environ,'LANG':'C.UTF-8','LC_ALL':'C.UTF-8'})
    print(p.stdout)
    if p.returncode:raise RuntimeError('Asset fixture test failed')
    return p.stdout

def main():
    work=CACHE/'asset-tests';shutil.rmtree(work,ignore_errors=True);(work/'classes').mkdir(parents=True)
    jar=dependency_classpath('/usr/share/java/com.android.json.jar');names=['AiContext','AiWorkspace','AiEndpoint','AiProtocol','AiClient','AgentConfig','AgentCipher','ProviderPreset','ChatProtocol','AssetRecord','SketchfabClient','AssetImporter','AssetPlanner','ModelCatalog','ApiConnection','ApiAdapter']
    run('javac','--release','8','-encoding','UTF-8','-cp',jar,'-d',work/'classes',*[ROOT/'android/src/com/shakil/byg/editor'/f'{n}.java' for n in names],ROOT/'tests/AssetSafetyTest.java')
    run('openssl','req','-x509','-newkey','rsa:2048','-nodes','-days','1','-subj','/CN=localhost','-addext','subjectAltName=DNS:localhost,IP:127.0.0.1','-keyout',work/'server.key','-out',work/'server.crt')
    run('keytool','-importcert','-noprompt','-alias','byg-asset-fixture','-file',work/'server.crt','-keystore',work/'trust.p12','-storetype','PKCS12','-storepass','fixture-test-only')
    uid='a'*32
    model={'uid':uid,'name':'Fixture triangle','isDownloadable':True,'faceCount':1,'license':{'uid':'322a749bcfa841b29dff1e8a1bb74b0b'},'user':{'username':'fixture_author'}}
    scene={'asset':{'version':'2.0'},'buffers':[{'uri':'mesh.bin','byteLength':42}],'bufferViews':[{'buffer':0,'byteOffset':0,'byteLength':36},{'buffer':0,'byteOffset':36,'byteLength':6}],'accessors':[{'bufferView':0,'componentType':5126,'count':3,'type':'VEC3','min':[0,0,0],'max':[1,1,0]},{'bufferView':1,'componentType':5123,'count':3,'type':'SCALAR'}],'meshes':[{'primitives':[{'attributes':{'POSITION':0},'indices':1}]}],'nodes':[{'mesh':0}],'scenes':[{'nodes':[0]}],'scene':0}
    blob=io.BytesIO()
    with zipfile.ZipFile(blob,'w',zipfile.ZIP_DEFLATED) as z:z.writestr('scene.gltf',json.dumps(scene));z.writestr('mesh.bin',struct.pack('<9f3H',0,0,0,1,0,0,0,1,0,0,1,2))
    archive=blob.getvalue();requests=[]
    class Handler(BaseHTTPRequestHandler):
        def log_message(self,*args):pass
        def do_GET(self):
            requests.append({'method':'GET','path':self.path,'authorization':self.headers.get('Authorization')})
            if self.path.startswith('/redirect/') or self.path=='/media/redirect':self.send_response(307);self.send_header('Location',f'https://127.0.0.1:{server.server_port}/never-forward');self.end_headers();return
            if self.path.startswith('/denied/') and self.path.endswith('/download'):self.send_response(401);self.end_headers();self.wfile.write(b'fixture_secret_leak');return
            if self.path=='/media/asset.zip':data=archive
            elif '/search?' in self.path:data=json.dumps({'results':[model]}).encode()
            elif self.path.endswith('/download'):data=json.dumps({'gltf':{'url':'https://sketchfab-prod-media.s3.amazonaws.com/fixture.zip?temporary=1','size':len(archive),'expires':300}}).encode()
            else:
                info=json.loads(json.dumps(model))
                if self.path.startswith('/changed-license/'):info['license']['uid']='7c23a1ba438d4306920229c12afcb5f9'
                data=json.dumps(info).encode()
            self.send_response(200);self.send_header('Content-Length',str(len(data)));self.end_headers()
            try:self.wfile.write(data)
            except (ssl.SSLError,BrokenPipeError,ConnectionResetError):pass
    server=ThreadingHTTPServer(('127.0.0.1',0),Handler);context=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER);context.load_cert_chain(work/'server.crt',work/'server.key');server.socket=context.wrap_socket(server.socket,server_side=True);thread=threading.Thread(target=server.serve_forever,daemon=True);thread.start()
    try:output=run('java',f'-Djavax.net.ssl.trustStore={work/"trust.p12"}','-Djavax.net.ssl.trustStorePassword=fixture-test-only','-cp',str(work/'classes')+os.pathsep+str(jar),'com.shakil.byg.editor.AssetSafetyTest',work/'filesystem',f'https://127.0.0.1:{server.server_port}')
    finally:server.shutdown();server.server_close();thread.join()
    assert all(r['method']=='GET' and 'never-forward' not in r['path'] for r in requests)
    auth=[r for r in requests if r['authorization']];assert len(auth)==2 and all(r['path'].endswith('/download') and r['authorization']=='Token dummy-asset-private-token' for r in auth)
    media=[r for r in requests if r['path'].startswith('/media/')];assert len(media)==3 and all(r['authorization'] is None for r in media)
    checks=re.findall(r'^PASS (.+)$',output,re.M);engine=CACHE/'linux/Godot_v4.7.2-stable_linux.x86_64';native=False
    if engine.exists():
        project=re.search(r'^ASSET_NATIVE_FIXTURE_PROJECT (.+)$',output,re.M).group(1)
        imported=run(engine,'--headless','--path',project,'--editor','--import','--quit')
        assert not any(s in imported for s in ['ERROR:','SCRIPT ERROR','Parse Error']);assert (Path(project)/'.godot/imported').is_dir();native=True;checks.append('Actual Linux native Godot imports the guarded glTF triangle fixture (not an Android GPU test)')
    report={'version':VERSION,'checks_passed':len(checks),'checks':checks,'actual_tls_fixture_requests':len(requests),'token_only_download_metadata_not_media_or_ai':True,'client_methods_read_only_get':True,'native_godot_fixture_import_tested':native,'real_user_sketchfab_token_or_account_download_tested':False,'android_keystore_or_phone_executed':False,'scope':'Actual bounded extraction/glTF/resource/path/hash/atomic-new-directory/license guards and HTTPS read/download header/redirect/error behavior. Test-only dummy token and synthetic asset; no user credential used.'}
    (ROOT/'docs/asset-tests.json').write_text(json.dumps(report,indent=2)+'\n');print('ASSET CHECKS:',len(checks),'passed. No live private-token download or Android phone test.')

if __name__=='__main__':main()
