/* Original BYG extensible text API connection. MIT. No credential in this value. */
package com.shakil.byg.editor;
import java.io.IOException;
import java.net.*;
import java.util.*;

public final class ApiConnection {
    public static final String[] PROTOCOLS={"openai","responses","anthropic","gemini","ollama","openai_x_key","openai_api_key"};
    public static final String[] LABELS={"OpenAI-compatible chat / Bearer","OpenAI Responses / Bearer","Anthropic Messages / x-api-key","Gemini native / x-goog-api-key","Ollama native / optional Bearer","Compatible chat / x-api-key","Compatible chat / api-key (e.g. Azure v1)"};
    public final String base,protocol;public final boolean local;
    public ApiConnection(String base,String protocol,boolean local)throws IOException{if(!Arrays.asList(PROTOCOLS).contains(protocol))throw new IOException("Unsupported API protocol; select an installed adapter.");this.base=AiEndpoint.normalize(base,local);this.protocol=protocol;this.local=local;}
    public static ApiConnection of(AgentConfig a)throws IOException{return new ApiConnection(a.base,a.protocol,a.localHttp);}
    public static ApiConnection legacy(String base,boolean local)throws IOException{return new ApiConnection(base,"openai",local);}
    public String identity(){return base+"\n"+protocol+"\n"+local;}
    public String describe(){return ProviderPreset.label(base,protocol)+"\n"+base+"\nProtocol: "+protocol+(local?"\nKeyless private HTTP explicitly enabled":"");}
    static String encode(String s)throws IOException{return URLEncoder.encode(s,"UTF-8").replace("+","%20");}
    public URL chat(String model)throws IOException{
        AiEndpoint.model(model);String path=protocol.equals("anthropic")?"/messages":protocol.equals("responses")?"/responses":protocol.equals("ollama")?"/api/chat":protocol.equals("gemini")?"/models/"+encode(model.startsWith("models/")?model.substring(7):model)+":generateContent":"/chat/completions";return new URL(base+path);
    }
    public URL models()throws IOException{
        String suffix=protocol.equals("ollama")?"/api/tags":protocol.equals("gemini")?"/models?pageSize=1000":protocol.equals("anthropic")?"/models?limit=1000":base.equals("https://openrouter.ai/api/v1")?"/models?output_modalities=all&limit=100&offset=0":"/models";return new URL(base+suffix);
    }
    public Map<String,String> headers(String key)throws IOException{
        AiEndpoint.key(key);if(!key.isEmpty()&&!base.startsWith("https://"))throw new IOException("Private API keys require HTTPS.");Map<String,String> headers=new LinkedHashMap<>();
        if(protocol.equals("anthropic"))headers.put("anthropic-version","2023-06-01");
        if(!key.isEmpty())headers.put(protocol.equals("anthropic")||protocol.equals("openai_x_key")?"x-api-key":protocol.equals("gemini")?"x-goog-api-key":protocol.equals("openai_api_key")?"api-key":"Authorization",protocol.equals("anthropic")||protocol.equals("gemini")||protocol.equals("openai_x_key")||protocol.equals("openai_api_key")?key:"Bearer "+key);return headers;
    }
    public URL safeNext(URL current,String next)throws IOException{
        try{URL initial=models();URI u=next.startsWith("?")?new URI(current.toString().split("\\?",2)[0]+next):current.toURI().resolve(next);URL target=u.toURL();if(!u.getScheme().equals(initial.getProtocol())||!Objects.equals(u.getHost(),initial.getHost())||u.getPort()!=initial.getPort()||!Objects.equals(u.getRawPath(),initial.toURI().getRawPath())||u.getUserInfo()!=null||u.getFragment()!=null)throw new IOException("Model pagination origin/path change refused; credentials were not forwarded.");String q=u.getRawQuery();if(q!=null){if(q.length()>8192)throw new IOException("Model page cursor exceeds its limit.");for(String part:q.split("&")){String name=URLDecoder.decode(part.split("=",2)[0],"UTF-8").toLowerCase(Locale.ROOT);if(name.contains("key")||name.contains("auth")||name.contains("secret")||name.equals("token"))throw new IOException("Credentials in model pagination URLs are refused.");}}return target;}catch(URISyntaxException|IllegalArgumentException e){throw new IOException("Invalid model pagination URL.");}
    }
}
