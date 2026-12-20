/* Original BYG multi-protocol cancellable client. MIT. No provider SDK.
 * One explicitly selected origin, no key spraying, no redirect forwarding. */
package com.shakil.byg.editor;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.*;

public final class AiClient {
    private final AtomicBoolean cancelled=new AtomicBoolean(false);private volatile HttpURLConnection active;
    public interface DirectoryProgress{void page(int pages,int models);}
    public void cancel(){cancelled.set(true);HttpURLConnection c=active;if(c!=null)c.disconnect();}
    private void check()throws IOException{if(cancelled.get()||Thread.currentThread().isInterrupted())throw new IOException("Request cancelled.");}
    public String complete(String base,String model,String key,String body)throws IOException{return complete(base,model,key,body,false);}
    public String complete(String base,String model,String key,String body,boolean local)throws IOException{return complete(ApiConnection.legacy(base,local),model,key,body);}
    public String complete(AgentConfig cfg,String key,String body)throws IOException{return complete(ApiConnection.of(cfg),ProviderPreset.model(cfg.base,cfg.model),key,body);}
    public String complete(ApiConnection c,String model,String key,String body)throws IOException{
        AiEndpoint.model(model);if(body==null||body.getBytes(StandardCharsets.UTF_8).length>131072)throw new IOException("Request exceeds the upload size limit.");String wire=ApiAdapter.request(c,model,body);if(wire.getBytes(StandardCharsets.UTF_8).length>131072)throw new IOException("Converted request exceeds the 128 KiB upload limit.");return ApiAdapter.response(c,exchange(c,c.chat(model),key,wire,60000,524288).body);
    }
    public ModelCatalog models(String base,String key,boolean local)throws IOException{return models(ApiConnection.legacy(base,local),key,(p,n)->{});}
    public ModelCatalog models(ApiConnection c,String key,DirectoryProgress progress)throws IOException{
        c.headers(key);URL url=c.models();Set<String> seen=new HashSet<>();ModelCatalog.Builder all=new ModelCatalog.Builder();long bytes=0;
        while(true){
            check();if(all.pages>=ModelCatalog.MAX_PAGES)return all.finish(false,"Page safety limit reached.");if(!seen.add(url.toString()))return all.finish(false,"Provider repeated a pagination cursor; loading stopped instead of claiming completeness.");
            try{
                Response response=exchange(c,url,key,null,30000,ModelCatalog.MAX_PAGE_BYTES);bytes+=response.body.getBytes(StandardCharsets.UTF_8).length;if(bytes>ModelCatalog.MAX_TOTAL_BYTES)return all.finish(false,"Directory response budget reached (16 MiB).");
                ModelCatalog page=ModelCatalog.parse(response.body,c.protocol,ProviderPreset.isGemini(c.base));int before=all.ids.size();all.add(page);progress.page(all.pages,all.ids.size());check();if(all.limited||all.total>ModelCatalog.MAX_RECORDS)return all.finish(false,"Directory record/ID safety limit reached (20000).");
                URL next=next(c,url,page,response.link);if(next==null)return all.finish(true,"");if(before==all.ids.size()&&page.total>0)return all.finish(false,"Provider repeated model records while advertising another page.");url=next;
            }catch(IOException e){check();if(all.pages==0)throw e;return all.finish(false,"A later page failed: "+e.getMessage());}
        }
    }
    private static String value(JSONObject root,String key){Object v=root.opt(key);return v instanceof String?(String)v:"";}
    private static String query(URL url,String key)throws IOException{String q=url.getQuery();if(q!=null)for(String p:q.split("&")){String[] a=p.split("=",2);if(a[0].equals(key))return a.length==2?URLDecoder.decode(a[1],"UTF-8"):"";}return "";}
    private URL next(ApiConnection c,URL current,ModelCatalog page,String link)throws IOException{
        JSONObject root=page.root;String initial=c.models().toString().split("\\?",2)[0],next="";
        if(c.protocol.equals("gemini")){String token=value(root,"nextPageToken");if(!token.isEmpty())next=initial+"?pageSize=1000&pageToken="+ApiConnection.encode(token);}
        else if(c.protocol.equals("anthropic")){if(root.optBoolean("has_more",false)){String last=value(root,"last_id");if(last.isEmpty())throw new IOException("Provider reports more models without a usable next cursor.");next=initial+"?limit=1000&after_id="+ApiConnection.encode(last);}}
        else if(c.base.equals("https://openrouter.ai/api/v1")){if(page.total>=100){int offset;try{offset=Integer.parseInt(query(current,"offset"));}catch(NumberFormatException e){throw new IOException("Invalid directory offset.");}next=initial+"?output_modalities=all&limit=100&offset="+(offset+100);}}
        else{
            next=value(root,"next");if(next.isEmpty()&&root.optJSONObject("links")!=null)next=value(root.optJSONObject("links"),"next");if(next.isEmpty()&&root.optJSONObject("pagination")!=null)next=value(root.optJSONObject("pagination"),"next");
            if(next.isEmpty()&&!value(root,"next_cursor").isEmpty())next=initial+"?cursor="+ApiConnection.encode(value(root,"next_cursor"));
            if(next.isEmpty()&&!value(root,"next_page_token").isEmpty())next=initial+"?page_token="+ApiConnection.encode(value(root,"next_page_token"));
            if(next.isEmpty()&&root.optInt("next_page",0)>0)next=initial+"?page="+root.optInt("next_page",0);
            if(next.isEmpty()&&link!=null)for(String item:link.split(","))if(item.matches("(?s).*rel\\s*=\\s*\"?next\"?.*")){int a=item.indexOf('<'),b=item.indexOf('>');if(a>=0&&b>a)next=item.substring(a+1,b);}
            if(next.isEmpty()&&root.optBoolean("has_more",false))throw new IOException("Provider reports more models but its pagination format is unsupported; listing remains partial.");
        }
        return next.isEmpty()?null:c.safeNext(current,next);
    }
    private static final class Response{final String body,link;Response(String b,String l){body=b;link=l;}}
    private Response exchange(ApiConnection connection,URL url,String key,String body,int readTimeout,int limit)throws IOException{
        Map<String,String> headers=connection.headers(key);check();HttpURLConnection c=(HttpURLConnection)url.openConnection();active=c;
        try{
            check();c.setInstanceFollowRedirects(false);c.setConnectTimeout(8000);c.setReadTimeout(readTimeout);c.setRequestMethod(body==null?"GET":"POST");c.setRequestProperty("Accept","application/json");for(Map.Entry<String,String> h:headers.entrySet())c.setRequestProperty(h.getKey(),h.getValue());
            if(body!=null){c.setDoOutput(true);c.setRequestProperty("Content-Type","application/json; charset=utf-8");byte[] data=body.getBytes(StandardCharsets.UTF_8);c.setFixedLengthStreamingMode(data.length);try(OutputStream out=c.getOutputStream()){check();out.write(data);}}
            int status=c.getResponseCode();if(status>=300&&status<400)throw new IOException("Server redirect refused. Set the final HTTPS API base URL; credentials are never forwarded to redirects.");if(status!=200)throw new IOException("Model server returned HTTP "+status+". Check protocol, endpoint, credentials, model access and limits. Server error bodies are not displayed to avoid leaking secrets.");
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){check();if(out.size()+n>limit)throw new IOException(body==null?"Model directory page exceeds 2 MiB.":"Server response exceeds 512 KiB.");out.write(buf,0,n);}check();String raw=AiContext.text(out.toByteArray());if(body==null&&raw.trim().startsWith("["))raw="{\"data\":"+raw+"}";String link=c.getHeaderField("Link");if(link!=null&&!key.isEmpty())link=link.replace(key,"[REDACTED API KEY]");return new Response(AiProtocol.redact(raw,key),link);}
        }finally{c.disconnect();active=null;}
    }
}
