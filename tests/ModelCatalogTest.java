/* Model picker parser and real GET client exercised against protocol fixtures. NOT AI inference. MIT. */
import com.shakil.byg.editor.*;
import java.io.*;
import java.util.*;
import org.json.*;

public final class ModelCatalogTest {
    static int count;
    interface Task{void run()throws Exception;}
    static void ok(boolean x,String name){if(!x)throw new AssertionError(name);count++;System.out.println("PASS "+name);}
    static IOException error(Task t)throws Exception{try{t.run();}catch(IOException e){return e;}throw new AssertionError("Expected failure");}
    static String directory(String... ids)throws Exception{JSONArray a=new JSONArray();for(String id:ids)a.put(new JSONObject().put("id",id).put("object","model"));return new JSONObject().put("object","list").put("data",a).toString();}
    public static void main(String[] args)throws Exception{
        ModelCatalog parsed=ModelCatalog.parse(directory("gamma/coder","alpha/chat","alpha/chat"));ok(parsed.ids.equals(Arrays.asList("alpha/chat","gamma/coder")),"API model IDs are sorted and deduplicated, not replaced by preset names");
        try{parsed.ids.add("invented");throw new AssertionError("mutable list");}catch(UnsupportedOperationException expected){ok(true,"Loaded directory cannot be changed through the public model list");}
        ok(ModelCatalog.parse(directory()).ids.isEmpty(),"Empty API directory does not fabricate model choices");
        ok(error(()->ModelCatalog.parse("{\"models\":[\"invented\"]}")).getMessage().contains("compatible"),"Unsupported non-compatible directory schema requires manual entry, not guessed models");
        JSONArray invalid=new JSONArray().put(new JSONObject().put("id","valid/model")).put(new JSONObject().put("id","bad\nmodel")).put("wrong record").put(new JSONObject().put("id",17));ModelCatalog filtered=ModelCatalog.parse(new JSONObject().put("data",invalid).toString());
        ok(filtered.ids.equals(Arrays.asList("valid/model"))&&filtered.skipped==3,"Malformed/control-character model records are skipped without hiding valid models");
        ok(ModelCatalog.parse(directory("custom coder v1")).ids.equals(Arrays.asList("custom coder v1")),"Real provider model IDs containing internal spaces remain selectable");
        ok(ModelCatalog.parse(directory("Alpha","alpha")).ids.size()==2,"Case-sensitive provider model identities are preserved");
        JSONArray many=new JSONArray();for(int i=0;i<300;i++)many.put(new JSONObject().put("id","model-"+i));ModelCatalog limited=ModelCatalog.parse(new JSONObject().put("data",many).toString());ok(limited.ids.size()==300&&!limited.limited&&limited.complete,"All 300 API IDs remain visible; no first-256 truncation");
        JSONArray over=new JSONArray();for(int i=0;i<20001;i++)over.put(new JSONObject().put("id","m"));ok(error(()->ModelCatalog.parse(new JSONObject().put("data",over).toString())).getMessage().contains("20000"),"Directory record visits have a hard bound");
        ok(error(()->ModelCatalog.parse(String.join("",Collections.nCopies(2097153,"x")))).getMessage().contains("2 MiB"),"Direct parser also enforces directory byte budget");
        ok(AiEndpoint.models("https://server.example/v1/",false).toString().equals("https://server.example/v1/models"),"Model discovery targets the exact approved API base plus /models");
        ok(parsed.describe().contains("not a verified chat connection"),"Listing models never claims a tested inference connection");
        AgentConfig selected=new AgentConfig(AgentConfig.id(),AgentConfig.id(),"My model","https://server.example/v1",parsed.ids.get(1),"",false,false);String request=AiProtocol.request(selected,AiProtocol.Stage.INDIVIDUAL,"Question",AiContext.capture(null,false,Collections.emptyList()),new JSONObject());
        ok(new JSONObject(request).getString("model").equals("gamma/coder"),"An API-selected model ID becomes the actual outgoing chat request model");
        ok(ModelCatalog.parse(directory("\uD800")).ids.isEmpty(),"Malformed surrogate model identifiers are not exposed as choices");
        ok(ModelCatalog.parse(directory(" leading","trailing ")).ids.isEmpty(),"IDs that cannot be preserved by the manual field are reported invalid");
        String secret="dummy-model-key-token";ok(ModelCatalog.parse(AiProtocol.redact(directory(secret),secret)).ids.isEmpty(),"Echoed private credentials cannot become selectable model IDs");
        String tls=args[0],local=args[1];ModelCatalog remote=new AiClient().models(tls+"/catalog-ok",secret,false);
        ok(remote.ids.equals(Arrays.asList("alpha/chat","custom coder v1","gamma/coder")),"Real authenticated HTTPS GET retrieves server model IDs for the picker");
        ok(new AiClient().models(tls+"/catalog-anonymous","",false).ids.size()==3,"Compatible public/keyless HTTPS model directories work");
        ok(new AiClient().models(local+"/catalog-local","",true).ids.size()==3,"Explicit keyless private local HTTP GET retrieves model choices");
        ok(error(()->new AiClient().models(tls+"/catalog-redirect",secret,false)).getMessage().contains("redirect refused"),"GET model-directory redirects never receive forwarded credentials");
        IOException denied=error(()->new AiClient().models(tls+"/catalog-denied",secret,false));ok(denied.getMessage().contains("401")&&!denied.getMessage().contains("fixture_secret_leak"),"Model-list authentication errors suppress private provider response bodies");
        ok(error(()->new AiClient().models(tls+"/catalog-missing",secret,false)).getMessage().contains("404"),"Missing /models support is a real error; UI can keep manual model entry");
        ok(new AiClient().models(tls+"/catalog-empty",secret,false).ids.isEmpty(),"A successful but empty real directory stays empty");
        ok(error(()->new AiClient().models(tls+"/catalog-large",secret,false)).getMessage().contains("2 MiB"),"GET metadata response streaming has an explicit 2 MiB per-page guard");
        ok(error(()->new AiClient().models(tls+"/catalog-utf8",secret,false)).getMessage().contains("UTF-8"),"Invalid directory UTF-8 is rejected before picker display");
        ok(error(()->new AiClient().models(tls+"/catalog-schema",secret,false)).getMessage().contains("compatible"),"Real incompatible directory bodies do not become a fake list");
        ok(new AiClient().models(tls+"/catalog-echo",secret,false).ids.isEmpty(),"Actual GET credential echoes are redacted and removed from model choices");
        AiClient cancelled=new AiClient();cancelled.cancel();ok(error(()->cancelled.models(tls+"/catalog-cancelled",secret,false)).getMessage().contains("cancelled"),"A pre-cancelled directory request never contacts the server");
        ok(error(()->new AiClient().models(local+"/catalog-private",secret,true)).getMessage().contains("HTTPS"),"Model-list loading cannot send private credentials over local HTTP");
        ok(error(()->new AiClient().models("http://8.8.8.8/v1","",true)).getMessage().contains("HTTPS"),"Model discovery cannot opt into public cleartext HTTP");
        ok(error(()->new AiClient().models(tls+"/catalog-injection","bad\r\nHeader: injected",false)).getMessage().contains("key"),"Directory authorization rejects header-injection keys before connection");
        System.out.println("MODEL_CATALOG_CHECKS "+count);
    }
}
