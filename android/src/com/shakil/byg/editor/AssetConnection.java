/* BYG custom asset API connection contract. MIT. No arbitrary vendor API is guessed from a token. */
package com.shakil.byg.editor;
import java.io.IOException;
import java.net.*;
import java.util.*;
import org.json.*;

public final class AssetConnection {
    public final String id,revision,name,base,auth;public final boolean local,mediaAuth;public final Set<String> mediaHosts;
    public AssetConnection(String id,String revision,String name,String base,String auth,boolean local,String hosts,boolean mediaAuth)throws IOException {
        if(id==null||!id.matches("custom_[a-f0-9]{32}")||revision==null||!revision.matches("[a-f0-9-]{36}"))throw new IOException("Invalid asset connection ID.");
        this.id=id;this.revision=revision;this.name=SpeechProtocol.clean(name.trim(),80);if(this.name.isEmpty())throw new IOException("Enter an asset provider name.");this.base=AiEndpoint.normalize(base,local);this.local=local;
        if(!Arrays.asList("none","bearer","token","x-api-key","api-key").contains(auth))throw new IOException("Choose a supported asset authentication header.");this.auth=auth;this.mediaAuth=mediaAuth;
        LinkedHashSet<String> allowed=new LinkedHashSet<>();try{allowed.add(new URI(this.base).getHost().toLowerCase(Locale.ROOT));}catch(URISyntaxException e){throw new IOException("Invalid asset API origin.");}
        if(hosts.length()>2048)throw new IOException("Too many custom media hosts.");for(String raw:hosts.split("[\\s,]+")){String h=raw.trim().toLowerCase(Locale.ROOT);if(h.isEmpty())continue;if(!h.matches("[a-z0-9][a-z0-9.-]{0,250}")||h.contains("..")||h.endsWith(".")||h.startsWith("-"))throw new IOException("Enter exact media hostnames, not URLs or wildcards.");allowed.add(h);}if(allowed.size()>16)throw new IOException("At most 16 approved media hosts per connection.");mediaHosts=Collections.unmodifiableSet(allowed);
    }
    private String hostsText(){StringBuilder out=new StringBuilder();for(String host:mediaHosts){if(out.length()>0)out.append("\n");out.append(host);}return out.toString();}
    public JSONObject json()throws JSONException {return new JSONObject().put("id",id).put("revision",revision).put("name",name).put("base",base).put("auth",auth).put("local",local).put("media_auth",mediaAuth).put("media_hosts",hostsText());}
    public static AssetConnection from(JSONObject o)throws IOException {try{return new AssetConnection(o.getString("id"),o.getString("revision"),o.getString("name"),o.getString("base"),o.optString("auth","bearer"),o.optBoolean("local",false),o.optString("media_hosts"),o.optBoolean("media_auth",false));}catch(JSONException e){throw new IOException("Asset connection settings are damaged.");}}
    public String fingerprint(){return id+"\n"+revision+"\n"+base+"\n"+auth+"\n"+mediaAuth+"\n"+mediaHosts;}
    public boolean sameOrigin(URL url)throws IOException {try{URI own=new URI(base);int p=own.getPort()<0?(own.getScheme().equals("https")?443:80):own.getPort();int q=url.getPort()<0?url.getDefaultPort():url.getPort();return own.getScheme().equals(url.getProtocol())&&own.getHost().equalsIgnoreCase(url.getHost())&&p==q;}catch(URISyntaxException e){throw new IOException("Invalid approved asset origin.");}}
    public URL media(String value)throws IOException {
        try{URI u=new URI(value);if(u.getHost()==null||u.getUserInfo()!=null||u.getFragment()!=null||!mediaHosts.contains(u.getHost().toLowerCase(Locale.ROOT)))throw new IOException("Media host was not approved in this asset connection.");URL url=u.toURL();if(!u.getScheme().equals("https")&&!(local&&u.getScheme().equals("http")&&sameOrigin(url)&&AiEndpoint.localAddress(u.getHost())))throw new IOException("Asset media must use HTTPS or the explicitly approved keyless local API origin.");if(!sameOrigin(url)&&u.getPort()!=-1&&u.getPort()!=443)throw new IOException("Unapproved custom media port.");return url;}catch(URISyntaxException e){throw new IOException("Invalid asset media URL.");}
    }
    public String binding(){return "asset\n"+id+"\n"+base+"\n"+auth;}
}
