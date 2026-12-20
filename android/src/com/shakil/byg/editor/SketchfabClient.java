/* Original BYG read/download-only Sketchfab HTTPS client. MIT. */
package com.shakil.byg.editor;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.*;

public class SketchfabClient {
    public static final long MAX_ARCHIVE=64L*1024*1024;
    private final AtomicBoolean cancelled=new AtomicBoolean();private volatile HttpURLConnection active;
    public interface Progress{void bytes(long done,long expected);}
    protected URL api(String path)throws IOException{return new URL("https://api.sketchfab.com/v3/"+path);}
    public void cancel(){cancelled.set(true);HttpURLConnection c=active;if(c!=null)c.disconnect();}
    public void check()throws IOException{if(cancelled.get()||Thread.currentThread().isInterrupted())throw new IOException("Asset operation cancelled.");}
    public static void query(String q)throws IOException{if(q==null||q.trim().isEmpty()||q.length()>160||q.indexOf('\0')>=0)throw new IOException("Enter a model search of 1 to 160 characters.");}
    private String json(String path,String token)throws IOException{
        check();AiEndpoint.key(token);URL target=api(path);if(!target.getProtocol().equals("https"))throw new IOException("Sketchfab credentials require HTTPS.");HttpURLConnection c=(HttpURLConnection)target.openConnection();active=c;
        try{c.setConnectTimeout(8000);c.setReadTimeout(30000);c.setInstanceFollowRedirects(false);c.setRequestMethod("GET");c.setRequestProperty("Accept","application/json");if(!token.isEmpty())c.setRequestProperty("Authorization","Token "+token);check();int status=c.getResponseCode();if(status>=300&&status<400)throw new IOException("Sketchfab redirect refused; token was not forwarded.");if(status!=200)throw new IOException("Sketchfab HTTP "+status+". Check token, account permission, download availability or rate limits. Provider error bodies are not shown.");
            try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] buf=new byte[8192];int n;while((n=in.read(buf))!=-1){check();if(out.size()+n>1048576)throw new IOException("Asset metadata exceeds 1 MiB.");out.write(buf,0,n);}return AiProtocol.redact(AiContext.text(out.toByteArray()),token);}
        }finally{c.disconnect();active=null;}
    }
    public List<AssetRecord> search(String q)throws IOException{
        query(q);Map<String,AssetRecord> found=new LinkedHashMap<>();
        for(String license:new String[]{"cc0","by"}){
            String body=json("search?type=models&downloadable=true&count=6&license="+license+"&q="+URLEncoder.encode(q.trim(),"UTF-8"),"");
            try{JSONArray results=new JSONObject(body).getJSONArray("results");if(results.length()>24)throw new IOException("Search result limit exceeded.");for(int i=0;i<results.length();i++)try{AssetRecord a=AssetRecord.parse(results.getJSONObject(i));found.put(a.uid,a);}catch(IOException invalid){/* Restricted/incomplete results are not offered. */}}catch(JSONException e){throw new IOException("Invalid Sketchfab search result.");}
        }
        return new ArrayList<>(found.values());
    }
    public AssetRecord details(String uid)throws IOException{AssetRecord.uid(uid);try{return AssetRecord.parse(new JSONObject(json("models/"+uid,"")));}catch(JSONException e){throw new IOException("Invalid Sketchfab model details.");}}
    public static final class Download {
        public final AssetRecord asset;public final URL url;public final long size;public final boolean glb;
        Download(AssetRecord a,URL u,long s,boolean glb){asset=a;url=u;size=s;this.glb=glb;}
        public String describe(){return asset.describe()+"\n\nDownload: "+String.format(Locale.ROOT,"%.1f MiB",size/1048576.0)+(glb?" GLB":" glTF ZIP")+"\n64 MiB archive / 192 MiB extracted mobile limit.\nTemporary download host: "+url.getHost()+"\nPrivate token is NOT sent to this download host.";}
    }
    public static URL archiveUrl(String value)throws IOException{
        try{URI uri=new URI(value);String host=uri.getHost()==null?"":uri.getHost().toLowerCase(Locale.ROOT);if(!"https".equals(uri.getScheme())||uri.getUserInfo()!=null||uri.getFragment()!=null||(uri.getPort()!=-1&&uri.getPort()!=443))throw new IOException("Unsafe asset download URL.");
            boolean allowed=host.endsWith(".s3.amazonaws.com")||host.matches("[a-z0-9.-]+\\.s3\\.[a-z0-9-]+\\.amazonaws\\.com")||host.endsWith(".sketchfab.com")||host.endsWith(".sketchfab.net");if(!allowed)throw new IOException("Download host is not an approved Sketchfab/media host.");return uri.toURL();
        }catch(URISyntaxException e){throw new IOException("Invalid asset download URL.");}
    }
    public Download prepare(AssetRecord selected,String token)throws IOException{
        if(token==null||token.isEmpty())throw new IOException("Add your regenerated private Sketchfab token first.");AssetRecord current=details(selected.uid);if(!selected.sameLicense(current))throw new IOException("Model license/creator changed. Search and review it again.");
        try{JSONObject root=new JSONObject(json("models/"+current.uid+"/download",token));boolean glb=root.optJSONObject("glb")!=null;JSONObject format=root.getJSONObject(glb?"glb":"gltf");long size=format.getLong("size");if(size<=0||size>MAX_ARCHIVE)throw new IOException("Asset exceeds the 64 MiB mobile download limit or has no reliable size.");return new Download(current,archiveUrl(format.getString("url")),size,glb);}catch(JSONException e){throw new IOException("No supported glTF/GLB download was supplied by Sketchfab.");}
    }
    public File download(Download d,File folder,Progress progress)throws IOException{
        check();if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException("Cannot create private download cache.");File temp=File.createTempFile("byg-asset-",d.glb?".glb":".zip",folder);HttpURLConnection c=(HttpURLConnection)d.url.openConnection();active=c;boolean complete=false;
        try{c.setConnectTimeout(8000);c.setReadTimeout(60000);c.setRequestProperty("Accept-Encoding","identity");c.setRequestMethod("GET");c.setInstanceFollowRedirects(false);check();if(c.getResponseCode()!=200)throw new IOException("Asset link expired, redirected or failed. Request a new download; credentials were not sent to the media host.");long declared=c.getContentLengthLong();if(declared>MAX_ARCHIVE||declared>0&&declared!=d.size)throw new IOException("Download size changed; review a new request.");
            long bytes=0;try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(temp)){byte[] buf=new byte[16384];int n;while((n=in.read(buf))!=-1){check();bytes+=n;if(bytes>MAX_ARCHIVE||bytes>d.size)throw new IOException("Downloaded asset exceeded its approved size.");out.write(buf,0,n);progress.bytes(bytes,d.size);}out.getFD().sync();}check();if(bytes!=d.size)throw new IOException("Asset download was incomplete or its size changed.");complete=true;return temp;
        }finally{c.disconnect();active=null;if(!complete)temp.delete();}
    }
}
