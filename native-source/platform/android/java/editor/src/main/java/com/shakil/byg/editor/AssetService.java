/* BYG multi-provider assets. MIT. Native Sketchfab + Poly Haven + explicit custom JSON adapters. */
package com.shakil.byg.editor;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;
import org.json.*;

public class AssetService {
    public interface Credentials{String token(String provider)throws IOException;}
    public static final class Search {
        public final List<AssetRecord> assets;public final String note;
        Search(List<AssetRecord> assets,String note){this.assets=Collections.unmodifiableList(assets);this.note=note;}
    }
    private final List<AssetConnection> custom;private final Credentials credentials;private final AssetHttp http;private final SketchfabClient sketchfab;private JSONObject polyCatalog;
    public AssetService(List<AssetConnection> custom,Credentials credentials){this(custom,credentials,new AssetHttp(),new SketchfabClient());}
    public AssetService(List<AssetConnection> custom,Credentials credentials,AssetHttp http,SketchfabClient sketchfab){this.custom=Collections.unmodifiableList(new ArrayList<>(custom));this.credentials=credentials;this.http=http;this.sketchfab=sketchfab;}
    public void cancel(){http.cancel();sketchfab.cancel();}
    public void check()throws IOException{http.check();sketchfab.check();}
    public List<String> providers(){List<String> out=new ArrayList<>(Arrays.asList("polyhaven","sketchfab"));for(AssetConnection c:custom)out.add(c.id);return out;}
    public String label(String provider){if(provider.equals("any"))return "All configured providers";if(provider.equals("sketchfab"))return "Sketchfab";if(provider.equals("polyhaven"))return "Poly Haven";for(AssetConnection c:custom)if(c.id.equals(provider))return c.name;return "Unknown provider";}
    private AssetConnection connection(String id)throws IOException {for(AssetConnection c:custom)if(c.id.equals(id))return c;throw new IOException("This custom asset connection is no longer available.");}
    protected URL polyApi(String path)throws IOException{return new URL("https://api.polyhaven.com/"+path);}
    private JSONObject poly(String path)throws IOException {try{return new JSONObject(http.json(polyApi(path),"none","",4*1024*1024));}catch(JSONException e){throw new IOException("Invalid Poly Haven response.");}}
    private JSONObject catalog()throws IOException {if(polyCatalog==null)polyCatalog=poly("assets?type=models");return polyCatalog;}
    public static URL polyMedia(String value)throws IOException {try{URI u=new URI(value);String host=u.getHost()==null?"":u.getHost().toLowerCase(Locale.ROOT);if(!"https".equals(u.getScheme())||u.getUserInfo()!=null||u.getFragment()!=null||(u.getPort()!=-1&&u.getPort()!=443)||!(host.equals("dl.polyhaven.org")||host.equals("cdn.polyhaven.com")||host.equals("cdn.polyhaven.org")))throw new IOException("Unapproved Poly Haven media URL.");return u.toURL();}catch(URISyntaxException e){throw new IOException("Invalid Poly Haven media URL.");}}
    private AssetRecord polyRecord(String id,JSONObject o)throws IOException {try{if(o.optInt("type",2)!=2||o.optLong("date_published",0)>System.currentTimeMillis()/1000)throw new IOException("This model is not a published free asset.");JSONObject authors=o.getJSONObject("authors");List<String> names=new ArrayList<>();Iterator<String> it=authors.keys();while(it.hasNext())names.add(it.next());Collections.sort(names);StringBuilder credit=new StringBuilder();for(String name:names){if(credit.length()>0)credit.append(", ");credit.append(name);}return AssetRecord.external("polyhaven","Poly Haven",id,o.optString("name",id),credit.toString(),"CC0-1.0","https://polyhaven.com/a/"+id,o.optString("thumbnail_url","https://cdn.polyhaven.com/asset_img/thumbs/"+id+".png?width=256&height=256"),o.optLong("polycount",0),true);}catch(JSONException e){throw new IOException("Incomplete Poly Haven creator metadata.");}}
    private List<AssetRecord> polySearch(String q)throws IOException {
        if(q.length()>100)throw new IOException("Poly Haven search accepts at most 100 characters.");JSONObject catalog=catalog();List<String> ids=new ArrayList<>();
        try {
            JSONObject response=poly("search?type=models&limit=12&q="+URLEncoder.encode(q.trim().toLowerCase(Locale.ROOT),"UTF-8"));JSONArray result=response.getJSONArray("results");
            for(int i=0;i<Math.min(12,result.length());i++){String id=result.getJSONObject(i).getString("slug");if(catalog.optJSONObject(id)!=null)ids.add(id);}
        }catch(IOException|JSONException unavailable) {
            Iterator<String> all=catalog.keys();List<String> matches=new ArrayList<>();String needle=q.trim().toLowerCase(Locale.ROOT);
            while(all.hasNext()){String id=all.next();JSONObject meta=catalog.optJSONObject(id);if(meta!=null&&(id+" "+meta.optString("name")+" "+meta.optString("tags")+" "+meta.optString("category")).toLowerCase(Locale.ROOT).contains(needle))matches.add(id);}
            Collections.sort(matches);ids.addAll(matches.subList(0,Math.min(12,matches.size())));
            if(ids.isEmpty())throw new IOException("Poly Haven semantic search was unavailable and its local keyword fallback found no exact match.");
        }
        List<AssetRecord> out=new ArrayList<>();for(String id:ids)try{out.add(polyRecord(id,catalog.getJSONObject(id)));}catch(JSONException|IOException invalid){}return out;
    }
    private JSONObject customJson(AssetConnection c,String path)throws IOException {String secret=credentials.token(c.id);try{return new JSONObject(http.json(new URL(c.base+path),c.auth,secret,2*1024*1024));}catch(JSONException e){throw new IOException(c.name+" did not return the supported BYG asset JSON contract.");}}
    private AssetRecord customRecord(AssetConnection c,JSONObject o)throws IOException {try{if(!o.getBoolean("downloadable"))throw new IOException("Model is not downloadable.");return AssetRecord.external(c.id,c.name,o.getString("id"),o.getString("name"),o.getString("author"),o.getString("license"),o.getString("source"),o.optString("thumbnail_url"),o.optLong("faces",0),o.getBoolean("free"));}catch(JSONException e){throw new IOException("Custom asset metadata lacks reliable price/licence/creator/source fields.");}}
    public Search search(String provider,String q)throws IOException {
        SketchfabClient.query(q);List<String> selected=provider.equals("any")?providers():Collections.singletonList(provider);List<AssetRecord> all=new ArrayList<>();StringBuilder notes=new StringBuilder();
        for(String id:selected){check();try{List<AssetRecord> found;
            if(id.equals("sketchfab"))found=sketchfab.search(q);else if(id.equals("polyhaven"))found=polySearch(q);else{AssetConnection c=connection(id);JSONObject body=customJson(c,"/search?q="+URLEncoder.encode(q.trim(),"UTF-8")+"&limit=12");JSONArray a=body.getJSONArray("results");if(a.length()>100)throw new IOException("Custom search returned too many records.");found=new ArrayList<>();for(int i=0;i<Math.min(12,a.length());i++)try{found.add(customRecord(c,a.getJSONObject(i)));}catch(IOException invalid){}}
            all.addAll(found);notes.append(label(id)).append(": ").append(found.size()).append(" permitted result(s), up to 12 shown. ");
        }catch(IOException|JSONException e){check();notes.append(label(id)).append(": ").append(e instanceof IOException?e.getMessage():"invalid JSON metadata").append(' ');}}
        return new Search(all,notes.toString());
    }
    public AssetPlan prepare(AssetRecord selected)throws IOException {
        check();if(selected.provider.equals("sketchfab")){SketchfabClient.Download d=sketchfab.prepare(selected,credentials.token("sketchfab"));return new AssetPlan(d.asset,d.glb?"glb":"zip",Collections.singletonList(new AssetPlan.Part(d.glb?"scene.glb":"download.txt",d.url,d.size,"")),null);}
        if(selected.provider.equals("polyhaven")) {
            AssetRecord current=polyRecord(selected.uid,poly("info/"+selected.uid));if(!selected.sameLicense(current))throw new IOException("Poly Haven creator/licence changed. Search again.");
            try{JSONObject all=poly("files/"+selected.uid).getJSONObject("gltf");JSONObject chosen=null;for(String resolution:new String[]{"1k","2k","4k"}){JSONObject r=all.optJSONObject(resolution);if(r!=null&&r.optJSONObject("gltf")!=null){chosen=r.getJSONObject("gltf");break;}}if(chosen==null)throw new IOException("No supported mobile glTF variant was returned.");
                String url=chosen.getString("url");String name=URLDecoder.decode(new URL(url).getPath().substring(new URL(url).getPath().lastIndexOf('/')+1),"UTF-8");List<AssetPlan.Part> parts=new ArrayList<>();parts.add(part(name,chosen,true,null));JSONObject include=chosen.optJSONObject("include");if(include!=null){Iterator<String> keys=include.keys();while(keys.hasNext()){String path=keys.next();parts.add(part(path,include.getJSONObject(path),true,null));}}return new AssetPlan(current,"bundle",parts,null);
            }catch(JSONException e){throw new IOException("Incomplete Poly Haven glTF/dependency plan.");}
        }
        AssetConnection c=connection(selected.provider);try{JSONObject data=customJson(c,"/assets/"+selected.uid);AssetRecord current=customRecord(c,data);if(!selected.sameLicense(current))throw new IOException("Asset licence/creator changed. Search again.");JSONObject download=data.getJSONObject("download");String format=download.getString("format");if(format.equals("gltf_zip"))format="zip";if(!format.equals("glb")&&!format.equals("zip"))throw new IOException("Custom asset adapter must return GLB or glTF ZIP; other vendor APIs need an adapter.");return new AssetPlan(current,format,Collections.singletonList(part(format.equals("glb")?"scene.glb":"download.txt",download,false,c)),c);}catch(JSONException e){throw new IOException("Custom API did not provide a complete supported download plan.");}
    }
    private AssetPlan.Part part(String path,JSONObject data,boolean poly,AssetConnection c)throws IOException,JSONException {return new AssetPlan.Part(path,poly?polyMedia(data.getString("url")):c.media(data.getString("url")),data.getLong("size"),data.optString("sha256",data.optString("md5","")));}
    private String[] auth(AssetPlan plan,URL url)throws IOException {AssetConnection c=plan.connection;if(c!=null&&c.mediaAuth&&c.sameOrigin(url))return new String[]{c.auth,credentials.token(c.id)};return new String[]{"none",""};}
    public File download(AssetPlan plan,File cache,SketchfabClient.Progress progress)throws IOException {
        check();if(!cache.isDirectory()&&!cache.mkdirs())throw new IOException("Cannot open private asset cache.");File archive=File.createTempFile("byg-asset-",plan.format.equals("glb")?".glb":".zip",cache),stage=null;boolean done=false;
        try {
            if(!plan.format.equals("bundle")){AssetPlan.Part p=plan.parts.get(0);String[] auth=auth(plan,p.url);http.file(p.url,auth[0],auth[1],p.size,p.checksum,archive,progress,0,plan.size);}
            else {
                stage=new File(cache,"bundle-"+UUID.randomUUID());if(!stage.mkdir())throw new IOException("Cannot stage model dependencies.");long offset=0;
                for(AssetPlan.Part p:plan.parts){check();File f=new File(stage,p.path);if(!f.getParentFile().isDirectory()&&!f.getParentFile().mkdirs())throw new IOException("Cannot stage dependency path.");if(!f.getCanonicalPath().startsWith(stage.getCanonicalPath()+File.separator))throw new IOException("Dependency leaves staging.");String[] auth=auth(plan,p.url);http.file(p.url,auth[0],auth[1],p.size,p.checksum,f,progress,offset,plan.size);offset+=p.size;}
                try(ZipOutputStream zip=new ZipOutputStream(new FileOutputStream(archive))){byte[] buffer=new byte[16384];for(AssetPlan.Part p:plan.parts){check();zip.putNextEntry(new ZipEntry(p.path));try(InputStream in=new FileInputStream(new File(stage,p.path))){int n;while((n=in.read(buffer))!=-1){check();zip.write(buffer,0,n);}}zip.closeEntry();}}
            }
            check();done=true;return archive;
        }finally{if(stage!=null)AssetImporter.remove(stage);if(!done)archive.delete();}
    }
    public byte[] thumbnail(AssetRecord asset)throws IOException {
        if(asset.thumbnail.isEmpty())throw new IOException("No provider thumbnail is available.");URL url;String auth="none",key="";
        if(asset.provider.equals("sketchfab"))url=SketchfabClient.archiveUrl(asset.thumbnail);else if(asset.provider.equals("polyhaven"))url=polyMedia(asset.thumbnail);else{AssetConnection c=connection(asset.provider);url=c.media(asset.thumbnail);if(c.mediaAuth&&c.sameOrigin(url)){auth=c.auth;key=credentials.token(c.id);}}
        return http.bytes(url,auth,key,2*1024*1024);
    }
}
