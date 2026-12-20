/* BYG explicit project-file deletion. MIT. No AI/shell/delete-outside-project API.
 * First delete is a same-filesystem atomic rename into owned hidden Trash.
 * Permanent deletion is a separate deliberate action, never automatic expiry.
 */
package com.shakil.byg.editor;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

public final class ProjectTrash {
    public static final String BUCKET=".byg-project-trash";
    private static final String OWNER="BYG PROJECT TRASH v1\n";
    private static final int MAX_RECORDS=1000,MAX_DELETE_ENTRIES=200000,MAX_DEPTH=128;
    private final File journal;
    private final List<File> protectedFolders=new ArrayList<>();
    public interface Check {void run()throws IOException;}
    private interface Operation<T>{T run()throws IOException;}
    private static synchronized <T>T locked(Operation<T> work)throws IOException{return work.run();}
    public interface Renamer {boolean move(File source,File destination);}
    private final Renamer renamer;
    public static final class Plan {
        public final File original;public final String configHash;
        private Plan(File original,String hash){this.original=original;configHash=hash;}
    }
    public static final class Entry {
        public final String id,name,configHash,token;public final File original,payload;
        public final long deletedAt;public final String phase,warning;
        private Entry(String id,String name,File original,String hash,String token,long time,String phase,String warning){this.id=id;this.name=name;this.original=original;configHash=hash;this.token=token;deletedAt=time;this.phase=phase;this.warning=warning;payload=new File(new File(new File(original.getParentFile(),BUCKET),id),"project");}
        private Entry phase(String phase,String warning){return new Entry(id,name,original,configHash,token,deletedAt,phase,warning);}
    }
    public ProjectTrash(File privateJournal,Collection<File> protectedFolders)throws IOException{this(privateJournal,protectedFolders,File::renameTo);}
    /** Injectable real rename failure for tests; production always uses File.renameTo. */
    public ProjectTrash(File privateJournal,Collection<File> forbidden,Renamer renamer)throws IOException{
        journal=privateJournal.getCanonicalFile();this.renamer=renamer;
        if(!journal.isDirectory()&&!journal.mkdirs())throw new IOException("Cannot create the private Trash journal.");
        for(File f:forbidden)if(f!=null)this.protectedFolders.add(f.getCanonicalFile());
        this.protectedFolders.add(journal);
    }
    private static boolean id(String s){return s!=null&&s.matches("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}");}
    private static void interrupted()throws IOException{if(Thread.currentThread().isInterrupted())throw new IOException("Project operation interrupted; inspect Trash before retrying.");}
    private static boolean exists(File file)throws IOException{
        if(file.exists())return true;File parent=file.getParentFile();if(parent==null||!parent.isDirectory())return false;
        String[] names=parent.list();if(names==null)throw new IOException("Cannot inspect the containing folder: "+parent);
        for(String name:names)if(name.equals(file.getName()))return true;return false;
    }
    private static void realDirectory(File folder)throws IOException{
        if(!folder.getAbsoluteFile().equals(folder.getCanonicalFile()))throw new IOException("A project/Trash directory was replaced by a symbolic link: "+folder);
        if(!folder.isDirectory())throw new IOException("Directory is missing or unavailable: "+folder);
    }
    private void allowed(File root)throws IOException{
        if(root.getParentFile()==null||root.getPath().equals(File.separator))throw new IOException("A storage root cannot be deleted as a project.");
        if(Arrays.asList(root.getPath().split(java.util.regex.Pattern.quote(File.separator))).contains(BUCKET))throw new IOException("Trash contents must be managed from Project Trash, not deleted as a new project.");
        for(File forbidden:protectedFolders)if(root.equals(forbidden)||forbidden.getPath().startsWith(root.getPath()+File.separator))throw new IOException("A workspace, storage or private-data root cannot be deleted as a project: "+root);
    }
    private static String configHash(File root)throws IOException{
        File config=new File(root,"project.godot");
        if(!config.isFile()||!config.getCanonicalFile().equals(config.getAbsoluteFile()))throw new IOException("Select an actual project.godot folder, not a link or ordinary media directory.");
        return AiWorkspace.hash(AiWorkspace.read(config,1024*1024));
    }
    public Plan prepare(File selected)throws IOException{return locked(()->prepareLocked(selected));}
    private Plan prepareLocked(File selected)throws IOException{
        interrupted();File absolute=selected.getAbsoluteFile(),root=selected.getCanonicalFile();
        if(!absolute.equals(root))throw new IOException("Select the real project folder rather than a symbolic-link/alias path.");
        allowed(root);realDirectory(root);realDirectory(root.getParentFile());
        return new Plan(root,configHash(root));
    }
    private File record(String id)throws IOException{if(!id(id))throw new IOException("Invalid Trash entry ID.");return new File(journal,id+".json");}
    private void save(Entry e)throws IOException{
        File destination=record(e.id);
        if(exists(destination)){
            if(!destination.getAbsoluteFile().equals(destination.getCanonicalFile()))throw new IOException("Private Trash record is a symbolic link; update blocked.");
            Entry prior=null;
            try{prior=decode(e.id,destination);}catch(IOException damaged){
                // Never rotate a damaged current record over the only valid
                // previous copy recovered by load(). Preserve both instead.
                File kept=new File(journal,e.id+".damaged-"+UUID.randomUUID());
                if(!destination.renameTo(kept))throw new IOException("Cannot preserve the damaged current record. The valid previous journal and project files were kept.",damaged);
            }
            if(prior!=null&&(!prior.original.equals(e.original)||!prior.token.equals(e.token)))throw new IOException("Private Trash entry identity collision; existing record was not overwritten.");
        }
        try{JSONObject o=new JSONObject().put("schema",1).put("id",e.id).put("name",e.name).put("original",e.original.getPath()).put("config_sha256",e.configHash).put("token",e.token).put("deleted_at",e.deletedAt).put("phase",e.phase);ConversationStore.atomic(record(e.id),o.toString().getBytes(StandardCharsets.UTF_8));}
        catch(JSONException ex){throw new IOException("Cannot record the project Trash state.",ex);}
    }
    private Entry decode(String entryId,File file)throws IOException{
        if(!file.getAbsoluteFile().equals(file.getCanonicalFile()))throw new IOException("Private Trash journal symlinks are refused.");
        try{JSONObject o=new JSONObject(new String(AiWorkspace.read(file,16384),StandardCharsets.UTF_8));
            if(o.getInt("schema")!=1||!entryId.equals(o.getString("id"))||!o.getString("token").matches("[a-f0-9-]{36}:[a-f0-9-]{36}"))throw new IOException("Trash journal integrity check failed.");
            if(!o.getString("config_sha256").matches("[a-f0-9]{64}")||!Arrays.asList("prepared","trashed","restoring","restored","purging","purged").contains(o.getString("phase")))throw new IOException("Invalid Trash journal fingerprint/state.");
            File original=new File(o.getString("original"));if(original.getName().equals(".")||original.getName().equals("..")||!original.isAbsolute()||original.getParentFile()==null||!original.getParentFile().equals(original.getParentFile().getCanonicalFile()))throw new IOException("The original project parent changed; automatic Trash access is blocked.");allowed(original);
            return new Entry(entryId,o.getString("name"),original,o.getString("config_sha256"),o.getString("token"),o.getLong("deleted_at"),o.getString("phase"),"");
        }catch(JSONException ex){throw new IOException("Trash journal is damaged; existing files were not changed.",ex);}
    }
    private Entry load(String entryId)throws IOException{
        File current=record(entryId);try{return decode(entryId,current);}catch(IOException ex){File previous=new File(current.getPath()+".bak");try{return decode(entryId,previous);}catch(IOException missing){ex.addSuppressed(missing);throw ex;}}
    }
    private Set<String> records()throws IOException{
        File[] files=journal.listFiles();if(files==null)throw new IOException("Cannot read the private Trash journal.");Set<String> out=new LinkedHashSet<>();
        for(File f:files){String n=f.getName();if(n.endsWith(".json.bak"))n=n.substring(0,n.length()-4);if(n.endsWith(".json")){String key=n.substring(0,n.length()-5);if(id(key))out.add(key);}}
        return out;
    }
    /** Retire only completed private transaction metadata when the bounded
     * journal needs room. Never expire a live Trash payload or any project. */
    private void requireRoom()throws IOException{
        Set<String> keys=records();if(keys.size()<MAX_RECORDS)return;List<Entry> complete=new ArrayList<>();
        for(String key:keys){Entry e=load(key);if((e.phase.equals("restored")||e.phase.equals("purged"))&&!exists(e.payload))complete.add(e);}
        complete.sort((a,b)->Long.compare(a.deletedAt,b.deletedAt));
        for(Entry e:complete){File current=record(e.id),previous=new File(current.getPath()+".bak");
            for(File f:new File[]{current,previous})if(!f.getAbsoluteFile().equals(f.getCanonicalFile()))throw new IOException("Private Trash metadata path changed; no project was moved.");
            if(previous.exists()&&!previous.delete())continue;if(current.exists()&&!current.delete())continue;keys.remove(e.id);if(keys.size()<MAX_RECORDS)return;
        }
        throw new IOException("The bounded Trash journal is full. Restore or permanently delete a Trash project first; live Trash never expires automatically.");
    }
    private static void writeNew(File target,String text)throws IOException{
        if(!target.createNewFile())throw new IOException("A file already exists at a reserved Trash path: "+target);
        try(FileOutputStream out=new FileOutputStream(target)){out.write(text.getBytes(StandardCharsets.UTF_8));out.getFD().sync();}
    }
    private static String text(File file)throws IOException{return new String(AiWorkspace.read(file,16384),StandardCharsets.UTF_8);}
    private void bucket(File parent)throws IOException{
        realDirectory(parent);File bucket=new File(parent,BUCKET);boolean created=false;
        if(!exists(bucket)){if(!bucket.mkdir())throw new IOException("Cannot create recoverable Trash beside this project. No copy/delete fallback was attempted.");created=true;}
        realDirectory(bucket);File owner=new File(bucket,".owner");
        if(created)writeNew(owner,OWNER);
        if(!owner.isFile()||!owner.equals(owner.getCanonicalFile())||!text(owner).equals(OWNER))throw new IOException("An unrelated folder occupies the reserved BYG Trash path. It was not modified.");
        File noMedia=new File(bucket,".nomedia");
        if(!exists(noMedia))writeNew(noMedia,"");
        if(!noMedia.isFile()||!noMedia.equals(noMedia.getCanonicalFile()))throw new IOException("Cannot keep BYG Trash out of media scanning.");
    }
    private void validateSlot(Entry e,boolean requirePayload)throws IOException{
        allowed(e.original);realDirectory(e.original.getParentFile());File bucket=e.payload.getParentFile().getParentFile();realDirectory(bucket);
        File owner=new File(bucket,".owner");if(!owner.isFile()||!owner.equals(owner.getCanonicalFile())||!text(owner).equals(OWNER))throw new IOException("BYG Trash ownership marker is missing or changed.");
        File slot=e.payload.getParentFile();realDirectory(slot);File marker=new File(slot,".entry");
        if(!marker.isFile()||!marker.equals(marker.getCanonicalFile())||!text(marker).equals(e.token))throw new IOException("Trash entry identity changed; no files were deleted.");
        if(requirePayload)realDirectory(e.payload);
    }
    public Entry move(Plan plan,String displayName,Check check)throws IOException{return locked(()->moveLocked(plan,displayName,check));}
    private Entry moveLocked(Plan plan,String displayName,Check check)throws IOException{
        check.run();interrupted();Plan now=prepare(plan.original);
        if(!now.configHash.equals(plan.configHash))throw new IOException("Project settings changed after confirmation. Review the selected folder again.");
        requireRoom();
        bucket(plan.original.getParentFile());String id=UUID.randomUUID().toString();String token=UUID.randomUUID()+":"+UUID.randomUUID();
        Entry e=new Entry(id,displayName==null?plan.original.getName():displayName.substring(0,Math.min(200,displayName.length())),plan.original,plan.configHash,token,System.currentTimeMillis(),"prepared","");
        File slot=e.payload.getParentFile();if(!slot.mkdir())throw new IOException("Cannot reserve a new project Trash entry.");
        writeNew(new File(slot,".entry"),e.token);
        writeNew(new File(slot,"RESTORE.txt"),"BYG recoverable project Trash\nOriginal folder: "+e.original+"\nRestore from BYG Home / Workspace options / Project Trash. No automatic expiry.\nThe private app journal, not this text, authorizes app operations.\n");
        save(e);check.run();interrupted();validateSlot(e,false);
        if(!configHash(plan.original).equals(plan.configHash))throw new IOException("Project changed before moving. Original files were not moved by BYG.");
        if(exists(e.payload)||!renamer.move(plan.original,e.payload))throw new IOException("Cannot move this project to recoverable Trash. BYG did not delete its files or fall back to a partial copy.");
        e=e.phase("trashed","");try{save(e);}catch(IOException ex){e=e.phase("trashed","Project was moved. The prepared private journal was kept; the final metadata update failed.");}return e;
    }
    /** Recovery inspects real paths; prepared-after-rename crashes stay restorable. */
    public List<Entry> list()throws IOException{return locked(()->listLocked());}
    private List<Entry> listLocked()throws IOException{
        Set<String> records=records();
        if(records.size()>MAX_RECORDS)throw new IOException("Trash journal exceeds its bounded entry limit.");
        List<Entry> out=new ArrayList<>();
        for(String key:records){Entry e=load(key);
            if(e.phase.equals("purged")||e.phase.equals("restored"))continue;
            if(exists(e.payload)){validateSlot(e,true);String phase=e.phase.equals("purging")?"partially_deleted":"trashed";out.add(e.phase(phase,e.phase.equals("prepared")?"Recovered an interrupted move from actual Trash files.":""));}
        }
        out.sort((a,b)->Long.compare(b.deletedAt,a.deletedAt));return out;
    }
    public Entry restore(String id,Check check)throws IOException{return locked(()->restoreLocked(id,check));}
    private Entry restoreLocked(String id,Check check)throws IOException{
        check.run();interrupted();Entry e=load(id);validateSlot(e,true);
        if(e.phase.equals("purged")||e.phase.equals("restored"))throw new IOException("This Trash entry is no longer available.");
        if(exists(e.original))throw new IOException("The original folder path is occupied. Nothing was overwritten. Rename/move that folder before restoring this project.");
        if(!configHash(e.payload).equals(e.configHash))throw new IOException("Project configuration in Trash changed or was permanently removed. Inspect the actual Trash files before attempting manual recovery.");
        save(e.phase("restoring",""));check.run();
        if(exists(e.original)||!renamer.move(e.payload,e.original))throw new IOException("Restore could not finish. Files remain in Trash; no existing folder was overwritten.");
        e=e.phase("restored","");try{save(e);}catch(IOException ex){e=e.phase("restored","Project files were restored, but the final private journal update failed.");}return e;
    }
    private static final class Node {final File file;final int depth;final boolean visited;Node(File f,int d,boolean v){file=f;depth=d;visited=v;}}
    private static List<File> deletionOrder(File payload)throws IOException{
        realDirectory(payload);List<File> order=new ArrayList<>();ArrayDeque<Node> stack=new ArrayDeque<>();stack.push(new Node(payload,0,false));int entries=0;
        while(!stack.isEmpty()){interrupted();Node node=stack.pop();File f=node.file;
            if(node.visited){order.add(f);continue;}
            if(++entries>MAX_DELETE_ENTRIES||node.depth>MAX_DEPTH)throw new IOException("Trash tree exceeds safe deletion bounds. No files were permanently deleted by this attempt.");
            boolean link=!f.getAbsoluteFile().equals(f.getCanonicalFile());
            if(f.isDirectory()&&!link){File[] children=f.listFiles();if(children==null)throw new IOException("Cannot inspect every Trash file. No permanent deletion was started.");stack.push(new Node(f,node.depth,true));for(File child:children)stack.push(new Node(child,node.depth+1,false));}
            else order.add(f);
        }return order;
    }
    public Entry deleteForever(String id,Check check)throws IOException{return locked(()->deleteForeverLocked(id,check));}
    private Entry deleteForeverLocked(String id,Check check)throws IOException{
        check.run();interrupted();Entry e=load(id);if(e.phase.equals("restored")||e.phase.equals("purged"))throw new IOException("This Trash entry is already complete; no new folder is selected for deletion.");validateSlot(e,true);List<File> order=deletionOrder(e.payload);save(e.phase("purging",""));
        try{for(File file:order){check.run();interrupted();File parent=file.getParentFile();realDirectory(parent);
            String base=e.payload.getPath();if(!file.equals(e.payload)&&!file.getPath().startsWith(base+File.separator))throw new IOException("Permanent delete left the selected Trash boundary; stopped.");
            if(!file.delete()&&exists(file))throw new IOException("Permanent deletion stopped part-way at "+file+". Some files may already be gone; remaining files stay in Trash.");
        }}catch(IOException ex){throw new IOException("Permanent deletion stopped part-way. Some Trash files may already be gone; remaining files stay in Trash. "+ex.getMessage(),ex);}
        e=e.phase("purged","");try{save(e);}catch(IOException ex){e=e.phase("purged","Project files were permanently removed, but the final private journal update failed.");}return e;
    }
}
