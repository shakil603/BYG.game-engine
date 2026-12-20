/* BYG open-source TTS server protocol. MIT. No SDK, fixed voices or remote playback URLs. */
package com.shakil.byg.editor;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.*;

public class SpeechProtocol {
    public static final int MAX_TEXT=65536,MAX_VOICES=20000,MAX_AUDIO=16*1024*1024;
    public static final String[] ENGINE_IDS={"com.reecedunn.espeak","com.github.olga_yakovleva.rhvoice.android","org.woheller69.ttsengine"};
    public static final String[] ENGINE_NAMES={"eSpeak NG","RHVoice","SherpaTTS"};
    public static final class Voice {
        public final String id,label,language;
        public Voice(String id,String label,String language)throws IOException {
            this.id=identifier(id);this.label=clean(label.isEmpty()?id:label,512);this.language=clean(language,100);
        }
        public String display(){return label+(language.isEmpty()?"":" / "+language);}
    }
    public static String clean(String s,int max)throws IOException {
        if(s==null||s.length()>max)throw new IOException("Invalid speech metadata.");
        for(int i=0;i<s.length();i++)if(Character.isISOControl(s.charAt(i))||Character.getType(s.charAt(i))==Character.FORMAT)throw new IOException("Invalid speech metadata.");
        return s;
    }
    public static String identifier(String s)throws IOException {
        clean(s,512);if(s.trim().isEmpty()||!s.equals(s.trim()))throw new IOException("Choose a valid voice identifier.");return s;
    }
    public static String readable(String markdown)throws IOException {
        if(markdown==null||markdown.length()>MAX_TEXT)throw new IOException("Reply exceeds the speech limit. Read a shorter reply.");
        // Speak the actual answer, not fenced code, image/link destinations or SSML.
        String text=markdown.replaceAll("(?s)```.*?(?:```|$)"," ").replaceAll("!\\[([^]]*)\\]\\([^)]*\\)","$1").replaceAll("\\[([^]]+)\\]\\([^)]*\\)","$1").replaceAll("(?m)^\\s{0,3}[#>*]+\\s?","").replaceAll("[`*_]","").replaceAll("<[^>]{0,200}>"," ").replace('\0',' ').trim();
        if(text.isEmpty())throw new IOException("This reply has no speakable text outside code blocks.");return text;
    }
    public static List<String> chunks(String text,int limit)throws IOException {
        if(limit<100||limit>3900||text==null||text.length()>MAX_TEXT)throw new IOException("Invalid speech text size.");
        List<String> parts=new ArrayList<>();int offset=0;
        while(offset<text.length()) {
            int end=Math.min(text.length(),offset+limit);
            if(end<text.length()) {
                int cut=end;
                for(int i=end-1;i>offset+limit/2;i--)if(".!?।\n".indexOf(text.charAt(i))>=0){cut=i+1;break;}
                if(cut==end)for(int i=end-1;i>offset+limit/2;i--)if(Character.isWhitespace(text.charAt(i))){cut=i+1;break;}
                end=cut;if(end>offset&&Character.isHighSurrogate(text.charAt(end-1)))end--;
            }
            String part=text.substring(offset,end).trim();if(!part.isEmpty())parts.add(part);offset=end;
        }
        return parts;
    }
    public static String request(String model,String voice,String input,float speed)throws IOException {
        AiEndpoint.model(model);identifier(voice);
        if(input==null||input.isEmpty()||input.length()>3900||!Float.isFinite(speed)||speed<0.5f||speed>2f)throw new IOException("Invalid speech request.");
        try{return new JSONObject().put("model",model).put("voice",voice).put("input",input).put("speed",(double)speed).put("response_format","wav").put("stream",false).toString();}
        catch(JSONException e){throw new IOException("Cannot encode speech request.");}
    }
    public static List<Voice> parseVoices(String text)throws IOException {
        try {
            AiProtocol.checkNesting(text);JSONObject root=new JSONObject(text);JSONArray voices=root.optJSONArray("voices");if(voices==null)voices=root.getJSONArray("data");
            if(voices.length()>MAX_VOICES)throw new IOException("PARTIAL: voice directory exceeds the 20,000-voice safety limit.");
            Map<String,Voice> unique=new LinkedHashMap<>();
            for(int i=0;i<voices.length();i++) {
                Object item=voices.get(i);Voice voice;
                if(item instanceof String)voice=new Voice((String)item,(String)item,"");
                else if(item instanceof JSONObject){JSONObject o=(JSONObject)item;voice=new Voice(o.getString("id"),o.optString("name",o.optString("id")),o.optString("language",o.optString("locale")));}
                else throw new IOException("PARTIAL: invalid voice record; no complete directory was claimed.");
                unique.put(voice.id,voice);
            }
            return new ArrayList<>(unique.values());
        }catch(JSONException e){throw new IOException("Server must return voices as a JSON array of IDs or {id,name,language} records.");}
    }
    private final AtomicBoolean cancelled=new AtomicBoolean();private volatile HttpURLConnection active;
    public void cancel(){cancelled.set(true);HttpURLConnection c=active;if(c!=null)c.disconnect();}
    public void check()throws IOException{if(cancelled.get()||Thread.currentThread().isInterrupted())throw new IOException("Speech stopped.");}
    protected HttpURLConnection connect(URL url)throws IOException{return (HttpURLConnection)url.openConnection();}
    private byte[] exchange(String base,boolean local,String path,String secret,String body,int max)throws IOException {
        String normalized=AiEndpoint.normalize(base,local);AiEndpoint.key(secret);
        if(!secret.isEmpty()&&!normalized.startsWith("https:"))throw new IOException("TTS credentials require HTTPS.");
        URL target=new URL(normalized+path);HttpURLConnection c=connect(target);active=c;
        try {
            check();c.setConnectTimeout(8000);c.setReadTimeout(60000);c.setInstanceFollowRedirects(false);c.setRequestProperty("User-Agent","BYG/1.0.0 TTS");c.setRequestProperty("Accept",body==null?"application/json":"audio/mpeg, audio/wav, audio/ogg");
            if(!secret.isEmpty())c.setRequestProperty("Authorization","Bearer "+secret);
            if(body!=null){c.setRequestMethod("POST");c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json; charset=utf-8");byte[] data=body.getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(data.length);try(OutputStream out=c.getOutputStream()){check();out.write(data);}}
            int status=c.getResponseCode();
            if(status!=200)throw new IOException(status>=300&&status<400?"TTS redirect refused; credential was not forwarded.":"TTS HTTP "+status+". Check your open-source server, voice/model and access. Error bodies are not exposed.");
            if(c.getContentLengthLong()>max)throw new IOException("TTS response exceeds its mobile safety limit.");
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()) {
                byte[] buffer=new byte[16384];int n;while((n=in.read(buffer))!=-1){check();if(out.size()+n>max)throw new IOException("TTS response exceeds its mobile safety limit.");out.write(buffer,0,n);}check();return out.toByteArray();
            }
        }finally{c.disconnect();active=null;}
    }
    public List<Voice> voices(String base,boolean local,String secret)throws IOException {
        Map<String,Voice> all=new LinkedHashMap<>();String path="/audio/voices";Set<String> seen=new HashSet<>();int bytes=0;
        for(int page=0;page<100;page++) {
            if(!seen.add(path))throw new IOException("PARTIAL: repeated voice-directory page.");
            byte[] data=exchange(base,local,path,secret,null,4*1024*1024);bytes+=data.length;if(bytes>16*1024*1024)throw new IOException("PARTIAL: voice directory exceeded 16 MiB.");
            String text=AiContext.text(data);try{if(secret!=null&&!secret.isEmpty()&&new JSONObject(text).toString().contains(secret))throw new IOException("TTS server echoed its credential; voice metadata was not displayed.");}catch(JSONException invalid){throw new IOException("Invalid TTS voice directory.");}for(Voice voice:parseVoices(text))all.put(voice.id,voice);
            if(all.size()>MAX_VOICES)throw new IOException("PARTIAL: voice directory exceeded 20,000 voices.");
            try {
                JSONObject root=new JSONObject(text);String next=root.optString("next","");
                if(next.isEmpty()||next.equals("null")) {
                    if(root.optBoolean("has_more",false))throw new IOException("PARTIAL: server omitted the next voice page.");
                    List<Voice> out=new ArrayList<>(all.values());Collections.sort(out,Comparator.comparing(v->v.display().toLowerCase(Locale.ROOT)));return out;
                }
                URI approved=new URI(AiEndpoint.normalize(base,local));URI resolved=new URI(approved.toString()+path).resolve(next);String prefix=approved.getPath()+"/audio/voices";
                if(!Objects.equals(resolved.getScheme(),approved.getScheme())||!Objects.equals(resolved.getHost(),approved.getHost())||resolved.getPort()!=approved.getPort()||!resolved.getPath().equals(prefix)||resolved.getUserInfo()!=null||resolved.getFragment()!=null)throw new IOException("PARTIAL: foreign/unsafe voice-directory pagination refused.");
                path="/audio/voices"+(resolved.getRawQuery()==null?"":"?"+resolved.getRawQuery());
            }catch(JSONException|URISyntaxException e){throw new IOException("PARTIAL: invalid voice-directory pagination.");}
        }
        throw new IOException("PARTIAL: voice directory exceeded 100 pages.");
    }
    public byte[] audio(String base,boolean local,String secret,String request)throws IOException {
        byte[] bytes=exchange(base,local,"/audio/speech",secret,request,MAX_AUDIO);
        boolean wav=bytes.length>12&&bytes[0]=='R'&&bytes[1]=='I'&&bytes[2]=='F'&&bytes[3]=='F'&&bytes[8]=='W'&&bytes[9]=='A'&&bytes[10]=='V'&&bytes[11]=='E';
        boolean mp3=bytes.length>3&&((bytes[0]=='I'&&bytes[1]=='D'&&bytes[2]=='3')||((bytes[0]&255)==255&&(bytes[1]&224)==224));
        boolean ogg=bytes.length>4&&bytes[0]=='O'&&bytes[1]=='g'&&bytes[2]=='g'&&bytes[3]=='S';
        if(!wav&&!mp3&&!ogg)throw new IOException("TTS did not return supported MP3/WAV/Ogg audio. No remote URL or JSON was played.");return bytes;
    }
}
