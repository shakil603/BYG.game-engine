/* Original BYG custom-agent store. MIT. No plaintext keys or preset agents. */
package com.shakil.byg.editor;
import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.io.IOException;
import java.security.KeyStore;
import java.util.*;
import javax.crypto.*;
import org.json.*;

public final class AgentStore {
    private static final String ALIAS="byg_custom_agent_keys_v1";
    private static final Object LOCK=new Object();
    private AgentStore(){}
    public static SharedPreferences prefs(Context c){return c.getSharedPreferences("byg_ai_v1",Context.MODE_PRIVATE);}
    private static JSONArray array(Context c)throws IOException{try{return new JSONArray(prefs(c).getString("custom_agents","[]"));}catch(JSONException e){throw new IOException("Agent settings are damaged. No credentials were sent.");}}
    public static List<AgentConfig> list(Context c)throws IOException{
        synchronized(LOCK){try{JSONArray a=array(c);if(a.length()>AgentConfig.MAX_AGENTS)throw new IOException("Agent limit exceeded.");List<AgentConfig> out=new ArrayList<>();Set<String> ids=new HashSet<>();for(int i=0;i<a.length();i++){AgentConfig agent=AgentConfig.from(a.getJSONObject(i));if(!ids.add(agent.id))throw new IOException("Duplicate stored agent identifier.");out.add(agent);}return out;}catch(JSONException e){throw new IOException("Agent settings are damaged.");}}
    }
    private static SecretKey key(String alias,boolean create)throws Exception{
        KeyStore s=KeyStore.getInstance("AndroidKeyStore");s.load(null);if(s.containsAlias(alias))return (SecretKey)s.getKey(alias,null);
        if(!create)throw new IOException("Credential key is unavailable.");
        KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");g.init(new KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build());return g.generateKey();
    }
    public static AgentConfig save(Context c,String id,String name,String base,String model,String instructions,boolean local,String newKey,boolean clear)throws IOException{
        return save(c,id,name,base,model,instructions,local,newKey,clear,"openai");
    }
    public static AgentConfig save(Context c,String id,String name,String base,String model,String instructions,boolean local,String newKey,boolean clear,String protocol)throws IOException{
        synchronized(LOCK){
            AiEndpoint.key(newKey);String normalized=AiEndpoint.normalize(base,local);String actual=id==null?AgentConfig.id():id;
            try{
                JSONArray old=array(c),next=new JSONArray();JSONObject prior=null;
                for(int i=0;i<old.length();i++)if(old.getJSONObject(i).optString("id").equals(actual))prior=old.getJSONObject(i);
                if(id!=null&&prior==null)throw new IOException("This agent was deleted. Reopen its settings.");
                if(prior==null&&old.length()>=AgentConfig.MAX_AGENTS)throw new IOException("At most 20 custom agents can be stored on this device.");
                new ApiConnection(normalized,protocol,local);boolean keep=prior!=null&&!clear&&normalized.equals(prior.optString("base"))&&protocol.equals(prior.optString("protocol","openai"));String cipher=keep?prior.optString("cipher",""):"",iv=keep?prior.optString("iv",""):"";
                if(!newKey.isEmpty()){
                    if(!normalized.startsWith("https://"))throw new IOException("Private API keys require HTTPS. Local HTTP supports keyless trusted servers only.");
                    AgentCipher.Sealed sealed=AgentCipher.seal(newKey,key(ALIAS,true),binding(actual,normalized,protocol));cipher=Base64.encodeToString(sealed.data,Base64.NO_WRAP);iv=Base64.encodeToString(sealed.iv,Base64.NO_WRAP);
                }
                AgentConfig cfg=new AgentConfig(actual,AgentConfig.id(),name,normalized,model,instructions,local,!cipher.isEmpty(),protocol);JSONObject stored=cfg.json();stored.put("cipher",cipher);stored.put("iv",iv);
                boolean replaced=false;for(int i=0;i<old.length();i++){JSONObject item=old.getJSONObject(i);if(item.optString("id").equals(actual)){next.put(stored);replaced=true;}else next.put(item);}if(!replaced)next.put(stored);
                if(!prefs(c).edit().putString("custom_agents",next.toString()).putString("last_agent_base",cfg.base).putBoolean("last_agent_local",cfg.localHttp).commit())throw new IOException("Agent settings could not be saved.");return cfg;
            }catch(IOException e){throw e;}catch(Exception e){throw new IOException("Secure agent storage failed. No settings were saved.");}
        }
    }
    private static String binding(String id,String base,String protocol){return id+"\n"+base+(protocol.equals("openai")?"":"\n"+protocol);}
    public static String credential(Context c,AgentConfig approved)throws IOException{
        synchronized(LOCK){
            try{
                // A single stored-list snapshot binds the secret to the exact
                // agent/server/model revision approved for this request.
                JSONArray a=array(c);JSONObject stored=null;for(int i=0;i<a.length();i++)if(a.getJSONObject(i).optString("id").equals(approved.id))stored=a.getJSONObject(i);
                if(stored==null||!AgentConfig.from(stored).fingerprint().equals(approved.fingerprint()))throw new IOException("Agent settings changed. Preview the run again.");
                String encrypted=stored.optString("cipher","");if(encrypted.isEmpty())return "";
                if(!approved.base.startsWith("https://"))throw new IOException("Refusing to send a private key over HTTP.");
                return AgentCipher.open(Base64.decode(stored.getString("iv"),Base64.NO_WRAP),Base64.decode(encrypted,Base64.NO_WRAP),key(ALIAS,false),binding(approved.id,approved.base,approved.protocol));
            }catch(IOException e){throw e;}catch(Exception e){throw new IOException("This agent's key cannot be unlocked. Clear it and enter it again.");}
        }
    }
    public static void delete(Context c,String id)throws IOException{
        synchronized(LOCK){try{JSONArray a=array(c),out=new JSONArray();for(int i=0;i<a.length();i++)if(!a.getJSONObject(i).optString("id").equals(id))out.put(a.getJSONObject(i));if(!prefs(c).edit().putString("custom_agents",out.toString()).commit())throw new IOException("Could not delete the agent.");}catch(JSONException e){throw new IOException("Agent settings are damaged.");}}
    }
    public static boolean hasLegacy(Context c){return !prefs(c).getString("base","").isEmpty();}
    public static AgentConfig importLegacy(Context c)throws IOException{
        synchronized(LOCK){
            java.util.Map<String,?> p=prefs(c).getAll();String base=p.get("base") instanceof String?(String)p.get("base"):"",model=p.get("model") instanceof String?(String)p.get("model"):"";String secret="";
            try{String encrypted=p.get("key_cipher") instanceof String?(String)p.get("key_cipher"):"";if(!encrypted.isEmpty())secret=AgentCipher.open(Base64.decode((String)p.get("key_iv"),Base64.NO_WRAP),Base64.decode(encrypted,Base64.NO_WRAP),key("byg_ai_api_key_v1",false),base);}catch(Exception e){throw new IOException("Previous credential cannot be unlocked. Add an agent and re-enter its key instead.");}
            AgentConfig cfg=save(c,null,"My Agent",base,model,"",false,secret,false);
            prefs(c).edit().remove("base").remove("model").remove("key_cipher").remove("key_iv").commit();return cfg;
        }
    }
}
