/* Actual multi-protocol/TLS/pagination tests. Dummy credentials; no live inference. MIT. */
import com.shakil.byg.editor.*;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

public final class ApiProvidersTest {
    static int count;interface Task{void run()throws Exception;}
    static void ok(boolean pass,String name){if(!pass)throw new AssertionError(name);count++;System.out.println("PASS "+name);}
    static IOException error(Task t)throws Exception{try{t.run();}catch(IOException e){return e;}throw new AssertionError("Expected IOException");}
    static AgentConfig agent(String base,String protocol)throws Exception{return new AgentConfig(AgentConfig.id(),AgentConfig.id(),"Cross-platform",base,"fixture/model","",base.startsWith("http:"),!base.startsWith("http:"),protocol);}
    static String body(AgentConfig cfg)throws Exception{return ChatProtocol.request(cfg,Arrays.asList(new ChatProtocol.Turn("First question","First answer")),"Second question").body;}
    static String norm(String p,String json)throws Exception{return ApiAdapter.response(new ApiConnection("https://api.invalid/v1",p,false),json);}
    public static void main(String[] args)throws Exception{
        ok(ProviderPreset.SERVICES.size()==21,"Twenty cloud/local service entries plus custom are available; no forced Google selection");
        for(int i:new int[]{2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,20}){String url=ProviderPreset.base(i,"https://attacker.invalid/v1",false);ok(url.equals(ProviderPreset.SERVICES.get(i).base),"Known service ignores hidden custom redirect fields: "+ProviderPreset.SERVICES.get(i).label);}
        ok(ProviderPreset.choice("https://api.anthropic.com.attacker.invalid/v1")==1,"Provider identification uses exact approved bases, never lookalike hosts");
        ok(ProviderPreset.hint("sk-ant-dummy")==3&&ProviderPreset.hint("sk-or-v1-dummy")==4&&ProviderPreset.hint("gsk_dummy")==5&&ProviderPreset.hint("xai-dummy")==8&&ProviderPreset.hint("hf_dummy")==13&&ProviderPreset.hint("nvapi-dummy")==14&&ProviderPreset.hint("AIzaDummy")==0,"Distinctive key formats offer local hints for multiple services");
        ok(ProviderPreset.addressHint("https://api.openai.com/v1/responses")==17&&ProviderPreset.addressHint("https://api.anthropic.com/v1/messages")==3&&ProviderPreset.addressHint("https://api.anthropic.com.attacker.invalid/v1")==-1,"Known API-address hints recognize endpoints locally without probing or lookalike hosts");
        ok(ProviderPreset.hint("sk-ambiguous")==-1&&ProviderPreset.hint("unknown")==-1,"Generic key strings are not guessed or probed across providers");
        AgentConfig legacy=new AgentConfig(AgentConfig.id(),AgentConfig.id(),"Old","https://old.invalid/v1","model","",false,true);JSONObject saved=legacy.json();saved.remove("protocol");ok(AgentConfig.from(saved).protocol.equals("openai"),"Existing agents without a protocol retain their compatible API route");
        AgentConfig nativeCfg=agent("https://api.invalid/v1","anthropic");ok(AgentConfig.from(nativeCfg.json()).protocol.equals("anthropic"),"Explicit native protocols round-trip through stored configuration");
        AgentConfig changed=new AgentConfig(nativeCfg.id,nativeCfg.revision,nativeCfg.name,nativeCfg.base,nativeCfg.model,nativeCfg.instructions,false,true,"responses");ok(!changed.fingerprint().equals(nativeCfg.fingerprint()),"Approved configuration revisions include the protocol, not only the host/model");
        ok(error(()->new ApiConnection("https://api.invalid/v1","execute-shell",false))!=null,"Uninstalled arbitrary protocols cannot become executable tools");
        for(String p:ApiConnection.PROTOCOLS){ApiConnection c=new ApiConnection("https://api.invalid/v1",p,false);Map<String,String> h=c.headers("dummy-provider-key");String header=p.equals("anthropic")||p.equals("openai_x_key")?"x-api-key":p.equals("gemini")?"x-goog-api-key":p.equals("openai_api_key")?"api-key":"Authorization";ok(h.containsKey(header)&&h.size()==(p.equals("anthropic")?2:1),"Only the selected adapter's authorization scheme is used: "+p);}
        ok(error(()->new ApiConnection("http://127.0.0.1:11434","ollama",true).headers("private-dummy")).getMessage().contains("HTTPS"),"Native local APIs remain strictly keyless over HTTP");
        ApiConnection generic=new ApiConnection("https://api.invalid/v1","openai",false);ok(error(()->generic.safeNext(generic.models(),"https://foreign.invalid/v1/models?page=2")).getMessage().contains("origin/path"),"Cross-origin model pagination is refused before credential forwarding");
        ok(error(()->generic.safeNext(generic.models(),"/v1/files?page=2")).getMessage().contains("origin/path"),"Pagination cannot redirect model-list credentials to another API operation");
        ok(error(()->generic.safeNext(generic.models(),"?api_key=private")).getMessage().contains("Credentials"),"Model pagination never accepts embedded API-key query parameters");
        AgentConfig ac=agent("https://api.invalid/v1","anthropic");String canonical=body(ac);JSONObject anth=new JSONObject(ApiAdapter.request(ApiConnection.of(ac),ac.model,canonical));ok(anth.getJSONArray("messages").length()==3&&anth.getString("system").contains("BYG")&&anth.getInt("max_tokens")==2048&&!anth.has("tools"),"Anthropic request preserves bounded multi-turn text/system without tools or project uploads");
        JSONObject gem=new JSONObject(ApiAdapter.request(new ApiConnection("https://api.invalid/v1","gemini",false),ac.model,canonical));ok(gem.getJSONArray("contents").getJSONObject(1).getString("role").equals("model")&&gem.has("systemInstruction"),"Gemini native maps assistant roles to model and uses native system instruction");
        JSONObject resp=new JSONObject(ApiAdapter.request(new ApiConnection("https://api.invalid/v1","responses",false),ac.model,canonical));ok(resp.getJSONArray("input").length()==3&&resp.has("instructions")&&!resp.getBoolean("store")&&!resp.has("tools"),"Responses API gets explicit text input, no server-side store request or tool execution");
        JSONObject ollama=new JSONObject(ApiAdapter.request(new ApiConnection("https://api.invalid","ollama",false),ac.model,canonical));ok(!ollama.getBoolean("stream")&&ollama.getJSONObject("options").getInt("num_predict")==2048,"Ollama native uses bounded non-streaming chat/options format");
        JSONObject openAI=new JSONObject(ApiAdapter.request(new ApiConnection("https://api.openai.com/v1","openai",false),"gpt-5-fixture",new JSONObject(canonical).put("model","gpt-5-fixture").toString()));ok(openAI.has("max_completion_tokens")&&!openAI.has("max_tokens")&&!openAI.has("temperature"),"Known direct OpenAI reasoning families use completion-token parameters, not invalid legacy temperature");
        ok(error(()->ApiAdapter.request(generic,"different-model",canonical)).getMessage().contains("Approved model"),"Adapter cannot silently substitute another model in the approved request");
        String nativeReply="{\"content\":[{\"type\":\"thinking\",\"thinking\":\"not displayed\"},{\"type\":\"text\",\"text\":\"Visible native reply\"}],\"stop_reason\":\"max_tokens\"}";ChatProtocol.Reply parsed=ChatProtocol.reply(norm("anthropic",nativeReply));ok(parsed.text.equals("Visible native reply")&&parsed.partial,"Native response normalization displays visible text and honest output-limit state, not reasoning blocks");
        ok(error(()->norm("anthropic","{\"content\":[{\"type\":\"tool_use\"}]}" )).getMessage().contains("tools"),"Anthropic tool requests are rejected, never executed");
        ok(error(()->norm("responses","{\"output\":[{\"type\":\"function_call\"}]}" )).getMessage().contains("tools"),"Responses function calls are rejected, never executed");
        ok(error(()->norm("gemini","{\"candidates\":[{\"content\":{\"parts\":[{\"functionCall\":{}}]}}]}" )).getMessage().contains("tools"),"Gemini function calls are rejected, never executed");
        ok(error(()->norm("ollama","{\"message\":{\"content\":\"\",\"tool_calls\":[{}]}}" )).getMessage().contains("tools"),"Ollama tool requests are rejected, never executed");
        ModelCatalog mixed=ModelCatalog.parse("{\"models\":[{\"name\":\"models/text-model\",\"supportedGenerationMethods\":[\"generateContent\"]},{\"name\":\"models/embed-model\",\"supportedGenerationMethods\":[\"embedContent\"]}]}","gemini",false);ok(mixed.ids.size()==2&&mixed.details("embed-model").contains("embedContent"),"All returned IDs including embedding/non-chat models remain visible with metadata, not hidden");
        ok(ModelCatalog.parse("[{\"id\":\"array-model\"}]").ids.contains("array-model"),"Array-shaped compatible model directories are recognized without fabricated defaults");
        ok(ModelCatalog.parse("{\"models\":[{\"name\":\"local-model:Q4\"}]}","ollama",false).ids.contains("local-model:Q4"),"Ollama installed model tags preserve exact model identity");
        String tls=args[0],http=args[1],key="dummy-provider-key";
        for(String p:new String[]{"openai","responses","anthropic","gemini","ollama","openai_x_key","openai_api_key"}){
            AgentConfig cfg=agent(tls+"/"+p,p);List<Integer> updates=new ArrayList<>();ModelCatalog models=new AiClient().models(ApiConnection.of(cfg),key,(pages,modelsFound)->updates.add(modelsFound));ok(models.complete&&models.ids.size()==(p.equals("gemini")||p.equals("anthropic")?2:1),"Actual HTTPS directory and native pagination works: "+p);String received=new AiClient().complete(cfg,key,body(cfg));ok(ChatProtocol.reply(received).text.equals("TLS "+p+" reply"),"Actual HTTPS native chat/auth/response conversion works: "+p);
        }
        AgentConfig local=agent(http+"/local","ollama");ok(new AiClient().models(ApiConnection.of(local),"",(p,n)->{}).ids.size()==1&&ChatProtocol.reply(new AiClient().complete(local,"",body(local))).text.contains("ollama"),"Actual keyless HTTP Ollama list/chat uses only the explicitly allowed local server");
        for(String route:new String[]{"paged","linked","cursor"}){ModelCatalog all=new AiClient().models(tls+"/"+route,key,false);ok(all.complete&&all.pages==2&&all.ids.size()==301,"All 301 IDs across real HTTPS pages are loaded: "+route);}
        ModelCatalog repeated=new AiClient().models(tls+"/repeated",key,false);ok(!repeated.complete&&repeated.notice.contains("repeated"),"Repeated page cursors cannot loop forever or falsely claim completeness");
        ModelCatalog foreign=new AiClient().models(tls+"/foreign",key,false);ok(!foreign.complete&&foreign.notice.contains("origin/path"),"Actual foreign next-page responses remain partial and never leak the key");
        ModelCatalog denied=new AiClient().models(tls+"/later-denied",key,false);ok(!denied.complete&&denied.ids.size()==1&&denied.notice.contains("401")&&!denied.notice.contains("private_fixture_error"),"Later-page auth failure keeps already loaded IDs honestly partial without raw error bodies");
        ModelCatalog unknown=new AiClient().models(tls+"/unknown-more",key,false);ok(!unknown.complete&&unknown.notice.contains("unsupported"),"Unsupported provider pagination is labeled partial instead of pretending all models loaded");
        ModelCatalog capped=new AiClient().models(tls+"/page-cap",key,false);ok(!capped.complete&&capped.pages==100&&capped.ids.size()==100,"A 100-page mobile safety stop is explicit, never a silently incomplete catalog");
        AiClient cancel=new AiClient();ModelCatalog cancelResult;try{cancel.models(new ApiConnection(tls+"/cancel","openai",false),key,(p,n)->cancel.cancel());throw new AssertionError("cancel not checked");}catch(IOException e){ok(e.getMessage().contains("cancelled"),"Cancellation after one page prevents later metadata requests/results");}
        System.out.println("PROVIDER_CHECKS "+count);
    }
}
