/* BYG automatic text writer. MIT. Fresh action ID, durable phase journal, guarded backup/undo. */
package com.shakil.byg.editor;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

public final class AgentActions {
    private AgentActions(){}
    public interface Check{void run()throws IOException;}
    public static final class Applied {
        public final File project;public final AiWorkspace.Batch batch;public final int files;public final boolean created;
        Applied(File project,AiWorkspace.Batch batch,int files,boolean created){this.project=project;this.batch=batch;this.files=files;this.created=created;}
        public String describe(){return (created?"Created BYG project: ":"Updated selected BYG project: ")+project+"\nSaved "+files+" text file(s). "+(batch==null?"No replacement batch was needed.":"Private undo batch: "+batch.id())+"\nNo script, game, shell, test or export was run.";}
    }
    private static void journal(File file,JSONObject state)throws IOException {ConversationStore.atomic(file,state.toString().getBytes(StandardCharsets.UTF_8));}
    public static Applied apply(String actionId,ProjectTask.Result result,AiContext.Snapshot snapshot,AiWorkspace target,File workspace,String icon,File backupStore,File journals,Check check)throws IOException {
        if(!actionId.matches("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}"))throw new IOException("Missing/invalid fresh automatic action ID.");
        check.run();if(!result.answer.structured)throw new IOException("Unstructured/truncated replies are read-only, never automatically applied.");
        if(target!=null&&result.project!=null)throw new IOException("The selected existing project cannot be silently replaced by a new project proposal.");
        if(target==null&&result.project==null)throw new IOException("Choose a project or request a new BYG project before file/asset changes.");
        if(!journals.isDirectory()&&!journals.mkdirs())throw new IOException("Cannot open the private agent action journal.");
        File entry=new File(journals,actionId+".json");if(entry.exists()||new File(entry.getPath()+".bak").exists())throw new IOException("This automatic action already has a journal. It will not be replayed; inspect History/undo before retrying.");
        AiWorkspace.Draft draft=target!=null&&!result.answer.files.isEmpty()?target.prepare(result.answer.files,snapshot.hashes):null;
        JSONObject state=new JSONObject();
        try {
            state.put("schema",1).put("id",actionId).put("phase","started").put("time",System.currentTimeMillis()).put("target",target==null?"new BYG project in "+workspace.getAbsolutePath():target.root.getPath()).put("files",result.answer.files.size());journal(entry,state);check.run();
            File project;AiWorkspace.Batch batch;
            if(target==null){ProjectTask.Created created=ProjectTask.applyNew(workspace,result.project,result.answer.files,icon,backupStore);project=created.root;batch=created.batch;}
            else{project=target.root;batch=draft==null?null:target.apply(draft,backupStore);}
            state.put("phase","files_saved").put("project",project.getPath()).put("undo",batch==null?"":batch.id());journal(entry,state);
            // No replay if a later registry/history commit fails. The phase above
            // records filesystem reality separately from those metadata commits.
            return new Applied(project,batch,result.answer.files.size(),target==null);
        }catch(JSONException e){throw new IOException("Could not encode the automatic action journal. Inspect project files; no retry was performed.");}
        catch(IOException e){try{state.put("failure",e.getMessage()).put("phase",state.optString("phase").equals("files_saved")?"files_saved_metadata_incomplete":"interrupted_inspect_before_retry");journal(entry,state);}catch(Exception ignored){}throw e;}
    }
    public static void completed(File journals,String actionId)throws IOException {
        File file=new File(journals,actionId+".json");try{JSONObject state=new JSONObject(AiContext.text(AiWorkspace.read(file,16384)));if(!state.optString("phase").equals("files_saved"))throw new IOException("Automatic action phase is not eligible to complete.");state.put("phase","recorded");journal(file,state);}catch(JSONException e){throw new IOException("Automatic action metadata was not completed. The saved-file journal was kept.");}
    }
}
