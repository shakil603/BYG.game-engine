/* Original BYG protocol adapters. MIT. Text only; no SDK/tools/media execution.
 * Internal messages stay reviewable; native wire JSON is explicitly converted. */
package com.shakil.byg.editor;
import java.io.IOException;
import java.util.*;
import org.json.*;

public final class ApiAdapter {
    private ApiAdapter(){}
    public static String request(ApiConnection c,String model,String canonical)throws IOException{
        try{
            JSONObject in=new JSONObject(AiProtocol.redact(canonical,""));if(!in.getString("model").equals(model))throw new IOException("Approved model differs from request model.");JSONArray messages=in.getJSONArray("messages");String p=c.protocol;
            if(p.startsWith("openai")){
                if(c.base.equals("https://api.openai.com/v1")&&(model.matches("o[0-9].*")||model.startsWith("gpt-5")||model.startsWith("gpt-6"))){in.remove("temperature");in.put("max_completion_tokens",in.optInt("max_tokens",2048));in.remove("max_tokens");}return in.toString();
            }
            StringBuilder system=new StringBuilder();JSONArray ordinary=new JSONArray(),contents=new JSONArray();
            for(int i=0;i<messages.length();i++){JSONObject m=messages.getJSONObject(i);String role=m.getString("role"),text=m.getString("content");if(!Arrays.asList("system","user","assistant").contains(role))throw new IOException("This text adapter does not execute model tools.");if(role.equals("system")){if(system.length()>0)system.append('\n');system.append(text);}else{ordinary.put(new JSONObject().put("role",role).put("content",text));contents.put(new JSONObject().put("role",role.equals("assistant")?"model":"user").put("parts",new JSONArray().put(new JSONObject().put("text",text))));}}
            int tokens=in.optInt("max_tokens",2048);JSONObject out=new JSONObject();
            if(p.equals("anthropic")){out.put("model",model).put("messages",ordinary).put("max_tokens",tokens).put("stream",false);if(system.length()>0)out.put("system",system.toString());}
            else if(p.equals("responses")){out.put("model",model).put("input",ordinary).put("max_output_tokens",tokens).put("stream",false).put("store",false);if(system.length()>0)out.put("instructions",system.toString());}
            else if(p.equals("gemini")){out.put("contents",contents).put("generationConfig",new JSONObject().put("maxOutputTokens",tokens));if(system.length()>0)out.put("systemInstruction",new JSONObject().put("parts",new JSONArray().put(new JSONObject().put("text",system.toString()))));}
            else if(p.equals("ollama")){out.put("model",model).put("messages",messages).put("stream",false).put("options",new JSONObject().put("num_predict",tokens));}
            else throw new IOException("Unsupported text protocol.");return out.toString();
        }catch(JSONException e){throw new IOException("Cannot convert the text request to this API protocol.");}
    }
    private static void append(StringBuilder s,String t){if(!t.isEmpty()){if(s.length()>0)s.append('\n');s.append(t);}}
    public static String response(ApiConnection c,String json)throws IOException{
        if(c.protocol.startsWith("openai"))return json;
        try{
            JSONObject root=new JSONObject(AiProtocol.redact(json,""));StringBuilder text=new StringBuilder();String finish="stop",p=c.protocol;
            if(p.equals("anthropic")){
                JSONArray blocks=root.getJSONArray("content");for(int i=0;i<blocks.length();i++){JSONObject b=blocks.getJSONObject(i);String type=b.optString("type");if(type.contains("tool_use"))throw new IOException("This chat does not execute model tools.");if(type.equals("text"))append(text,b.optString("text"));}if(root.optString("stop_reason").equals("max_tokens"))finish="length";
            }else if(p.equals("responses")){
                JSONArray output=root.getJSONArray("output");for(int i=0;i<output.length();i++){JSONObject o=output.getJSONObject(i);String type=o.optString("type");if(type.endsWith("_call"))throw new IOException("This chat does not execute model tools.");if(type.equals("message")){JSONArray blocks=o.getJSONArray("content");for(int j=0;j<blocks.length();j++){JSONObject b=blocks.getJSONObject(j);if(b.optString("type").equals("output_text"))append(text,b.optString("text"));else if(b.optString("type").equals("refusal"))append(text,b.optString("refusal"));}}}if(root.optString("status").equals("incomplete"))finish="length";
            }else if(p.equals("gemini")){
                JSONArray candidates=root.optJSONArray("candidates");if(candidates==null||candidates.length()==0)throw new IOException("The provider returned no visible text; the prompt may be blocked.");JSONObject first=candidates.getJSONObject(0);JSONArray parts=first.getJSONObject("content").getJSONArray("parts");for(int i=0;i<parts.length();i++){JSONObject b=parts.getJSONObject(i);if(b.has("functionCall"))throw new IOException("This chat does not execute model tools.");if(!b.optBoolean("thought",false))append(text,b.optString("text"));}if(first.optString("finishReason").equals("MAX_TOKENS"))finish="length";
            }else if(p.equals("ollama")){JSONObject message=root.getJSONObject("message");JSONArray tools=message.optJSONArray("tool_calls");if(tools!=null&&tools.length()>0)throw new IOException("This chat does not execute model tools.");append(text,message.optString("content"));if(root.optString("done_reason").equals("length"))finish="length";}
            if(text.toString().trim().isEmpty())throw new IOException("The provider returned no visible text for this text adapter.");
            return new JSONObject().put("choices",new JSONArray().put(new JSONObject().put("message",new JSONObject().put("role","assistant").put("content",text.toString())).put("finish_reason",finish))).toString();
        }catch(JSONException e){throw new IOException("The provider response does not match the selected API protocol.");}
    }
}
