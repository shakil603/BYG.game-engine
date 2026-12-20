/* BYG speech preferences. MIT. Separate TTS credential; no AI/asset-key inheritance. */
package com.shakil.byg.editor;
import android.content.*;
import java.io.IOException;
import org.json.*;

public final class SpeechSettings {
    private SpeechSettings(){}
    public static SharedPreferences prefs(Context c){return c.getSharedPreferences("byg_speech_v1",Context.MODE_PRIVATE);}
    public static final class Config {
        public final String mode,engine,voice,base,model,revision;public final boolean local,automatic;public final float speed,pitch;final JSONObject secret;
        Config(JSONObject o)throws IOException {
            mode=o.optString("mode","offline");engine=o.optString("engine","");voice=o.optString("voice","");base=o.optString("base","");model=o.optString("model","kokoro");revision=o.optString("revision","");local=o.optBoolean("local",false);automatic=o.optBoolean("automatic",false);speed=(float)o.optDouble("speed",1);pitch=(float)o.optDouble("pitch",1);secret=o.optJSONObject("secret")==null?new JSONObject():o.optJSONObject("secret");
            if(!mode.equals("offline")&&!mode.equals("server"))throw new IOException("Invalid speech mode.");
            if(!Float.isFinite(speed)||speed<0.5f||speed>2||!Float.isFinite(pitch)||pitch<0.5f||pitch>2)throw new IOException("Speech speed/pitch must be between 0.5 and 2.");
            if(!voice.isEmpty())SpeechProtocol.identifier(voice);
            if(!engine.isEmpty()){boolean found=false;for(String id:SpeechProtocol.ENGINE_IDS)if(id.equals(engine))found=true;if(!found)throw new IOException("Choose a supported open-source offline engine.");}
            if(!base.isEmpty()){AiEndpoint.normalize(base,local);AiEndpoint.model(model);}
        }
    }
    public static Config load(Context c)throws IOException {try{return new Config(new JSONObject(prefs(c).getString("config","{}")));}catch(JSONException e){throw new IOException("Speech settings are damaged. No reply was sent for speech.");}}
    public static void save(Context c,String mode,String engine,String voice,String base,String model,boolean local,boolean automatic,float speed,float pitch,String entered,boolean clear)throws IOException {
        try {
            Config old=load(c);String normalized=base.trim().isEmpty()?"":AiEndpoint.normalize(base,local);
            if(mode.equals("server")&&normalized.isEmpty())throw new IOException("Enter your open-source TTS server base, ending in /v1.");
            JSONObject secret=normalized.equals(old.base)&&!clear?old.secret:new JSONObject();
            AiEndpoint.key(entered);if(!entered.isEmpty()){if(!normalized.startsWith("https:"))throw new IOException("Private TTS tokens require HTTPS; local HTTP must be keyless.");secret=BygSecrets.seal(entered,"speech\n"+normalized);}
            JSONObject next=new JSONObject().put("mode",mode).put("engine",engine).put("voice",voice).put("base",normalized).put("model",model).put("local",local).put("automatic",automatic).put("speed",(double)speed).put("pitch",(double)pitch).put("secret",secret).put("revision",AgentConfig.id());new Config(next);
            if(!prefs(c).edit().putString("config",next.toString()).commit())throw new IOException("Could not save voice settings.");
        }catch(JSONException e){throw new IOException("Could not encode voice settings.");}
    }
    public static String credential(Context c,Config approved)throws IOException {Config current=load(c);if(!current.revision.equals(approved.revision)||!current.base.equals(approved.base))throw new IOException("TTS settings changed. Start speech again.");if(!approved.base.startsWith("https:")&&!approved.secret.optString("cipher").isEmpty())throw new IOException("TTS credential over HTTP refused.");return BygSecrets.open(approved.secret,"speech\n"+approved.base);}
}
