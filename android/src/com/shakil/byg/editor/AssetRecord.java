/* BYG licensed asset metadata. MIT. Source/provider/author/licence remain visible. */
package com.shakil.byg.editor;
import java.io.IOException;
import java.net.*;
import java.util.*;
import org.json.*;

public final class AssetRecord {
    public static final String BY="322a749bcfa841b29dff1e8a1bb74b0b",CC0="7c23a1ba438d4306920229c12afcb5f9";
    public final String uid,name,author,license,licenseUrl,source,provider,providerLabel,thumbnail;public final long faces;
    private AssetRecord(String provider,String providerLabel,String uid,String name,String author,String license,String source,String thumbnail,long faces)throws IOException {
        identity(provider,uid);this.provider=provider;this.providerLabel=text(providerLabel,100);this.uid=uid;this.name=text(name,240);this.author=text(author,200);this.license=license;
        this.licenseUrl=license.equals("CC0 1.0")?"https://creativecommons.org/publicdomain/zero/1.0/":"https://creativecommons.org/licenses/by/4.0/";this.source=sourceUrl(source);this.thumbnail=thumbnail==null?"":thumbnail;this.faces=Math.max(0,faces);
    }
    public static void uid(String id)throws IOException{if(id==null||!id.matches("[a-f0-9]{32}"))throw new IOException("Invalid Sketchfab model identifier.");}
    public static void identity(String provider,String id)throws IOException {if(provider==null||!provider.matches("sketchfab|polyhaven|custom_[a-f0-9]{32}")||id==null||!id.matches("[A-Za-z0-9][A-Za-z0-9_-]{0,99}"))throw new IOException("Invalid asset/provider identifier.");}
    private static String text(String s,int max)throws IOException{if(s==null||s.trim().isEmpty()||s.length()>max||s.indexOf('\0')>=0)throw new IOException("Invalid model metadata.");for(int i=0;i<s.length();i++)if(Character.isISOControl(s.charAt(i))||Character.getType(s.charAt(i))==Character.FORMAT)throw new IOException("Invalid model display metadata.");return s.trim();}
    private static String sourceUrl(String value)throws IOException {try{URI u=new URI(value);if(!"https".equals(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null||u.getFragment()!=null||u.getRawQuery()!=null)throw new IOException("Asset source must be a public HTTPS page without embedded credentials/query.");return u.toASCIIString();}catch(URISyntaxException e){throw new IOException("Invalid asset source URL.");}}
    public static AssetRecord external(String provider,String label,String id,String name,String author,String licence,String source,String thumbnail,long faces,boolean free)throws IOException {
        if(!free)throw new IOException("Paid/unknown-price assets are not downloaded automatically.");String allowed;
        if(Arrays.asList("CC0-1.0","CC0 1.0").contains(licence))allowed="CC0 1.0";else if(Arrays.asList("CC-BY-4.0","CC BY 4.0").contains(licence))allowed="CC BY 4.0";else throw new IOException("Only verified CC0 1.0 / CC BY 4.0 assets are imported. NC/ND/paid/unknown licences are blocked.");
        return new AssetRecord(provider,label,id,name,author,allowed,source,thumbnail,faces);
    }
    public static AssetRecord parse(JSONObject o)throws IOException {
        try {
            String id=o.getString("uid");uid(id);if(!o.optBoolean("isDownloadable",false))throw new IOException("The creator has not enabled model downloads.");JSONObject l=o.getJSONObject("license");String lid=l.optString("uid","");if(lid.isEmpty()){String uri=l.optString("uri","");lid=uri.substring(uri.lastIndexOf('/')+1);}
            boolean zero=lid.equals(CC0),by=lid.equals(BY);if(!zero&&!by)throw new IOException("This asset is not CC0 or CC BY. Restricted/NC/ND/paid/unknown licenses are not imported.");
            String slug=l.optString("slug",zero?"cc0":"by");if(!slug.equals(zero?"cc0":"by"))throw new IOException("License metadata does not match its known identifier.");
            JSONObject user=o.getJSONObject("user");String author=user.optString("displayName","");if(author.trim().isEmpty())author=user.optString("username","");
            String thumbnail="";JSONObject thumbs=o.optJSONObject("thumbnails");JSONArray images=thumbs==null?null:thumbs.optJSONArray("images");int best=Integer.MAX_VALUE;
            if(images!=null)for(int i=0;i<Math.min(32,images.length());i++){JSONObject image=images.optJSONObject(i);if(image==null)continue;int width=image.optInt("width");if(width>=128&&width<=1024&&width<best){thumbnail=image.optString("url");best=width;}}
            return new AssetRecord("sketchfab","Sketchfab",id,o.getString("name"),author,zero?"CC0 1.0":"CC BY 4.0","https://sketchfab.com/3d-models/"+id,thumbnail,o.optLong("faceCount",0));
        }catch(JSONException e){throw new IOException("Model metadata is incomplete.");}
    }
    public boolean sameLicense(AssetRecord other){return provider.equals(other.provider)&&uid.equals(other.uid)&&license.equals(other.license)&&author.equals(other.author);}
    public String describe(){return name+"\nBy "+author+"\n"+license+" / "+faces+" faces\nProvided by "+providerLabel+"\n"+source+"\n"+licenseUrl;}
    public String credit(){return "Model: "+name+"\nCreator: "+author+"\nSource: "+source+"\nLicense: "+license+"\nLicense URL: "+licenseUrl+"\nProvided by "+providerLabel+". No endorsement implied.\nChanges: imported as supplied; describe later modifications in your game credits.\n\nFor CC BY, include this creator/source/license credit in credits accessible to your game's end users, not only this source folder.\n";}
}
