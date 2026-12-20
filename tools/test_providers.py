#!/usr/bin/env python3
"""Real HTTPS multi-protocol/full-pagination fixtures. Dummy key, not live model inference."""
import json,os,re,shutil,ssl,subprocess,threading
from pathlib import Path
from http.server import BaseHTTPRequestHandler,ThreadingHTTPServer
from urllib.parse import urlsplit,parse_qs
from build_native import ROOT,CACHE,VERSION,dependency_classpath

def run(*cmd):
    result=subprocess.run([str(x) for x in cmd],text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=150,env={**os.environ,'LANG':'C.UTF-8','LC_ALL':'C.UTF-8'})
    print(result.stdout)
    if result.returncode:raise RuntimeError('Provider fixture test failed')
    return result.stdout

def main():
    work=CACHE/'provider-tests';shutil.rmtree(work,ignore_errors=True);(work/'classes').mkdir(parents=True);jar=dependency_classpath('/usr/share/java/com.android.json.jar')
    names=['AiEndpoint','AgentConfig','AgentCipher','AgentRunner','AiWorkspace','AiContext','AiProtocol','AiClient','ModelCatalog','ProviderPreset','ChatProtocol','ApiConnection','ApiAdapter']
    run('javac','--release','8','-encoding','UTF-8','-cp',jar,'-d',work/'classes',*[ROOT/'android/src/com/shakil/byg/editor'/f'{name}.java' for name in names],ROOT/'tests/ApiProvidersTest.java')
    run('openssl','req','-x509','-newkey','rsa:2048','-nodes','-days','1','-subj','/CN=localhost','-addext','subjectAltName=DNS:localhost,IP:127.0.0.1','-keyout',work/'server.key','-out',work/'server.crt')
    run('keytool','-importcert','-noprompt','-alias','byg-provider-fixture','-file',work/'server.crt','-keystore',work/'trust.p12','-storetype','PKCS12','-storepass','fixture-only')
    requests=[]
    class Handler(BaseHTTPRequestHandler):
        def log_message(self,*args):pass
        def record(self):
            req={'method':self.command,'url':self.path,'headers':dict(self.headers),'body':self.rfile.read(int(self.headers.get('Content-Length','0'))).decode()};requests.append(req);return req
        def send(self,body,status=200,link=None):
            data=json.dumps(body).encode();self.send_response(status);self.send_header('Content-Type','application/json');self.send_header('Content-Length',str(len(data)))
            if link:self.send_header('Link',link)
            self.end_headers()
            try:self.wfile.write(data)
            except (ssl.SSLError,ConnectionResetError,BrokenPipeError):pass
        def do_GET(self):
            self.record();parsed=urlsplit(self.path);route=parsed.path.split('/')[1];q=parse_qs(parsed.query);page='page' in q or 'cursor' in q or 'pageToken' in q or 'after_id' in q;link=None
            if route in ['gemini','anthropic']:
                entries=[{'name':'models/model-b' if page else 'models/model-a'}] if route=='gemini' else [{'id':'model-b' if page else 'model-a'}]
                result={'models':entries} if route=='gemini' else {'data':entries,'has_more':not page,'last_id':'model-a'}
                if route=='gemini' and not page:result['nextPageToken']='page two/+ token'
            elif route in ['ollama','local']:result={'models':[{'model':'local-fixture:Q4'}]}
            elif route in ['paged','linked','cursor']:
                result={'data':[{'id':f'listed-{i}'} for i in (range(300,301) if page else range(300))]}
                if not page:
                    if route=='paged':result['next']='?page=2'
                    elif route=='cursor':result['next_cursor']='second/+ cursor'
                    else:link=f'<https://127.0.0.1:{server.server_port}/{route}/models?page=2>; rel="next"'
            elif route=='repeated':result={'data':[{'id':'one'}],'next':'?page=repeat'}
            elif route=='foreign':result={'data':[{'id':'one'}],'next':'https://foreign.invalid/never-forward/models?page=2'}
            elif route=='later-denied':
                if page:self.send({'error':'private_fixture_error'},401);return
                result={'data':[{'id':'one'}],'next':'?page=2'}
            elif route=='unknown-more':result={'data':[{'id':'one'}],'has_more':True}
            elif route=='page-cap':
                number=int(q.get('page',['1'])[0]);result={'data':[{'id':f'model-{number}'}],'next':f'?page={number+1}'}
            elif route=='cancel':result={'data':[{'id':'one'}],'next':'?page=2'}
            else:result={'data':[{'id':'fixture/model'}]}
            self.send(result,link=link)
        def do_POST(self):
            request=self.record();route=urlsplit(self.path).path.split('/')[1];p='ollama' if route=='local' else route;data=json.loads(request['body'])
            if p=='anthropic':result={'content':[{'type':'text','text':f'TLS {p} reply'}],'stop_reason':'end_turn'}
            elif p=='gemini':result={'candidates':[{'content':{'parts':[{'text':f'TLS {p} reply'}]},'finishReason':'STOP'}]}
            elif p=='responses':result={'output':[{'type':'message','content':[{'type':'output_text','text':f'TLS {p} reply'}]}],'status':'completed'}
            elif p=='ollama':result={'message':{'role':'assistant','content':f'TLS {p} reply'},'done':True}
            else:result={'choices':[{'message':{'content':f'TLS {p} reply'},'finish_reason':'stop'}]}
            self.send(result)
    server=ThreadingHTTPServer(('127.0.0.1',0),Handler);context=ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER);context.load_cert_chain(work/'server.crt',work/'server.key');server.socket=context.wrap_socket(server.socket,server_side=True);thread=threading.Thread(target=server.serve_forever,daemon=True);thread.start();local=ThreadingHTTPServer(('127.0.0.1',0),Handler);local_thread=threading.Thread(target=local.serve_forever,daemon=True);local_thread.start()
    try:output=run('java',f'-Djavax.net.ssl.trustStore={work/"trust.p12"}','-Djavax.net.ssl.trustStorePassword=fixture-only','-cp',str(work/'classes')+os.pathsep+str(jar),'ApiProvidersTest',f'https://127.0.0.1:{server.server_port}',f'http://127.0.0.1:{local.server_port}')
    finally:server.shutdown();server.server_close();thread.join();local.shutdown();local.server_close();local_thread.join()
    for r in requests:
        headers={k.lower():v for k,v in r['headers'].items()};route=urlsplit(r['url']).path.split('/')[1]
        expected='x-api-key' if route in ['anthropic','openai_x_key'] else 'x-goog-api-key' if route=='gemini' else 'api-key' if route=='openai_api_key' else None if route=='local' else 'authorization'
        actual=[h for h in ['authorization','x-api-key','x-goog-api-key','api-key'] if h in headers]
        assert actual==([] if expected is None else [expected]),(route,actual)
        if expected:assert headers[expected]==('Bearer dummy-provider-key' if expected=='authorization' else 'dummy-provider-key')
        assert 'dummy-provider-key' not in r['url'] and 'dummy-provider-key' not in r['body']
        if r['method']=='GET':assert not r['body']
    assert not any('never-forward' in r['url'] for r in requests)
    assert sum(r['url'].startswith('/cancel/') for r in requests)==1
    assert sum(r['method']=='POST' for r in requests)==8
    checks=re.findall(r'^PASS (.+)$',output,re.M);report={'version':VERSION,'checks_passed':len(checks),'checks':checks,'actual_https_and_explicit_keyless_http_requests':len(requests),'native_and_compatible_text_posts':8,'all_auth_schemes_checked_no_key_in_body_or_url':True,'credentials_only_selected_origin_models_path_pagination':True,'full_catalog_without_first_256_cap':True,'pagination_limits_and_later_failure_are_explicitly_partial':True,'real_provider_keys_or_model_inference_tested':False,'android_keystore_or_phone_executed':False,'scope':'Actual Java request/response adapters and HTTPS filesystem-free fixtures, explicit local HTTP, full native/generic/Link pagination, 301 IDs/no 256 cap, repeated/foreign/later-failed/unknown/100-page/cancel boundaries. Synthetic model IDs and dummy credential, not live provider entitlement.'};(ROOT/'docs/provider-tests.json').write_text(json.dumps(report,indent=2)+'\n');print('PROVIDER CHECKS:',len(checks),'passed;',len(requests),'actual fixture requests; live provider inference NOT tested.')
if __name__=='__main__':main()
