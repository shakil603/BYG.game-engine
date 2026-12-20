/* Original BYG reviewed text-file changes and conflict-aware undo. MIT.
 * No delete operation, shell, tool execution or binary-file writes are exposed.
 * This is a filesystem guard, NOT a sandbox for code a user later runs. */
package com.shakil.byg.editor;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Pattern;

public final class AiWorkspace {
    public static final int MAX_FILES=6, MAX_FILE_BYTES=65536, MAX_TOTAL_BYTES=262144;
    private static final Set<String> EXT=new HashSet<>(Arrays.asList("gd","tscn","tres","gdshader","svg","json","md","txt","csv"));
    private static final Set<String> BLOCKED=new HashSet<>(Arrays.asList("addons","android","build","export","exports","keys","private","credentials","byg-ai"));
    public final File root;
    public AiWorkspace(File root)throws IOException{
        this.root=root.getCanonicalFile();
        File config=new File(this.root,"project.godot");
        if(!this.root.isDirectory()||!config.isFile()||!config.getCanonicalFile().getParentFile().equals(this.root))throw new IOException("Choose a readable BYG project folder.");
    }
    public static void path(String path)throws IOException{
        if(path==null||path.length()>200||!path.matches("[A-Za-z0-9][A-Za-z0-9_./\\-]*"))throw new IOException("Use a short ASCII relative file path.");
        for(String part:path.split("/",-1)){
            String p=part.toLowerCase(Locale.ROOT);
            if(part.isEmpty()||part.equals(".")||part.equals("..")||part.startsWith(".")||BLOCKED.contains(p)||p.contains("credential")||p.contains("secret")||p.contains("api_key")||p.contains("keystore")||p.contains("password"))throw new IOException("Protected or unsafe project path: "+path);
        }
        int dot=path.lastIndexOf('.');String extension=dot<0?"":path.substring(dot+1).toLowerCase(Locale.ROOT);
        if(path.equals("project.byg")||path.equals("project.godot"))return;
        if(!EXT.contains(extension))throw new IOException("Only reviewed source/SVG/JSON/document text and project.godot settings are supported. Binary .scn/.res assets require the native editor, not AI text replacement.");
    }
    public File resolve(String relative)throws IOException{
        path(relative);if(relative.equals("project.byg"))relative="project.godot";File f=root;
        for(String part:relative.split("/")){
            f=new File(f,part).getAbsoluteFile();
            if(!f.equals(f.getCanonicalFile()))throw new IOException("Symlinks are not allowed: "+relative);
        }
        if(!f.getCanonicalPath().startsWith(root.getPath()+File.separator))throw new IOException("Path leaves the project.");
        return f;
    }
    public static byte[] read(File file,int cap)throws IOException{
        if(!file.isFile()||!file.canRead()||file.length()>cap)throw new IOException("File is missing, unreadable or exceeds the size limit.");
        try(InputStream in=new FileInputStream(file);ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] b=new byte[4096];int n;while((n=in.read(b))!=-1){if(out.size()+n>cap)throw new IOException("File exceeds the size limit.");out.write(b,0,n);}return out.toByteArray();
        }
    }
    public static String hash(byte[] data){try{byte[] d=MessageDigest.getInstance("SHA-256").digest(data);StringBuilder b=new StringBuilder();for(byte x:d)b.append(String.format(Locale.ROOT,"%02x",x&255));return b.toString();}catch(Exception e){throw new IllegalStateException(e);}}
    private static String current(File f)throws IOException{return f.exists()?hash(read(f,MAX_FILE_BYTES)):"missing";}
    public static final class Proposal {
        public final String path,content;
        public Proposal(String path,String content){this.path=path;this.content=content;}
    }
    public static final class Draft {
        public final List<Proposal> files;
        public final Map<String,String> before;
        public final Map<String,byte[]> originals;
        private Draft(List<Proposal> files,Map<String,String> before,Map<String,byte[]> originals){this.files=Collections.unmodifiableList(files);this.before=Collections.unmodifiableMap(before);this.originals=Collections.unmodifiableMap(originals);}
    }
    static void content(String path,String text)throws IOException{
        if(text==null||text.indexOf('\0')>=0||text.getBytes(StandardCharsets.UTF_8).length>MAX_FILE_BYTES)throw new IOException("Proposed text is invalid or exceeds 64 KiB: "+path);
        String lower=text.toLowerCase(Locale.ROOT);
        if((path.equals("project.byg")||path.equals("project.godot"))&&(!text.contains("config_version=5")||!text.contains("[application]")||lower.contains("[editor_plugins]")||lower.contains("[autoload]")||lower.contains("[editor]")))throw new IOException("BYG settings must be valid text configuration. Plugin/autoload/editor execution settings require manual editor setup.");
        if(lower.contains("@tool")||lower.contains("editorplugin")||lower.contains("editorscript")||lower.contains("_static_init")||lower.contains(".gdextension"))throw new IOException("Editor-executed/native-extension code is not accepted by this assistant.");
        if(path.toLowerCase(Locale.ROOT).endsWith(".svg")&&(lower.contains("<script")||lower.contains("<!doctype")||lower.contains("<!entity")||lower.contains("foreignobject")||Pattern.compile("(?is)(?:href|src)\\s*=\\s*['\"](?!#)").matcher(text).find()))throw new IOException("SVG scripting or external references are not accepted.");
    }
    public Draft prepare(List<Proposal> proposals,Map<String,String> sharedHashes)throws IOException{
        if(proposals==null||proposals.isEmpty()||proposals.size()>MAX_FILES)throw new IOException("A change set must contain 1 to 6 files.");
        List<Proposal> files=new ArrayList<>();Map<String,String> before=new LinkedHashMap<>();Map<String,byte[]> originals=new LinkedHashMap<>();Set<String> seen=new HashSet<>();int total=0;
        for(Proposal p:proposals){
            File f=resolve(p.path);content(p.path,p.content);
            if(!seen.add(p.path.equals("project.byg")?"project.godot":p.path.toLowerCase(Locale.ROOT)))throw new IOException("Duplicate proposed file path.");
            total+=p.content.getBytes(StandardCharsets.UTF_8).length;if(total>MAX_TOTAL_BYTES)throw new IOException("Change set exceeds 256 KiB.");
            if(f.exists()){
                byte[] old=read(f,MAX_FILE_BYTES);String h=hash(old);
                if(!h.equals(sharedHashes.get(p.path)))throw new IOException("Existing file was not shared in full, or changed after sharing: "+p.path);
                before.put(p.path,h);originals.put(p.path,old);
            }else before.put(p.path,"missing");
            files.add(p);
        }
        // Files cannot simultaneously be another proposed file's parent.
        for(Proposal a:files)for(Proposal b:files)if(b.path.startsWith(a.path+"/"))throw new IOException("A proposed file is also used as a directory.");
        return new Draft(files,before,originals);
    }
    public String review(Draft draft)throws IOException{
        StringBuilder s=new StringBuilder("AI-generated code is untrusted. Save and close files in the editor before applying. Review every line; this is not a code sandbox. No code runs from this panel.\n");
        for(Proposal p:draft.files){
            s.append("\n========== ").append(p.path).append(" ==========\n");
            byte[] old=draft.originals.get(p.path);
            s.append(old==null?"NEW FILE\n":"REPLACE EXISTING FILE (private backup will be kept)\n");
            if(old!=null)s.append("--- BEFORE ---\n").append(new String(old,StandardCharsets.UTF_8)).append('\n');
            s.append("--- AFTER ---\n").append(p.content).append('\n');
        }
        return s.toString();
    }
    private void preflight(Draft draft)throws IOException{
        File config=new File(root,"project.godot");if(!root.isDirectory()||!config.isFile()||!config.getCanonicalFile().getParentFile().equals(root))throw new IOException("The selected BYG project is no longer available. No files were written.");
        for(Proposal p:draft.files){File f=resolve(p.path);if(!current(f).equals(draft.before.get(p.path)))throw new IOException("Conflict: file changed since review: "+p.path);File parent=f.getParentFile();while(!parent.equals(root)){if(parent.exists()&&!parent.isDirectory())throw new IOException("Parent is not a directory.");parent=parent.getParentFile();}}
    }
    private void write(String path,byte[] data,String expected)throws IOException{
        File target=resolve(path),parent=target.getParentFile();
        if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Cannot create the destination folder.");
        target=resolve(path);if(!current(target).equals(expected))throw new IOException("Conflict: file changed while applying: "+path);
        File temp=File.createTempFile(".byg-ai-",".tmp",parent);
        try{
            try(FileOutputStream out=new FileOutputStream(temp)){out.write(data);out.getFD().sync();}
            resolve(path);if(!current(target).equals(expected))throw new IOException("Conflict before replacing: "+path);
            if(!temp.renameTo(target))throw new IOException("Could not atomically replace: "+path);
        }finally{if(temp.exists())temp.delete();}
    }
    public static final class Batch {
        public final File folder;
        public final Properties meta;
        private Batch(File folder,Properties meta){this.folder=folder;this.meta=meta;}
        public String id(){return folder.getName();}
    }
    private static void save(Batch b)throws IOException{
        File temp=new File(b.folder,"manifest.tmp"),dest=new File(b.folder,"manifest.properties");
        try(FileOutputStream out=new FileOutputStream(temp)){b.meta.store(out,"BYG reviewed AI change backup, private local data");out.getFD().sync();}
        if(!temp.renameTo(dest))throw new IOException("Could not save the undo journal.");
    }
    public synchronized Batch apply(Draft draft,File privateStore)throws IOException{
        preflight(draft);File store=privateStore.getCanonicalFile();
        if(store.equals(root)||store.getPath().startsWith(root.getPath()+File.separator))throw new IOException("Backups must be outside the project.");
        if(!store.isDirectory()&&!store.mkdirs())throw new IOException("Cannot create the private backup store.");
        File folder=new File(store,UUID.randomUUID().toString());if(!folder.mkdir())throw new IOException("Cannot create the private backup.");
        Properties m=new Properties();m.setProperty("root",root.getPath());m.setProperty("count",Integer.toString(draft.files.size()));m.setProperty("state","prepared");Batch b=new Batch(folder,m);
        for(int i=0;i<draft.files.size();i++){
            Proposal p=draft.files.get(i);m.setProperty(i+".path",p.path);m.setProperty(i+".before",draft.before.get(p.path));m.setProperty(i+".after",hash(p.content.getBytes(StandardCharsets.UTF_8)));
            byte[] old=draft.originals.get(p.path);if(old!=null)try(FileOutputStream out=new FileOutputStream(new File(folder,i+".before"))){out.write(old);out.getFD().sync();}
        }
        save(b);
        try{
            preflight(draft);
            for(Proposal p:draft.files)write(p.path,p.content.getBytes(StandardCharsets.UTF_8),draft.before.get(p.path));
            m.setProperty("state","applied");save(b);return b;
        }catch(IOException failure){
            // Best effort rollback only when a target still contains OUR bytes;
            // never overwrite a file somebody edited concurrently.
            for(int i=draft.files.size()-1;i>=0;i--){try{restoreEntry(b,i,false);}catch(IOException ignored){}}
            m.setProperty("state","interrupted");try{save(b);}catch(IOException ignored){}
            throw new IOException("Apply did not finish. Unchanged generated files were rolled back where safe. Private backup: "+folder.getName()+". "+failure.getMessage());
        }
    }
    public Batch load(File privateStore,String id)throws IOException{
        if(id==null||!id.matches("[0-9a-f\\-]{36}"))throw new IOException("Invalid backup identifier.");
        File store=privateStore.getCanonicalFile(),folder=new File(store,id);
        if(!folder.getCanonicalFile().getParentFile().equals(store)||!folder.equals(folder.getCanonicalFile()))throw new IOException("Invalid backup folder.");
        Properties m=new Properties();try(InputStream in=new ByteArrayInputStream(read(new File(folder,"manifest.properties"),16384))){m.load(in);}
        if(!root.getPath().equals(m.getProperty("root")))throw new IOException("Backup belongs to a different project.");
        int count;try{count=Integer.parseInt(m.getProperty("count","0"));}catch(Exception e){throw new IOException("Invalid backup journal.");}
        if(count<1||count>MAX_FILES)throw new IOException("Invalid backup journal.");
        for(int i=0;i<count;i++){resolve(m.getProperty(i+".path"));String before=m.getProperty(i+".before",""),after=m.getProperty(i+".after","");if(!(before.equals("missing")||before.matches("[0-9a-f]{64}"))||!after.matches("[0-9a-f]{64}"))throw new IOException("Invalid backup digest.");if(!before.equals("missing")&&!hash(read(new File(folder,i+".before"),MAX_FILE_BYTES)).equals(before))throw new IOException("Backup data is damaged.");}
        return new Batch(folder,m);
    }
    private void restoreEntry(Batch b,int i,boolean strict)throws IOException{
        String p=b.meta.getProperty(i+".path"),before=b.meta.getProperty(i+".before"),after=b.meta.getProperty(i+".after");File target=resolve(p);String now=current(target);
        if(now.equals(before))return;
        if(!now.equals(after)){if(strict)throw new IOException("Undo conflict: file changed after apply: "+p);return;}
        if(before.equals("missing")){
            resolve(p);if(!current(target).equals(after)||!target.delete())throw new IOException("Cannot undo newly created file: "+p);
        }else write(p,read(new File(b.folder,i+".before"),MAX_FILE_BYTES),after);
    }
    public synchronized void restore(Batch batch)throws IOException{
        Batch b=load(batch.folder.getParentFile(),batch.id());if("restored".equals(b.meta.getProperty("state")))throw new IOException("This change set has already been restored.");
        int count=Integer.parseInt(b.meta.getProperty("count"));
        // Check every target before touching any of them.
        for(int i=0;i<count;i++){String now=current(resolve(b.meta.getProperty(i+".path")));if(!now.equals(b.meta.getProperty(i+".before"))&&!now.equals(b.meta.getProperty(i+".after")))throw new IOException("Undo conflict: a file was changed after apply. No files were restored.");}
        for(int i=count-1;i>=0;i--)restoreEntry(b,i,true);
        b.meta.setProperty("state","restored");save(b);
    }
}
