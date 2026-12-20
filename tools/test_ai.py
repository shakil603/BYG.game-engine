#!/usr/bin/env python3
"""Actual JVM safety tests and HTTPS protocol fixtures. NOT real model inference/Android UI."""
import hashlib,json,os,re,shutil,ssl,subprocess,threading
from http.server import ThreadingHTTPServer,BaseHTTPRequestHandler
from pathlib import Path
from build_native import ROOT,CACHE,VERSION,dependency_classpath


def run(*args):
    p=subprocess.run([str(a) for a in args],text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=120,env={**os.environ,'LANG':'C.UTF-8','LC_ALL':'C.UTF-8'})
    print(p.stdout)
    if p.returncode:raise RuntimeError('AI test command failed')
    return p.stdout


def main():
    work=CACHE/'ai-tests';shutil.rmtree(work,ignore_errors=True);(work/'classes').mkdir(parents=True)
    jar=dependency_classpath('/usr/share/java/com.android.json.jar')
    if not Path('/usr/share/java/com.android.json.jar').is_file():raise RuntimeError('Install libandroid-json-java (host tests only; NOT shipped).')
    names=['AiEndpoint','AgentConfig','AgentCipher','AgentRunner','AiWorkspace','AiContext','AiProtocol','AiClient','ModelCatalog','ProviderPreset','ChatProtocol','ApiConnection','ApiAdapter']
    run('javac','--release','8','-encoding','UTF-8','-cp',jar,'-d',work/'classes',*[ROOT/'android/src/com/shakil/byg/editor'/f'{n}.java' for n in names],ROOT/'tests/AiSafetyTest.java',ROOT/'tests/AiClientTest.java',ROOT/'tests/AgentWorkflowTest.java',ROOT/'tests/ModelCatalogTest.java',ROOT/'tests/ProviderPresetTest.java',ROOT/'tests/ChatProtocolTest.java')
    cp=str(work/'classes')+os.pathsep+str(jar)
    safety=run('java','-cp',cp,'AiSafetyTest',work/'safety')
    workflow=run('java','-cp',cp,'AgentWorkflowTest')
    preset=run('java','-cp',cp,'ProviderPresetTest')
    run('openssl','req','-x509','-newkey','rsa:2048','-nodes','-days','1','-subj','/CN=localhost','-addext','subjectAltName=DNS:localhost,IP:127.0.0.1','-keyout',work/'server.key','-out',work/'server.crt')
    run('keytool','-importcert','-noprompt','-alias','byg-ai-protocol-fixture','-file',work/'server.crt','-keystore',work/'trust.p12','-storetype','PKCS12','-storepass','fixture-test-only')
    requests=[]
    class Handler(BaseHTTPRequestHandler):
        def log_message(self,*args):pass
        def do_GET(self):
            requests.append({'method':'GET','path':self.path,'authorization':self.headers.get('Authorization'),'body':self.rfile.read(int(self.headers.get('Content-Length','0'))).decode()})
            if self.path.startswith('/catalog-redirect/'):
                self.send_response(307);self.send_header('Location',f'https://127.0.0.1:{server.server_port}/catalog-target/models');self.end_headers();return
            if self.path.startswith('/catalog-denied/') or self.path.startswith('/catalog-missing/'):
                self.send_response(401 if 'denied' in self.path else 404);self.end_headers();self.wfile.write(b'fixture_secret_leak');return
            self.send_response(200);self.send_header('Content-Type','application/json');self.end_headers()
            if self.path.startswith('/catalog-large/'):content=b'x'*2097153
            elif self.path.startswith('/catalog-utf8/'):content=b'\xff'
            elif self.path.startswith('/catalog-schema/'):content=b'{"models":[]}'
            elif self.path.startswith('/catalog-empty/'):content=b'{"data":[]}'
            elif self.path.startswith('/catalog-echo/'):content=json.dumps({'data':[{'id':'dummy-model-key-token'}]}).encode()
            else:content=json.dumps({'object':'list','data':[{'id':'gamma/coder'},{'id':'alpha/chat'},{'id':'alpha/chat'},{'id':'custom coder v1'}]}).encode()
            try:self.wfile.write(content)
            except (BrokenPipeError,ssl.SSLError,ConnectionResetError):pass
        def do_POST(self):
            length=int(self.headers.get('Content-Length','0'));data=self.rfile.read(length)
            requests.append({'method':'POST','path':self.path,'authorization':self.headers.get('Authorization'),'body':data.decode()})
            if self.path.startswith('/redirect/'):
                self.send_response(307);self.send_header('Location',f'https://127.0.0.1:{server.server_port}/redirect-target/chat/completions');self.end_headers();return
            if self.path.startswith('/chat-unavailable/'):
                self.send_response(404);self.end_headers();self.wfile.write(b'fixture_secret_leak');return
            if self.path.startswith('/denied/'):
                self.send_response(401);self.end_headers();self.wfile.write(b'fixture_secret_leak');return
            self.send_response(200);self.send_header('Content-Type','application/json');self.end_headers()
            if self.path.startswith('/simple-chat/'):
                posted=json.loads(data);users=sum(m['role']=='user' for m in posted['messages']);content=json.dumps({'choices':[{'message':{'content':f'Plain fixture reply #{users}'},'finish_reason':'stop'}]}).encode()
            elif self.path.startswith('/large/'):content=b'x'*524289
            elif self.path.startswith('/invalid-utf8/'):content=b'\xff'
            elif self.path.startswith('/deep/'):content=b'['*40+b'0'+b']'*40
            elif self.path.startswith('/echo/'):content=json.dumps({'choices':[{'message':{'content':'dummy-test-token'},'finish_reason':'stop'}]}).encode()
            else:content=json.dumps({'choices':[{'message':{'content':json.dumps({'summary':'TLS fixture response','files':[],'notes':'Protocol fixture, no actual AI inference.'})},'finish_reason':'stop'}]}).encode()
            try:self.wfile.write(content)
            except (BrokenPipeError,ssl.SSLError,ConnectionResetError):pass
    server=ThreadingHTTPServer(('127.0.0.1',0),Handler);context=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER);context.load_cert_chain(work/'server.crt',work/'server.key');server.socket=context.wrap_socket(server.socket,server_side=True)
    thread=threading.Thread(target=server.serve_forever,daemon=True);thread.start()
    local_server=ThreadingHTTPServer(('127.0.0.1',0),Handler);local_thread=threading.Thread(target=local_server.serve_forever,daemon=True);local_thread.start()
    try:
        args=('java',f'-Djavax.net.ssl.trustStore={work/"trust.p12"}','-Djavax.net.ssl.trustStorePassword=fixture-test-only','-cp',cp)
        bases=(f'https://127.0.0.1:{server.server_port}',f'http://127.0.0.1:{local_server.server_port}')
        network=run(*args,'AiClientTest',*bases)
        model_tests=run(*args,'ModelCatalogTest',*bases)
        chat_tests=run(*args,'ChatProtocolTest',*bases)
    finally:server.shutdown();server.server_close();thread.join();local_server.shutdown();local_server.server_close();local_thread.join()
    assert len(requests)==23 and requests[0]['authorization']=='Bearer dummy-test-token' and requests[1]['authorization'] is None
    assert not any('redirect-target' in r['path'] for r in requests)
    directories=[r for r in requests if r['method']=='GET'];assert len(directories)==11 and all(not r['body'] and r['path'].endswith('/models') for r in directories)
    assert directories[0]['authorization']=='Bearer dummy-model-key-token' and directories[1]['authorization'] is None and directories[2]['authorization'] is None
    assert not any('catalog-target' in r['path'] or 'cancelled' in r['path'] or 'catalog-injection' in r['path'] for r in requests)
    chat=[r for r in requests if r['path'].startswith('/simple-chat/')];assert len(chat)==2 and all(r['authorization']=='Bearer dummy-chat-key' for r in chat)
    assert len(json.loads(chat[1]['body'])['messages'])==4 and all('project_context' not in r['body'] for r in chat)
    body=json.loads(requests[0]['body']);assert body['model']=='fixture/model' and body['stream'] is False and len(body['messages'])==2
    checks=re.findall(r'^PASS (.+)$',safety+'\n'+network+'\n'+workflow+'\n'+model_tests+'\n'+preset+'\n'+chat_tests,re.M)
    report={'version':VERSION,'jvm_checks_passed':len(checks),'jvm_checks':checks,'tls_and_keyless_local_fixture_requests':len(requests),'model_directory_get_requests':len(directories),'model_list_gets_sent_no_prompt_or_project_body':True,'gemini_endpoint_and_json_contract_checked_with_fixtures_not_live_google':True,'plain_chat_actual_tls_posts':2,'parallel_and_staged_team_code_executed_against_transport_fixtures':True,'tls_host_and_certificate_verification_enabled':True,'protocol_fixture_only_not_real_ai_inference':True,'android_keystore_ui_or_phone_executed':False,'test_json_library':'Debian libandroid-json-java, Apache-2.0, host classpath only; Android uses platform org.json','test_json_jar_sha256':hashlib.sha256(Path('/usr/share/java/com.android.json.jar').read_bytes()).hexdigest(),'scope':'Real JVM execution of HTTPS policy/client, protocol parsing, request context, actual filesystem proposal/apply/backup/undo safeguards. No real model quality, Android UI/lifecycle or device key storage test.'}
    (ROOT/'docs/ai-tests.json').write_text(json.dumps(report,indent=2)+'\n')
    print('AI JVM CHECKS:',len(checks),'passed. Real model inference and Android UI: NOT tested.')


if __name__=='__main__':main()
