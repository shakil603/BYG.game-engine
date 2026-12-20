/* Original BYG user-defined agent configuration. MIT. No fixed roles/models. */
package com.shakil.byg.editor;
import java.io.IOException;
import java.util.*;
import org.json.*;

public final class AgentConfig {
    public static final int MAX_AGENTS=20;
    public final String id,revision,name,base,model,instructions,protocol;
    public final boolean localHttp,hasKey;
    public AgentConfig(String id,String revision,String name,String base,String model,String instructions,boolean localHttp,boolean hasKey)throws IOException{
        this(id,revision,name,base,model,instructions,localHttp,hasKey,"openai");
    }
    public AgentConfig(String id,String revision,String name,String base,String model,String instructions,boolean localHttp,boolean hasKey,String protocol)throws IOException{
        if(id==null||!id.matches("[0-9a-f\\-]{36}")||revision==null||!revision.matches("[0-9a-f\\-]{36}"))throw new IOException("Invalid agent identifier.");
        name=name==null?"":name.trim();instructions=instructions==null?"":instructions.trim();
        if(name.isEmpty()||name.length()>60||name.indexOf('\n')>=0||name.indexOf('\r')>=0)throw new IOException("Enter an agent name of 1 to 60 characters.");
        if(instructions.length()>4000)throw new IOException("Agent instructions exceed 4000 characters.");
        this.protocol=new ApiConnection(base,protocol,localHttp).protocol;this.id=id;this.revision=revision;this.name=name;this.base=AiEndpoint.normalize(base,localHttp);this.model=AiEndpoint.model(model);this.instructions=instructions;this.localHttp=localHttp;this.hasKey=hasKey;
        if(hasKey&&!this.base.startsWith("https://"))throw new IOException("Private API keys require HTTPS. Use a keyless trusted local server or HTTPS.");
    }
    public JSONObject json()throws JSONException{
        JSONObject o=new JSONObject();o.put("protocol",protocol);o.put("id",id);o.put("revision",revision);o.put("name",name);o.put("base",base);o.put("model",model);o.put("instructions",instructions);o.put("local_http",localHttp);return o;
    }
    public static AgentConfig from(JSONObject o)throws IOException{
        try{return new AgentConfig(o.getString("id"),o.getString("revision"),o.getString("name"),o.getString("base"),o.getString("model"),o.optString("instructions",""),o.optBoolean("local_http",false),!o.optString("cipher","").isEmpty(),o.optString("protocol","openai"));}catch(JSONException e){throw new IOException("Stored agent configuration is invalid.");}
    }
    public String fingerprint(){return id+"\n"+revision+"\n"+name+"\n"+base+"\n"+model+"\n"+instructions+"\n"+localHttp+"\n"+protocol;}
    public static String id(){return UUID.randomUUID().toString();}
}
