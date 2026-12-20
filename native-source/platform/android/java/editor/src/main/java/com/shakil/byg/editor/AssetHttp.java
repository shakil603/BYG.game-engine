/* BYG read-only asset transport. MIT. No redirects or implicit token forwarding. */
package com.shakil.byg.editor;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

public class AssetHttp {
    private final AtomicBoolean cancelled=new AtomicBoolean();private volatile HttpURLConnection active;
    public void cancel(){cancelled.set(true);HttpURLConnection c=active;if(c!=null)c.disconnect();}
    public void check()throws IOException {if(cancelled.get()||Thread.currentThread().isInterrupted())throw new IOException("Asset operation stopped.");}
    protected HttpURLConnection open(URL url)throws IOException{return (HttpURLConnection)url.openConnection();}
    private HttpURLConnection request(URL target,String auth,String secret)throws IOException {
        check();AiEndpoint.key(secret);if(!secret.isEmpty()&&!target.getProtocol().equals("https"))throw new IOException("Asset credentials require HTTPS.");
        HttpURLConnection c=open(target);active=c;c.setRequestMethod("GET");c.setConnectTimeout(8000);c.setReadTimeout(45000);c.setInstanceFollowRedirects(false);c.setRequestProperty("User-Agent","BYG/1.0.0 open-source native asset browser");c.setRequestProperty("Accept-Encoding","identity");
        if(!secret.isEmpty()) {
            if(auth.equals("bearer"))c.setRequestProperty("Authorization","Bearer "+secret);else if(auth.equals("token"))c.setRequestProperty("Authorization","Token "+secret);else if(auth.equals("x-api-key")||auth.equals("api-key"))c.setRequestProperty(auth,secret);else throw new IOException("Unsupported token header; no request was sent.");
        }
        return c;
    }
    private void status(HttpURLConnection c)throws IOException {check();int status=c.getResponseCode();if(status!=200)throw new IOException(status>=300&&status<400?"Asset redirect refused; credentials were not forwarded.":"Asset API/media HTTP "+status+". Check access, rate limits and availability. Provider error bodies are not displayed.");}
    public byte[] bytes(URL target,String auth,String secret,int limit)throws IOException {
        HttpURLConnection c=request(target,auth,secret);
        try{status(c);if(c.getContentLengthLong()>limit)throw new IOException("Asset response exceeds its size limit.");try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()){byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1){check();if(out.size()+n>limit)throw new IOException("Asset response exceeds its size limit.");out.write(b,0,n);}return out.toByteArray();}}finally{c.disconnect();active=null;}
    }
    public String json(URL target,String auth,String secret,int limit)throws IOException {String text=AiContext.text(bytes(target,auth,secret,limit));return AiProtocol.redact(text,secret);}
    public void file(URL url,String auth,String secret,long expected,String checksum,File destination,SketchfabClient.Progress progress,long offset,long total)throws IOException {
        if(expected<=0||expected>SketchfabClient.MAX_ARCHIVE)throw new IOException("Missing/oversized asset byte count.");HttpURLConnection c=request(url,auth,secret);boolean done=false;
        try {
            status(c);long declared=c.getContentLengthLong();if(declared>0&&declared!=expected)throw new IOException("Asset size changed; request a new plan.");
            MessageDigest digest=null;if(!checksum.isEmpty()){if(!checksum.matches("[a-fA-F0-9]{32}|[a-fA-F0-9]{64}"))throw new IOException("Invalid asset checksum metadata.");try{digest=MessageDigest.getInstance(checksum.length()==32?"MD5":"SHA-256");}catch(Exception e){throw new IOException("Checksum algorithm is unavailable.");}}
            long bytes=0;try(InputStream in=c.getInputStream();FileOutputStream out=new FileOutputStream(destination)){byte[] buffer=new byte[16384];int n;while((n=in.read(buffer))!=-1){check();bytes+=n;if(bytes>expected)throw new IOException("Asset exceeded its approved size.");out.write(buffer,0,n);if(digest!=null)digest.update(buffer,0,n);progress.bytes(offset+bytes,total);}out.getFD().sync();}
            if(bytes!=expected)throw new IOException("Incomplete asset download.");
            if(digest!=null){StringBuilder value=new StringBuilder();for(byte b:digest.digest())value.append(String.format(Locale.ROOT,"%02x",b&255));if(!value.toString().equalsIgnoreCase(checksum))throw new IOException("Asset checksum mismatch. No files were imported.");}check();done=true;
        }finally{c.disconnect();active=null;if(!done)destination.delete();}
    }
}
