/* BYG multiple custom asset APIs. MIT. Credentials are encrypted and connection/origin/header bound. */
package com.shakil.byg.editor;
import android.content.*;
import java.io.IOException;
import java.util.*;
import org.json.*;

public final class AssetSettings {
    private static final Object LOCK=new Object();private AssetSettings(){}
    private static SharedPreferences p(Context c){return c.getSharedPreferences("byg_asset_connections_v1",Context.MODE_PRIVATE);}
    private static JSONArray array(Context c)throws IOException {try{return new JSONArray(p(c).getString("connections","[]"));}catch(JSONException e){throw new IOException("Custom asset settings are damaged. No credentials were sent.");}}
    public static List<AssetConnection> list(Context c)throws IOException {synchronized(LOCK){try{JSONArray all=array(c);if(all.length()>20)throw new IOException("Custom asset connection limit exceeded.");List<AssetConnection> out=new ArrayList<>();Set<String> ids=new HashSet<>();for(int i=0;i<all.length();i++){AssetConnection a=AssetConnection.from(all.getJSONObject(i));if(!ids.add(a.id))throw new IOException("Duplicate asset connection ID.");out.add(a);}return out;}catch(JSONException e){throw new IOException("Invalid saved custom asset connections.");}}}
    public static AssetConnection save(Context c,AssetConnection previous,String name,String base,String auth,boolean local,String hosts,boolean mediaAuth,String key,boolean clear)throws IOException {
        synchronized(LOCK){try{
            JSONArray all=array(c),next=new JSONArray();JSONObject old=null;for(int i=0;i<all.length();i++)if(previous!=null&&all.getJSONObject(i).optString("id").equals(previous.id))old=all.getJSONObject(i);
            if(previous!=null&&(old==null||!AssetConnection.from(old).fingerprint().equals(previous.fingerprint())))throw new IOException("Asset connection changed. Reopen its settings.");
            if(old==null&&all.length()>=20)throw new IOException("At most 20 custom asset connections are supported.");
            AssetConnection cfg=new AssetConnection(previous==null?"custom_"+AgentConfig.id().replace("-",""):previous.id,AgentConfig.id(),name,base,auth,local,hosts,mediaAuth);JSONObject sealed=new JSONObject();
            if(old!=null&&!clear&&AssetConnection.from(old).binding().equals(cfg.binding()))sealed=old.optJSONObject("secret")==null?new JSONObject():old.optJSONObject("secret");
            AiEndpoint.key(key);if(!key.isEmpty()){if(!cfg.base.startsWith("https:")||auth.equals("none"))throw new IOException("Private asset tokens require HTTPS and an explicit authentication header.");sealed=BygSecrets.seal(key,cfg.binding());}
            if(auth.equals("none"))sealed=new JSONObject();JSONObject stored=cfg.json().put("secret",sealed);boolean replaced=false;
            for(int i=0;i<all.length();i++){JSONObject o=all.getJSONObject(i);if(o.optString("id").equals(cfg.id)){next.put(stored);replaced=true;}else next.put(o);}if(!replaced)next.put(stored);
            if(!p(c).edit().putString("connections",next.toString()).commit())throw new IOException("Could not save the asset connection.");return cfg;
        }catch(JSONException e){throw new IOException("Could not save custom asset settings.");}}
    }
    public static String credential(Context c,AssetConnection approved)throws IOException {synchronized(LOCK){try{JSONArray all=array(c);for(int i=0;i<all.length();i++){JSONObject o=all.getJSONObject(i);if(o.optString("id").equals(approved.id)){if(!AssetConnection.from(o).fingerprint().equals(approved.fingerprint()))throw new IOException("Asset connection changed. Start the operation again.");JSONObject secret=o.optJSONObject("secret");if(secret==null)return "";if(!approved.base.startsWith("https:")&&!secret.optString("cipher").isEmpty())throw new IOException("Asset token over HTTP refused.");return BygSecrets.open(secret,approved.binding());}}throw new IOException("Asset connection was removed.");}catch(JSONException e){throw new IOException("Cannot read the saved asset connection.");}}}
    public static void delete(Context c,String id)throws IOException {synchronized(LOCK){try{JSONArray all=array(c),out=new JSONArray();for(int i=0;i<all.length();i++)if(!all.getJSONObject(i).optString("id").equals(id))out.put(all.getJSONObject(i));if(!p(c).edit().putString("connections",out.toString()).commit())throw new IOException("Could not remove the asset connection.");}catch(JSONException e){throw new IOException("Cannot update asset settings.");}}}
}
