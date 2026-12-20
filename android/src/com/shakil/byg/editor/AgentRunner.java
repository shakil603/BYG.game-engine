/* Original BYG bounded individual/broadcast/staged team runner. MIT.
 * This coordinates text API calls only; it never applies files or executes code. */
package com.shakil.byg.editor;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.*;

public final class AgentRunner {
    public enum Mode { INDIVIDUAL, BROADCAST, TEAM, TEST }
    public interface Transport {String call(AgentConfig agent,String request)throws IOException;void cancel();}
    public interface Listener {void started(AgentConfig agent,AiProtocol.Stage stage,int index);void result(Record record);}
    public static final class Plan {
        public final Mode mode;public final List<AgentConfig> members,workers;public final AgentConfig planner,reviewer;public final int calls;
        private Plan(Mode m,List<AgentConfig> agents,List<AgentConfig> workers,AgentConfig p,AgentConfig r){mode=m;members=Collections.unmodifiableList(new ArrayList<>(agents));this.workers=Collections.unmodifiableList(workers);planner=p;reviewer=r;calls=m==Mode.TEAM?workers.size()+2:agents.size();}
        public String describe(){StringBuilder s=new StringBuilder("Mode: "+mode+"\nPlanned API calls: "+calls+"\n");if(mode==Mode.TEAM){s.append("Planner: ").append(planner.name).append("\nWorkers: ");for(AgentConfig a:workers)s.append(a.name).append("; ");s.append("\nReviewer: ").append(reviewer.name).append("\n");}for(AgentConfig a:members)s.append("\n").append(a.name).append(" / ").append(a.model).append("\n").append(a.base).append("\nProtocol: ").append(a.protocol).append("\nSpecialty/instructions: ").append(a.instructions.isEmpty()?"General assistance":a.instructions).append(a.base.startsWith("http:")?"  [UNENCRYPTED LOCAL HTTP]":"").append('\n');return s.toString();}
    }
    public static Plan plan(Mode mode,List<AgentConfig> agents,String plannerId,String reviewerId)throws IOException{
        if(agents==null||agents.isEmpty()||agents.size()>AgentConfig.MAX_AGENTS)throw new IOException("Choose 1 to 20 configured agents.");
        Set<String> ids=new HashSet<>();for(AgentConfig a:agents)if(!ids.add(a.id))throw new IOException("The same agent cannot appear twice in a run.");
        if((mode==Mode.INDIVIDUAL||mode==Mode.TEST)&&agents.size()!=1)throw new IOException("Individual/Connect mode uses one agent.");
        if(mode!=Mode.TEAM)return new Plan(mode,agents,new ArrayList<>(),null,null);
        if(agents.size()<2)throw new IOException("Team workflow needs at least two agents. Use Individual mode for one agent.");
        AgentConfig p=agents.get(0),r=agents.size()==2?p:agents.get(agents.size()-1);
        for(AgentConfig a:agents){if(a.id.equals(plannerId))p=a;if(a.id.equals(reviewerId))r=a;}
        List<AgentConfig> workers=new ArrayList<>();for(AgentConfig a:agents)if(!a.id.equals(p.id)&&!a.id.equals(r.id))workers.add(a);
        if(workers.isEmpty())throw new IOException("Choose planner/reviewer settings that leave at least one worker. For two agents, use the planner again as reviewer.");
        return new Plan(mode,agents,workers,p,r);
    }
    public static final class Record {
        public final AgentConfig agent;public final AiProtocol.Stage stage;public final int index;public final String request,error;public final AiProtocol.Answer answer;public final long millis;
        Record(AgentConfig a,AiProtocol.Stage s,int i,String request,AiProtocol.Answer answer,String error,long ms){agent=a;stage=s;index=i;this.request=request;this.answer=answer;this.error=error;millis=ms;}
        public boolean success(){return answer!=null;}
        public String title(){return agent.name+" / "+stage+" / "+(success()?"received":"failed")+" / "+String.format(Locale.ROOT,"%.2f s",millis/1000.0);}
    }
    public static final class Outcome {
        public final List<Record> records;public final List<AiWorkspace.Proposal> combined;public final String note;public final boolean cancelled;
        Outcome(List<Record> records,List<AiWorkspace.Proposal> combined,String note,boolean cancelled){List<Record> ordered=new ArrayList<>(records);Collections.sort(ordered,Comparator.comparingInt(r->r.index));this.records=Collections.unmodifiableList(ordered);this.combined=Collections.unmodifiableList(combined);this.note=note;this.cancelled=cancelled;}
    }
    public static final class Merge {
        public final List<AiWorkspace.Proposal> files;public final List<String> conflicts;
        Merge(List<AiWorkspace.Proposal> f,List<String> c){files=f;conflicts=c;}
    }
    public static Merge merge(List<Record> records){
        Map<String,AiWorkspace.Proposal> files=new LinkedHashMap<>();Set<String> conflict=new LinkedHashSet<>();
        for(Record r:records)if(r.answer!=null)for(AiWorkspace.Proposal p:r.answer.files){String key=p.path.toLowerCase(Locale.ROOT);AiWorkspace.Proposal old=files.get(key);if(old==null)files.put(key,p);else if(!old.content.equals(p.content))conflict.add(key);}
        List<AiWorkspace.Proposal> out=new ArrayList<>();for(Map.Entry<String,AiWorkspace.Proposal> e:files.entrySet())if(!conflict.contains(e.getKey()))out.add(e.getValue());return new Merge(out,new ArrayList<>(conflict));
    }
    private final Transport transport;private final AtomicBoolean cancelled=new AtomicBoolean();private volatile ExecutorService pool;private volatile Thread coordinator;
    public AgentRunner(Transport transport){this.transport=transport;}
    public void cancel(){cancelled.set(true);transport.cancel();ExecutorService p=pool;if(p!=null)p.shutdownNow();Thread t=coordinator;if(t!=null&&t!=Thread.currentThread())t.interrupt();}
    private void check()throws IOException{if(cancelled.get()||Thread.currentThread().isInterrupted())throw new IOException("Run cancelled.");}
    private Record call(AgentConfig a,AiProtocol.Stage stage,int index,String prompt,AiContext.Snapshot context,JSONObject extra,Listener listener){
        long start=System.nanoTime();String body="";AiProtocol.Answer answer=null;String error="";
        try{check();body=AiProtocol.request(a,stage,prompt,context,extra);check();listener.started(a,stage,index);String raw=transport.call(a,body);check();answer=AiProtocol.parse(raw,stage);if(stage==AiProtocol.Stage.REVIEW&&extra!=null&&!extra.optString("coverage").equals("complete")&&!answer.files.isEmpty())answer=new AiProtocol.Answer(answer.summary,answer.notes+"\nReviewer file proposals were disabled: complete code was not provided.",answer.raw,new ArrayList<>(),new ArrayList<>(),answer.structured);}catch(Exception e){error=e instanceof IOException?e.getMessage():"Agent request failed.";}
        Record r=new Record(a,stage,index,body,answer,error,(System.nanoTime()-start)/1000000);listener.result(r);return r;
    }
    private List<Record> parallel(List<AgentConfig> agents,AiProtocol.Stage stage,int offset,String prompt,AiContext.Snapshot context,Map<String,JSONObject> extra,Listener listener)throws IOException,InterruptedException{
        CompletionService<Record> completion=new ExecutorCompletionService<>(pool);int i=0;
        for(AgentConfig a:agents){final int index=offset+i++;JSONObject data=extra.get(a.id);completion.submit(()->call(a,stage,index,prompt,context,data,listener));}
        List<Record> out=new ArrayList<>();for(i=0;i<agents.size();i++){check();try{out.add(completion.take().get());}catch(ExecutionException e){throw new IOException("Agent worker failed.");}}return out;
    }
    public String initialRequest(Plan plan,String prompt,AiContext.Snapshot context)throws IOException{
        if(plan.mode==Mode.TEAM)return AiProtocol.request(plan.planner,AiProtocol.Stage.PLAN,prompt,context,planData(plan));
        return AiProtocol.request(plan.members.get(0),plan.mode==Mode.TEST?AiProtocol.Stage.TEST:(plan.mode==Mode.BROADCAST?AiProtocol.Stage.BROADCAST:AiProtocol.Stage.INDIVIDUAL),prompt,context,new JSONObject());
    }
    private static JSONObject planData(Plan p)throws IOException{
        try{JSONArray team=new JSONArray();for(AgentConfig a:p.workers)team.put(new JSONObject().put("agent_id",a.id).put("name",a.name).put("instructions",a.instructions));return new JSONObject().put("team_workers",team).put("reviewer_name",p.reviewer.name);}catch(JSONException e){throw new IOException("Could not prepare the team plan.");}
    }
    private static String trim(String s,int n){return s.length()<=n?s:s.substring(0,n)+"\n[truncated for review budget]";}
    private static JSONObject reviewData(Record planner,List<Record> workers,Merge merge)throws IOException{
        try{
            int total=0;for(AiWorkspace.Proposal p:merge.files)total+=p.content.getBytes(StandardCharsets.UTF_8).length;
            boolean full=merge.conflicts.isEmpty()&&total<=24576;JSONObject data=new JSONObject();JSONArray reports=new JSONArray();
            for(Record r:workers)reports.put(new JSONObject().put("agent_id",r.agent.id).put("name",r.agent.name).put("status",r.success()?"received":"failed").put("summary",r.success()?trim(r.answer.summary,1000):r.error).put("notes",r.success()?trim(r.answer.notes,500):""));
            data.put("planner_summary",trim(planner.answer.summary,2000));data.put("worker_reports",reports);data.put("conflicting_paths",new JSONArray(merge.conflicts));
            JSONArray files=new JSONArray();for(AiWorkspace.Proposal p:merge.files){JSONObject f=new JSONObject().put("path",p.path);if(full)f.put("content",p.content);files.put(f);}data.put("worker_files",files);
            if(data.toString().getBytes(StandardCharsets.UTF_8).length>49152){full=false;files=new JSONArray();for(AiWorkspace.Proposal p:merge.files)files.put(new JSONObject().put("path",p.path));data.put("worker_files",files);}
            data.put("coverage",full?"complete":"summary_only");data.put("warning",full?"No code was executed. Human full-file review is still required.":"Complete code or conflicts exceed the review budget. Do not claim complete verification; return files as [].");return data;
        }catch(JSONException e){throw new IOException("Could not encode team review context.");}
    }
    public Outcome run(Plan plan,String prompt,AiContext.Snapshot context,int concurrency,Listener listener){
        List<Record> records=new ArrayList<>();List<AiWorkspace.Proposal> combined=new ArrayList<>();String note="";coordinator=Thread.currentThread();
        try{
            check();if(concurrency<1||concurrency>4)throw new IOException("Parallel request limit must be 1 to 4.");pool=Executors.newFixedThreadPool(concurrency);
            if(plan.mode!=Mode.TEAM){
                AiProtocol.Stage stage=plan.mode==Mode.TEST?AiProtocol.Stage.TEST:(plan.mode==Mode.BROADCAST?AiProtocol.Stage.BROADCAST:AiProtocol.Stage.INDIVIDUAL);
                records.addAll(parallel(plan.members,stage,0,prompt,context,new HashMap<>(),listener));
                Merge m=merge(records);if(m.conflicts.isEmpty())combined.addAll(m.files);note=plan.mode==Mode.BROADCAST?"Broadcast run finished: replies are independent; agents did not receive each other's output.":"Individual call finished.";
                int failures=0;for(Record r:records)if(!r.success())failures++;
                if(failures>0)note+=" "+failures+" agent call(s) failed; results are partial, not successful connections.";
                if(plan.mode==Mode.TEST)note=failures==0?"Connection test received a compatible response. This is a measured last-test result, not permanent availability or model quality.":"Connection test failed. No successful connection was recorded.";
                if(!m.conflicts.isEmpty())note+=" Combined apply blocked by conflicting paths: "+m.conflicts+". Review individual results instead.";
            }else{
                Record planner=call(plan.planner,AiProtocol.Stage.PLAN,0,prompt,context,planData(plan),listener);records.add(planner);check();if(!planner.success())throw new IOException("Planner failed; no worker/reviewer requests were sent.");if(planner.answer.notes.contains("Response truncated"))throw new IOException("Planner reply was truncated. No worker requests were sent; ask for a smaller task.");
                Set<String> allowed=new HashSet<>();for(AgentConfig a:plan.workers)allowed.add(a.id);Map<String,String> assignments=new HashMap<>();for(AiProtocol.Task t:planner.answer.tasks){if(!allowed.contains(t.agentId)||assignments.put(t.agentId,t.text)!=null)throw new IOException("Planner used an unknown/duplicate worker ID. No worker requests were sent.");}
                if(!planner.answer.tasks.isEmpty()&&assignments.size()!=plan.workers.size())throw new IOException("Planner did not assign every worker. No worker requests were sent.");
                Map<String,JSONObject> data=new HashMap<>();for(AgentConfig a:plan.workers)data.put(a.id,new JSONObject().put("assignment",assignments.containsKey(a.id)?assignments.get(a.id):"Contribute your specialty to the human goal using the planner guidance.").put("planner_guidance",trim(planner.answer.summary,8000)).put("structured_assignment",assignments.containsKey(a.id)));
                List<Record> workers=parallel(plan.workers,AiProtocol.Stage.WORK,1,prompt,context,data,listener);records.addAll(workers);check();Merge m=merge(workers);JSONObject review=reviewData(planner,workers,m);
                // Reviewer sees bounded team output, not another automatic copy
                // of every original selected source file.
                AiContext.Snapshot publicContext=AiContext.capture(null,false,Collections.emptyList());Record reviewer=call(plan.reviewer,AiProtocol.Stage.REVIEW,plan.workers.size()+1,prompt,publicContext,review,listener);records.add(reviewer);check();
                boolean full=review.optString("coverage").equals("complete");
                if(m.conflicts.isEmpty()){
                    if(reviewer.success()&&full&&!reviewer.answer.files.isEmpty())combined.addAll(reviewer.answer.files);else combined.addAll(m.files);
                }
                note="Team workflow finished: planner -> workers -> reviewer. "+(full?"Reviewer received complete merged code within the review budget.":"Reviewer received summary-only context; this is NOT complete code verification.");
                if(assignments.isEmpty())note+=" Planner gave prose only, so workers received the shared plan and their own specialty instead of explicit assignments.";
                int failures=0;for(Record r:workers)if(!r.success())failures++;if(failures>0)note+=" "+failures+" worker(s) failed; results are partial.";
                if(!reviewer.success())note+=" Reviewer failed; worker proposals are not reviewer-approved.";
                if(!full&&reviewer.success()&&!reviewer.answer.files.isEmpty())note+=" Reviewer file proposals are not eligible for combined apply because full context was missing.";
                if(!m.conflicts.isEmpty())note+=" Combined apply blocked by conflicting paths: "+m.conflicts+". No last-writer-wins merge was performed.";
            }
            if(combined.size()>AiWorkspace.MAX_FILES){combined.clear();note+=" Combined file count exceeds 6. Review each agent's smaller change set separately.";}
            int bytes=0;for(AiWorkspace.Proposal p:combined)bytes+=p.content.getBytes(StandardCharsets.UTF_8).length;if(bytes>AiWorkspace.MAX_TOTAL_BYTES){combined.clear();note+=" Combined proposals exceed 256 KiB. Use smaller individual batches.";}
        }catch(InterruptedException e){cancelled.set(true);note="Run cancelled. Completed replies remain visible; some servers may already have processed requests.";Thread.currentThread().interrupt();}
        catch(Exception e){note=e instanceof IOException?e.getMessage():"Workflow could not complete.";if(cancelled.get())note="Run cancelled. No project files were changed by this runner.";}
        finally{ExecutorService p=pool;if(p!=null)p.shutdownNow();coordinator=null;}
        return new Outcome(records,combined,note,cancelled.get());
    }
}
