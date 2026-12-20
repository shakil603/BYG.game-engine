/* Plain conversation protocol + actual TLS fixture calls; not Google inference. MIT. */
import com.shakil.byg.editor.*;
import java.io.*;
import java.util.*;
import org.json.*;

public final class ChatProtocolTest {
    static int count;
    interface Task{void run()throws Exception;}
    static void ok(boolean x,String name){if(!x)throw new AssertionError(name);count++;System.out.println("PASS "+name);}
    static void blocked(String name,Task task)throws Exception{try{task.run();}catch(IOException expected){ok(true,name);return;}throw new AssertionError(name);}
    static String answer(String text,String finish)throws Exception{return new JSONObject().put("choices",new JSONArray().put(new JSONObject().put("message",new JSONObject().put("content",text)).put("finish_reason",finish))).toString();}
    public static void main(String[] args)throws Exception{
        String base=ProviderPreset.GEMINI_BASE;AgentConfig cfg=new AgentConfig(AgentConfig.id(),AgentConfig.id(),"Chat",base,ChatProtocol.DEFAULT_MODEL,"",false,true);
        ok(ChatProtocol.modelId(base,"Gemini 2.5 Flash").equals("gemini-2.5-flash"),"Human-readable Gemini 2.5 Flash maps to the actual API identifier");
        ok(ChatProtocol.modelId(base,"gemini-2.5-flash").equals("gemini-2.5-flash"),"Exact API model IDs remain usable without model loading");
        ok(ChatProtocol.label(base,"gemini-2.5-flash").equals("Gemini 2.5 Flash"),"Default chat header uses the requested friendly model label");
        ChatProtocol.Request first=ChatProtocol.request(cfg,Collections.emptyList(),"Hello");JSONObject f=new JSONObject(first.body);JSONArray m=f.getJSONArray("messages");
        ok(m.length()==2&&m.getJSONObject(1).getString("content").equals("Hello"),"First Send contains only system instructions and the typed message");
        ok(f.getString("model").equals("gemini-2.5-flash")&&!first.body.contains("selected_files")&&!first.body.contains("project_context"),"Simple chat has the exact chosen model and no automatic project context");
        ok(m.getJSONObject(0).getString("content").contains("not a mandatory JSON")&&!m.getJSONObject(0).getString("content").contains("Return one JSON object"),"Natural chat is not forced into the old file-proposal JSON workflow");
        ok(!first.body.contains("API_KEY")&&!first.body.contains("Authorization"),"Credential is absent from conversation JSON");
        List<ChatProtocol.Turn> history=new ArrayList<>();history.add(new ChatProtocol.Turn("First question","First actual answer"));ChatProtocol.Request follow=ChatProtocol.request(cfg,history,"Follow up");JSONArray next=new JSONObject(follow.body).getJSONArray("messages");
        ok(next.length()==4&&next.getJSONObject(2).getString("content").equals("First actual answer"),"Follow-up messages include previous real assistant replies");
        ok(follow.historyPairs==1&&follow.omittedPairs==0,"Conversation history counts are explicit");
        List<ChatProtocol.Turn> many=new ArrayList<>();for(int i=0;i<20;i++)many.add(new ChatProtocol.Turn("q"+i,"a"+i));ChatProtocol.Request bounded=ChatProtocol.request(cfg,many,"last");ok(bounded.historyPairs==12&&bounded.omittedPairs==8,"Only bounded recent conversation pairs are sent");
        List<ChatProtocol.Turn> large=new ArrayList<>();String huge=String.join("",Collections.nCopies(60000,"x"));for(int i=0;i<12;i++)large.add(new ChatProtocol.Turn("q",huge));ChatProtocol.Request budget=ChatProtocol.request(cfg,large,"last");ok(budget.body.getBytes("UTF-8").length<=131072&&budget.omittedPairs>0,"Older pairs are dropped to respect the real upload budget");
        blocked("Blank message never becomes a hidden API request",()->ChatProtocol.request(cfg,history,"  "));
        blocked("Oversized typed message is refused",()->ChatProtocol.request(cfg,history,String.join("",Collections.nCopies(8001,"x"))));
        ChatProtocol.Reply reply=ChatProtocol.reply(answer("Normal conversational reply","stop"));ok(reply.text.equals("Normal conversational reply")&&!reply.partial,"Natural text responses appear without model-schema requirements");
        ok(ChatProtocol.reply(answer("Partial response","length")).partial,"Output-limited responses are honestly marked partial");
        String longText=String.join("",Collections.nCopies(70000,"x"));ChatProtocol.Reply capped=ChatProtocol.reply(answer(longText,"stop"));ok(capped.partial&&capped.text.length()<=64000,"Display/session reply length is bounded for a phone");
        blocked("Empty provider replies are errors, not simulated chat",()->ChatProtocol.reply(answer("","stop")));
        String tool=new JSONObject().put("choices",new JSONArray().put(new JSONObject().put("message",new JSONObject().put("content","tool").put("tool_calls",new JSONArray().put(new JSONObject()))))).toString();blocked("Simple chat never executes model tools",()->ChatProtocol.reply(tool));
        ok(ChatProtocol.error(new IOException("Model server returned HTTP 401.")).contains("key rejected"),"Authentication failures have an understandable message");
        ok(ChatProtocol.error(new IOException("Model server returned HTTP 404.")).contains("Model unavailable"),"Unavailable Gemini model does not masquerade as a UI connection success");
        ok(ChatProtocol.error(new IOException("Model server returned HTTP 429.")).contains("quota"),"Quota failures remain explicit");
        String tls=args[0];AiClient client=new AiClient();String result=client.complete(tls+"/simple-chat",cfg.model,"dummy-chat-key",first.body);ChatProtocol.Reply live=ChatProtocol.reply(result);
        ok(live.text.equals("Plain fixture reply #1"),"Actual TLS Send receives a natural conversation reply");
        history.clear();history.add(new ChatProtocol.Turn("Hello",live.text));String body2=ChatProtocol.request(cfg,history,"Follow up").body;ChatProtocol.Reply second=ChatProtocol.reply(new AiClient().complete(tls+"/simple-chat",cfg.model,"dummy-chat-key",body2));ok(second.text.equals("Plain fixture reply #2"),"Actual second TLS call carries the first conversation pair");
        String failure="";try{new AiClient().complete(tls+"/chat-unavailable",cfg.model,"dummy-chat-key",first.body);}catch(IOException e){failure=ChatProtocol.error(e);}ok(failure.contains("Model unavailable"),"Actual HTTP model-unavailable response becomes a chat error, not fake content");
        System.out.println("CHAT_PROTOCOL_CHECKS "+count);
    }
}
