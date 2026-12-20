/* Original BYG opt-in, bounded project context. MIT. No automatic full-project upload. */
package com.shakil.byg.editor;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.*;
import java.util.*;
import org.json.*;

public final class AiContext {
    private AiContext(){}
    public static final class Snapshot {
        public final String json;
        public final Map<String,String> hashes;
        Snapshot(String json,Map<String,String> hashes){this.json=json;this.hashes=Collections.unmodifiableMap(new LinkedHashMap<>(hashes));}
    }
    public static List<String> selectedPaths(String lines)throws IOException{
        if(lines==null)lines="";if(lines.length()>2048)throw new IOException("Context path input exceeds the size limit.");
        List<String> out=new ArrayList<>();for(String line:lines.split("\\r?\\n"))if(!line.trim().isEmpty())out.add(line.trim());
        if(out.size()>8)throw new IOException("Share at most 8 selected text files per request.");return out;
    }
    public static String text(byte[] bytes)throws IOException{
        try{String s=StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(bytes)).toString();if(s.indexOf('\0')>=0)throw new IOException("Only UTF-8 text context is accepted.");return s;}catch(CharacterCodingException e){throw new IOException("Selected context is not UTF-8 text.");}
    }
    public static Snapshot capture(AiWorkspace w,boolean manifest,List<String> selected)throws IOException{
        try{
            JSONObject c=new JSONObject();c.put("engine","BYG native 2D and 3D editor, English interface, SHAKIL — OWNER & DEVELOPER");JSONArray entries=new JSONArray();Map<String,String> hashes=new LinkedHashMap<>();Set<String> resolvedPaths=new HashSet<>();int total=0;
            if(selected.size()>8)throw new IOException("Share at most 8 selected text files per request.");
            if((manifest||!selected.isEmpty())&&w==null)throw new IOException("Select a project before sharing context.");
            for(String p:selected){
                if(!resolvedPaths.add(p.equals("project.byg")||p.equals("project.godot")?"project.godot":p.toLowerCase(Locale.ROOT)))throw new IOException("Duplicate selected context path or configuration alias.");
                File f;
                if(p.equals("project.godot")){f=new File(w.root,p);if(!f.equals(f.getCanonicalFile()))throw new IOException("Context symlinks are not allowed.");}
                else f=w.resolve(p);
                byte[] bytes=AiWorkspace.read(f,24576);total+=bytes.length;if(total>65536)throw new IOException("Selected context exceeds 64 KiB. Share fewer files.");
                String text=text(bytes),h=AiWorkspace.hash(bytes);JSONObject e=new JSONObject();e.put("path",p);e.put("sha256",h);e.put("content",text);entries.put(e);hashes.put(p,h);
            }
            c.put("selected_files",entries);
            if(manifest){JSONArray names=new JSONArray();walk(w.root,w.root,"",0,names,new int[]{0});c.put("manifest_names_only",names);c.put("manifest_limit","At most 80 entries, depth 3; private, hidden and symlink paths omitted.");}
            return new Snapshot(c.toString(2),hashes);
        }catch(JSONException e){throw new IOException("Could not prepare request context.");}
    }
    public static Snapshot withMemory(Snapshot original,String memory)throws IOException{try{JSONObject c=new JSONObject(original.json);c.put("saved_byg_memory",new JSONObject(memory));return new Snapshot(c.toString(),original.hashes);}catch(JSONException e){throw new IOException("Cannot attach saved BYG memory.");}}
    private static void walk(File root,File dir,String prefix,int depth,JSONArray names,int[] visited)throws IOException,JSONException{
        if(depth>3||names.length()>=80||visited[0]>=512)return;
        File[] children=dir.listFiles();if(children==null)return;Arrays.sort(children,Comparator.comparing(File::getName));
        for(File f:children){
            if(++visited[0]>512||names.length()>=80)return;
            String n=f.getName(),lower=n.toLowerCase(Locale.ROOT);
            if(!n.matches("[A-Za-z0-9][A-Za-z0-9_.\\-]*")||n.startsWith(".")||lower.contains("credential")||lower.contains("secret")||lower.contains("keystore")||lower.contains("api_key")||lower.contains("password")||Arrays.asList("addons","android","build","export","exports","keys","private").contains(lower)||!f.equals(f.getCanonicalFile()))continue;
            if(!f.getCanonicalPath().startsWith(root.getPath()+File.separator))continue;
            String path=prefix+n;
            if(f.isDirectory())walk(root,f,path+"/",depth+1,names,visited);
            else if(!lower.endsWith(".p12")&&!lower.endsWith(".jks")&&!lower.endsWith(".pem")&&!lower.endsWith(".key")&&!lower.endsWith(".env"))names.put(path);
        }
    }
}
