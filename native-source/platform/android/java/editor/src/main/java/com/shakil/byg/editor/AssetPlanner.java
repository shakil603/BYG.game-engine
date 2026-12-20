/* Original BYG AI-assisted asset search. MIT. AI proposes a query, not credentials/URLs/file writes. */
package com.shakil.byg.editor;
import java.io.IOException;
import org.json.*;

public final class AssetPlanner {
    private AssetPlanner(){}
    public static String request(AgentConfig cfg,String task)throws IOException{
        if(task==null||task.trim().isEmpty()||task.length()>2000)throw new IOException("Describe the required 3D asset in at most 2000 characters.");
        try{
            String rules="You help a mobile 2D/3D game editor search Sketchfab's downloadable CC0 or CC BY 3D assets. Convert the user's need to a short English model-search query. Return only JSON {\"query\":\"short search words\",\"notes\":\"brief selection advice\"}. Do not claim to download/import anything. You have no tools or secrets. No URLs, credentials, scripts, model IDs or file operations. The app independently filters licenses; a human reviews/approves any download and import.";
            JSONObject b=new JSONObject().put("model",ChatProtocol.modelId(cfg.base,cfg.model)).put("stream",false).put("temperature",0.2).put("max_tokens",ProviderPreset.isGemini(cfg.base)?2048:256).put("messages",new JSONArray().put(new JSONObject().put("role","system").put("content",rules)).put(new JSONObject().put("role","user").put("content",task)));
            if(ProviderPreset.lowReasoning(cfg.base,cfg.model))b.put("reasoning_effort","low");return b.toString();
        }catch(JSONException e){throw new IOException("Could not prepare AI asset search.");}
    }
    public static final class Query {public final String text,notes;Query(String text,String notes){this.text=text;this.notes=notes;}}
    public static Query reply(String body)throws IOException{
        ChatProtocol.Reply r=ChatProtocol.reply(body);if(r.partial)throw new IOException("AI asset query was incomplete. Use ordinary Search instead.");String text=r.text.trim();if(text.startsWith("```json")&&text.endsWith("```"))text=text.substring(7,text.length()-3).trim();
        try{JSONObject o=new JSONObject(AiProtocol.redact(text,""));if(o.length()>2||!(o.opt("query") instanceof String)||o.has("notes")&&!(o.opt("notes") instanceof String))throw new IOException("AI did not return a safe search query.");String q=o.getString("query").trim();SketchfabClient.query(q);if(q.contains("://")||q.contains("\\")||q.contains("\n")||q.contains("\r"))throw new IOException("AI may propose search words only, not URLs or commands.");String notes=o.optString("notes","");if(notes.length()>1000)notes=notes.substring(0,1000);return new Query(q,notes);}catch(JSONException e){throw new IOException("AI query could not be read. Use ordinary Search instead.");}
    }
}
