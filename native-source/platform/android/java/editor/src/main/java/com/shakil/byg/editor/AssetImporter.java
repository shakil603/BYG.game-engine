/* Original BYG confined, bounded glTF/GLB asset import. MIT.
 * New per-UID directories only; no scripts/plugins, external resource URIs or overwrite. */
package com.shakil.byg.editor;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.*;
import org.json.*;

public final class AssetImporter {
    public static final int MAX_FILES=512,MAX_FILE=64*1024*1024,MAX_JSON=4*1024*1024;
    public static final long MAX_TOTAL=192L*1024*1024;
    public interface Check{void run()throws IOException;}
    private AssetImporter(){}
    public static void path(String name)throws IOException{
        if(name==null||name.isEmpty()||name.length()>240||name.startsWith("/")||name.contains("\\")||name.contains(":")||name.indexOf('\0')>=0)throw new IOException("Unsafe archive path.");for(int i=0;i<name.length();i++)if(Character.isISOControl(name.charAt(i))||Character.getType(name.charAt(i))==Character.FORMAT)throw new IOException("Control/format characters are not allowed in asset paths.");String[] parts=name.split("/",-1);if(parts.length>9)throw new IOException("Asset directory nesting exceeds the limit.");
        for(String p:parts)if(p.isEmpty()||p.equals(".")||p.equals("..")||p.startsWith(".")||p.length()>100)throw new IOException("Hidden/traversal asset paths are not allowed.");
        String lower=name.toLowerCase(Locale.ROOT);String ext=lower.substring(lower.lastIndexOf('.')+1);if(!Arrays.asList("gltf","glb","bin","png","jpg","jpeg","webp","txt").contains(ext))throw new IOException("Archive contains an unsupported file type; scripts/plugins/executables are never imported.");
    }
    private static File child(File root,String path)throws IOException{path(path);File f=root;for(String p:path.split("/")){f=new File(f,p).getAbsoluteFile();if(!f.equals(f.getCanonicalFile()))throw new IOException("Asset paths cannot contain symlinks.");}if(!f.getPath().startsWith(root.getCanonicalPath()+File.separator))throw new IOException("Asset path leaves its folder.");return f;}
    private static String hash(File f,Check check)throws IOException{try{MessageDigest d=MessageDigest.getInstance("SHA-256");try(InputStream in=new FileInputStream(f)){byte[] b=new byte[16384];int n;long size=0;while((n=in.read(b))!=-1){check.run();size+=n;if(size>MAX_FILE)throw new IOException("Asset file exceeds 64 MiB.");d.update(b,0,n);}}StringBuilder out=new StringBuilder();for(byte v:d.digest())out.append(String.format(Locale.ROOT,"%02x",v&255));return out.toString();}catch(java.security.NoSuchAlgorithmException e){throw new IOException("SHA-256 is unavailable.");}}
    public static final class Prepared {
        public final File folder;public final AssetRecord asset;public final Map<String,String> hashes;public final String main;public final long bytes;
        Prepared(File f,AssetRecord a,Map<String,String> h,String main,long bytes){folder=f;asset=a;hashes=Collections.unmodifiableMap(h);this.main=main;this.bytes=bytes;}
        public String review(){StringBuilder s=new StringBuilder(asset.describe()+"\n\nValidated: "+hashes.size()+" files / "+String.format(Locale.ROOT,"%.1f MiB",bytes/1048576.0)+"\nScene: "+main+"\nDestination: assets/sketchfab/"+asset.uid+"/\n\nNew folder only; existing files are never overwritten. No code is executed. Engine import uses native parsers, not a security sandbox.\n\n");for(String p:hashes.keySet())s.append(p).append('\n');s.append("\nBYG-ASSET-CREDITS.txt is included. CC BY credits must also be visible to your game's end users. Save the project before import and test mobile memory/performance yourself.");return s.toString();}
    }
    public static Prepared prepare(File archive,boolean glb,File store,AssetRecord asset,Check check)throws IOException{
        AssetRecord.identity(asset.provider,asset.uid);if(!store.isDirectory()&&!store.mkdirs())throw new IOException("Cannot create private asset staging folder.");File stage=new File(store,"stage-"+UUID.randomUUID());if(!stage.mkdir())throw new IOException("Cannot stage this asset.");boolean done=false;long total=0;Set<String> paths=new HashSet<>();List<String> names=new ArrayList<>();
        try{
            if(glb){File dest=new File(stage,"scene.glb");copy(archive,dest,check);total=dest.length();names.add("scene.glb");}
            else try(ZipInputStream zip=new ZipInputStream(new FileInputStream(archive),StandardCharsets.UTF_8)){
                ZipEntry entry;int entries=0;while((entry=zip.getNextEntry())!=null){check.run();if(++entries>MAX_FILES)throw new IOException("Archive contains too many entries.");String name=entry.getName();if(entry.isDirectory()){String stripped=name.endsWith("/")?name.substring(0,name.length()-1):name;path(stripped+"/directory.txt");zip.closeEntry();continue;}path(name);if((name.equalsIgnoreCase("BYG-ASSET-CREDITS.txt")||name.equalsIgnoreCase("BYG-ASSET-CREDITS.txt")))throw new IOException("Reserved asset credit filename in archive.");if(!paths.add(name.toLowerCase(Locale.ROOT)))throw new IOException("Duplicate/case-conflicting archive path.");if(entry.getSize()>MAX_FILE)throw new IOException("An archive file is too large.");File dest=child(stage,name);File parent=dest.getParentFile();if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Cannot create asset subfolder.");long size=0;try(OutputStream out=new FileOutputStream(dest)){byte[] b=new byte[16384];int n;while((n=zip.read(b))!=-1){check.run();size+=n;total+=n;if(size>MAX_FILE||total>MAX_TOTAL)throw new IOException("Extracted model exceeds mobile safety limits.");out.write(b,0,n);}}names.add(name);zip.closeEntry();
                }
            }
            if(names.isEmpty()||names.size()>MAX_FILES||total>MAX_TOTAL)throw new IOException("Empty or oversized asset.");String main=null;
            for(String name:names){File f=child(stage,name);String lower=name.toLowerCase(Locale.ROOT);if(lower.endsWith(".gltf")||lower.endsWith(".glb")){gltf(f,stage,lower.endsWith(".glb"));if(main==null||name.equals("scene.gltf")||name.equals("scene.glb"))main=name;}else if(lower.endsWith(".png")||lower.endsWith(".jpg")||lower.endsWith(".jpeg")||lower.endsWith(".webp"))image(f,lower);}
            if(main==null)throw new IOException("No valid glTF/GLB scene is present.");write(new File(stage,"BYG-ASSET-CREDITS.txt"),asset.credit());names.remove("BYG-ASSET-CREDITS.txt");names.add("BYG-ASSET-CREDITS.txt");Map<String,String> hashes=new LinkedHashMap<>();long measured=0;for(String name:names){File f=child(stage,name);hashes.put(name,hash(f,check));measured+=f.length();}if(measured>MAX_TOTAL)throw new IOException("Staged asset exceeds the total size budget.");done=true;return new Prepared(stage,asset,hashes,main,measured);
        }finally{if(!done)remove(stage);}
    }
    private static int little(byte[] b,int p){return (b[p]&255)|((b[p+1]&255)<<8)|((b[p+2]&255)<<16)|((b[p+3]&255)<<24);}
    static void gltf(File f,File root,boolean binary)throws IOException{
        byte[] json;
        if(binary)try(RandomAccessFile in=new RandomAccessFile(f,"r")){byte[] h=new byte[20];in.readFully(h);if(little(h,0)!=0x46546c67||little(h,4)!=2||(little(h,8)&0xffffffffL)!=in.length()||little(h,16)!=0x4e4f534a)throw new IOException("Invalid GLB header/version/length.");int n=little(h,12);if(n<=0||n>MAX_JSON||20L+n>in.length())throw new IOException("GLB JSON exceeds its budget.");json=new byte[n];in.readFully(json);long cursor=20L+n;while(cursor<in.length()){if(cursor+8>in.length())throw new IOException("Truncated GLB chunk.");in.seek(cursor);byte[] ch=new byte[8];in.readFully(ch);long len=little(ch,0)&0xffffffffL;cursor+=8+len;if(cursor>in.length())throw new IOException("GLB chunk leaves the file.");}}
        else json=AiWorkspace.read(f,MAX_JSON);
        try{JSONObject o=new JSONObject(AiProtocol.redact(AiContext.text(json).trim(),""));if(!o.getJSONObject("asset").getString("version").equals("2.0"))throw new IOException("Only glTF 2.0 is supported.");uris(o,f.getParentFile(),root);}catch(JSONException e){throw new IOException("Invalid glTF scene JSON.");}
    }
    private static void uris(Object object,File base,File root)throws IOException,JSONException{
        if(object instanceof JSONObject){JSONObject o=(JSONObject)object;Iterator<String> names=o.keys();while(names.hasNext()){String key=names.next();Object value=o.get(key);if(key.equals("uri")){if(!(value instanceof String))throw new IOException("Invalid glTF resource reference.");String uri=(String)value;if(uri.startsWith("data:")){if(!uri.matches("(?s)data:(application/octet-stream|application/gltf-buffer|image/png|image/jpeg|image/webp);base64,[A-Za-z0-9+/=\\r\\n]*"))throw new IOException("Unsupported embedded resource URI.");continue;}
                    try{URI u=new URI(uri);if(u.isAbsolute()||u.getRawAuthority()!=null||u.getQuery()!=null||u.getFragment()!=null)throw new IOException("External model resource links are not imported.");String decoded=URLDecoder.decode(uri.replace("+","%2B"),"UTF-8");path(decoded);File resolved=new File(base,decoded).getAbsoluteFile();if(!resolved.equals(resolved.getCanonicalFile())||!resolved.getCanonicalPath().startsWith(root.getCanonicalPath()+File.separator)||!resolved.isFile())throw new IOException("glTF resource is missing or leaves its imported folder.");}catch(URISyntaxException e){throw new IOException("Invalid model resource URI.");}
                }else uris(value,base,root);}}
        else if(object instanceof JSONArray){JSONArray a=(JSONArray)object;for(int i=0;i<a.length();i++)uris(a.get(i),base,root);}
    }
    static void image(File f,String name)throws IOException{
        try(RandomAccessFile in=new RandomAccessFile(f,"r")){int w=0,h=0;
            if(name.endsWith(".png")){byte[] p=new byte[24];in.readFully(p);if(p[0]!=(byte)137||p[1]!='P'||p[2]!='N'||p[3]!='G')throw new IOException("Invalid PNG asset.");w=((p[16]&255)<<24)|((p[17]&255)<<16)|((p[18]&255)<<8)|(p[19]&255);h=((p[20]&255)<<24)|((p[21]&255)<<16)|((p[22]&255)<<8)|(p[23]&255);}
            else if(name.endsWith(".webp")){byte[] p=new byte[30];in.readFully(p);if(p[0]!='R'||p[8]!='W'||p[9]!='E'||p[10]!='B'||p[11]!='P')throw new IOException("Invalid WebP asset.");if(p[12]=='V'&&p[15]=='X'){w=1+(p[24]&255)+((p[25]&255)<<8)+((p[26]&255)<<16);h=1+(p[27]&255)+((p[28]&255)<<8)+((p[29]&255)<<16);}else throw new IOException("Use PNG/JPEG textures; this WebP variant is not accepted by the bounded importer.");}
            else{if(in.readUnsignedShort()!=0xffd8)throw new IOException("Invalid JPEG asset.");while(in.getFilePointer()<Math.min(in.length(),1048576)){int b=in.readUnsignedByte();if(b!=255)continue;do{b=in.readUnsignedByte();}while(b==255);if(b==216||b==1)continue;if(b==217||b==218)break;int n=in.readUnsignedShort();if(n<2)throw new IOException("Invalid JPEG marker.");if((b>=192&&b<=195)||(b>=197&&b<=199)||(b>=201&&b<=203)||(b>=205&&b<=207)){in.readUnsignedByte();h=in.readUnsignedShort();w=in.readUnsignedShort();break;}in.seek(in.getFilePointer()+n-2);}}
            if(w<=0||h<=0||w>8192||h>8192||(long)w*h>33554432)throw new IOException("Texture dimensions exceed mobile limits or cannot be verified.");
        }
    }
    private static void write(File f,String text)throws IOException{try(FileOutputStream out=new FileOutputStream(f)){out.write(text.getBytes(StandardCharsets.UTF_8));out.getFD().sync();}}
    private static void copy(File source,File dest,Check check)throws IOException{long total=0;try(InputStream in=new FileInputStream(source);FileOutputStream out=new FileOutputStream(dest)){byte[] b=new byte[16384];int n;while((n=in.read(b))!=-1){check.run();total+=n;if(total>MAX_FILE)throw new IOException("Asset file exceeds its size limit.");out.write(b,0,n);}out.getFD().sync();}}
    public static File importTo(File project,Prepared p,Check check)throws IOException{
        File root=new AiWorkspace(project).root,assets=new File(root,"assets"),parent=new File(assets,p.asset.provider);for(File f:new File[]{assets,parent}){if(!f.getAbsoluteFile().equals(f.getCanonicalFile()))throw new IOException("Asset destination cannot be a symlink.");if(!f.isDirectory()&&!f.mkdir())throw new IOException("Cannot create the project asset folder.");}
        File target=new File(parent,p.asset.uid);if(target.exists())throw new IOException("This asset already exists. Existing project files will not be overwritten.");File temp=new File(parent,".byg-asset-"+UUID.randomUUID());if(!temp.mkdir())throw new IOException("Cannot stage project import.");boolean done=false;
        try{for(Map.Entry<String,String> item:p.hashes.entrySet()){check.run();File src=child(p.folder,item.getKey());if(!hash(src,check).equals(item.getValue()))throw new IOException("Downloaded asset changed after review.");File dest=child(temp,item.getKey());if(!dest.getParentFile().isDirectory()&&!dest.getParentFile().mkdirs())throw new IOException("Cannot create imported subfolder.");copy(src,dest,check);if(!hash(dest,check).equals(item.getValue()))throw new IOException("Imported asset integrity check failed.");}check.run();if(target.exists()||!parent.getAbsoluteFile().equals(parent.getCanonicalFile())||!temp.renameTo(target))throw new IOException("Asset destination changed or final rename failed.");done=true;return new File(target,p.main);}finally{if(!done)remove(temp);}
    }
    public static void remove(File folder){if(folder==null||!folder.exists())return;try{if(!folder.getAbsoluteFile().equals(folder.getCanonicalFile())){folder.delete();return;}if(folder.isDirectory()){File[] children=folder.listFiles();if(children!=null)for(File c:children)remove(c);}folder.delete();}catch(IOException ignored){}}
}
