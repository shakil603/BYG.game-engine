/* Official Gemini endpoint/JSON contract checks. Fixtures, NOT live Google access. MIT. */
import com.shakil.byg.editor.*;
import java.io.*;
import java.util.*;
import org.json.*;

public final class ProviderPresetTest {
    static int count;
    static void ok(boolean v,String name){if(!v)throw new AssertionError(name);count++;System.out.println("PASS "+name);}
    public static void main(String[] args)throws Exception{
        String base=ProviderPreset.base(0,"",false);
        ok(base.equals("https://generativelanguage.googleapis.com/v1beta/openai"),"Gemini setup resolves Google's documented endpoint without any user URL");
        ok(ProviderPreset.base(0,"https://not-google.invalid/v1",true).equals(base),"Hidden custom/local values cannot redirect a selected Gemini service");
        ok(ProviderPreset.isGemini(base)&&ProviderPreset.isGemini(base+"/"),"Gemini recognition accepts only the documented preset with optional trailing slash");
        ok(!ProviderPreset.isGemini("https://generativelanguage.googleapis.com.attacker.invalid/v1beta/openai"),"Lookalike host cannot inherit the trusted Gemini preset label");
        ok(!ProviderPreset.isGemini(base+"?key=x")&&!ProviderPreset.isGemini("http://generativelanguage.googleapis.com/v1beta/openai"),"Query-key/insecure variants are not Gemini presets");
        ok(ProviderPreset.choice(base)==0&&ProviderPreset.choice("https://private.invalid/v1")==1,"Existing custom configurations remain custom instead of being moved to Google");
        ok(ProviderPreset.base(1,"https://private.invalid/v1/",false).equals("https://private.invalid/v1"),"Advanced custom API addresses remain available and normalized");
        ok(ProviderPreset.base(1,"http://127.0.0.1:8080/v1",true).startsWith("http:"),"Explicit keyless local server setup remains separate from Gemini");
        ok(AiEndpoint.models(base,false).toString().equals(base+"/models"),"Gemini model lookup targets the documented compatible /models route");
        ok(AiEndpoint.chat(base,false).toString().equals(base+"/chat/completions"),"Gemini calls use the documented compatible chat route");
        String id="models/gemini-fixture-coder";
        ok(ProviderPreset.model(base,id).equals("gemini-fixture-coder"),"Google resource-prefix model IDs become canonical chat IDs");
        ok(ProviderPreset.model("https://other.invalid/v1",id).equals(id),"Other providers' models/ identifiers are not rewritten");
        JSONObject directory=new JSONObject().put("data",new JSONArray().put(new JSONObject().put("id",id)).put(new JSONObject().put("id","gemini-fixture-coder")));
        ok(ModelCatalog.parse(directory.toString(),true).ids.equals(Arrays.asList("gemini-fixture-coder")),"Gemini API-reported prefixed/unprefixed IDs are normalized and deduplicated, not invented");
        ok(ModelCatalog.parse(directory.toString()).ids.size()==2,"Default compatible directory parser preserves non-Google IDs");
        AgentConfig cfg=new AgentConfig(AgentConfig.id(),AgentConfig.id(),"My Gemini",base,id,"",false,true);AiContext.Snapshot empty=AiContext.capture(null,false,Collections.emptyList());
        JSONObject test=new JSONObject(AiProtocol.request(cfg,AiProtocol.Stage.TEST,"Reply OK",empty,new JSONObject()));
        ok(test.getString("model").equals("gemini-fixture-coder"),"Gemini selected model is canonicalized before the human previews the actual request");
        ok(test.getInt("max_tokens")==2048&&test.getString("reasoning_effort").equals("low"),"Gemini connection tests allow a bounded thinking/output budget instead of an inadequate 64 tokens");
        JSONObject work=new JSONObject(AiProtocol.request(cfg,AiProtocol.Stage.WORK,"Task",empty,new JSONObject()));
        ok(work.getInt("max_tokens")==8192&&work.getString("reasoning_effort").equals("low"),"Gemini work requests have an explicit larger bounded output budget with low reasoning");
        AgentConfig custom=new AgentConfig(AgentConfig.id(),AgentConfig.id(),"Other","https://other.invalid/v1","gemini-fixture-coder","",false,false);JSONObject other=new JSONObject(AiProtocol.request(custom,AiProtocol.Stage.TEST,"Reply OK",empty,new JSONObject()));
        ok(other.getInt("max_tokens")==64&&!other.has("reasoning_effort"),"Gemini-specific parameters are not injected into custom providers by model name alone");
        AgentConfig nonReasoning=new AgentConfig(AgentConfig.id(),AgentConfig.id(),"Other Google model",base,"gemma-fixture","",false,true);JSONObject gemma=new JSONObject(AiProtocol.request(nonReasoning,AiProtocol.Stage.TEST,"Reply OK",empty,new JSONObject()));
        ok(!gemma.has("reasoning_effort"),"Non-Gemini model families are not forced to support Gemini reasoning controls");
        ok(!test.toString().contains("AIza")&&!test.toString().contains("Authorization"),"Provider convenience does not insert a credential into prompt/model JSON");
        ok(ProviderPreset.label(base).equals("Gemini (Google AI Studio)"),"Default service name is explicit without making the user type a URL");
        System.out.println("PROVIDER_PRESET_CHECKS "+count);
    }
}
