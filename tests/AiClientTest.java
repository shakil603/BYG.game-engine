/* Real HTTPS client exercised against a local TLS protocol fixture, NOT an AI model. MIT. */
import com.shakil.byg.editor.*;
import java.io.*;
import java.util.*;

public final class AiClientTest {
    static int count;
    interface Task{void run()throws Exception;}
    static void ok(boolean x,String name){if(!x)throw new AssertionError(name);count++;System.out.println("PASS "+name);}
    static IOException error(Task t)throws Exception{try{t.run();}catch(IOException e){return e;}throw new AssertionError("Expected failure");}
    public static void main(String[] args)throws Exception{
        String base=args[0],model="fixture/model",body=AiProtocol.request(new AgentConfig(AgentConfig.id(),AgentConfig.id(),"TLS fixture",base,model,"",false,false),AiProtocol.Stage.TEST,"Test protocol only",AiContext.capture(null,false,Collections.emptyList()),new org.json.JSONObject());
        String response=new AiClient().complete(base+"/ok",model,"dummy-test-token",body);
        ok(AiProtocol.parse(response,AiProtocol.Stage.INDIVIDUAL).summary.equals("TLS fixture response"),"Real TLS chat POST is decoded into a read-only answer");
        ok(new AiClient().complete(base+"/no-key",model,"",body).contains("choices"),"Unauthenticated private model servers are supported without inventing an API key");
        IOException redirect=error(()->new AiClient().complete(base+"/redirect",model,"dummy-test-token",body));ok(redirect.getMessage().contains("redirect refused"),"HTTPS redirects are refused rather than forwarding credentials");
        IOException denied=error(()->new AiClient().complete(base+"/denied",model,"dummy-test-token",body));ok(denied.getMessage().contains("401")&&!denied.getMessage().contains("fixture_secret_leak"),"Authentication errors do not echo provider bodies or credentials");
        ok(error(()->new AiClient().complete(base+"/large",model,"",body)).getMessage().contains("512 KiB"),"Oversized streamed response is rejected");
        ok(error(()->new AiClient().complete(base+"/invalid-utf8",model,"",body)).getMessage().contains("UTF-8"),"Malformed UTF-8 response is rejected");
        AiClient cancelled=new AiClient();cancelled.cancel();ok(error(()->cancelled.complete(base+"/cancelled",model,"",body)).getMessage().contains("cancelled"),"Pre-cancelled request performs no connection");
        String huge=String.join("",Collections.nCopies(131073,"x"));ok(error(()->new AiClient().complete(base+"/large-request",model,"",huge)).getMessage().contains("upload size"),"Oversized request is blocked before upload");
        ok(error(()->new AiClient().complete(base+"/invalid-model","bad\nmodel","",body)).getMessage().toLowerCase(Locale.ROOT).contains("model identifier"),"Invalid model blocks a network call");
        ok(error(()->new AiClient().complete(base+"/invalid-key",model,"bad\r\nkey",body)).getMessage().contains("API key"),"Header-injection credential blocks a network call");
        ok(error(()->new AiClient().complete("http://127.0.0.1/v1",model,"",body)).getMessage().contains("HTTPS"),"Runtime client refuses non-TLS endpoints");
        String echo=new AiClient().complete(base+"/echo",model,"dummy-test-token",body);
        ok(!echo.contains("dummy-test-token")&&echo.contains("REDACTED API KEY"),"Echoed API credential is redacted before display or team forwarding");
        ok(error(()->new AiClient().complete(base+"/deep",model,"",body)).getMessage().contains("nesting"),"Excessive JSON nesting is rejected before platform parsing");
        String local=args[1];ok(new AiClient().complete(local+"/local",model,"",body,true).contains("choices"),"Explicit keyless loopback HTTP model server can be contacted");
        ok(error(()->new AiClient().complete(local+"/key",model,"private-token",body,true)).getMessage().contains("HTTPS"),"Private keys are never sent over opted-in local HTTP");
        ok(error(()->new AiClient().complete("http://8.8.8.8/v1",model,"",body,true)).getMessage().contains("HTTPS"),"Local opt-in does not permit public cleartext HTTP");
        System.out.println("AI_NETWORK_CHECKS "+count);
    }
}
