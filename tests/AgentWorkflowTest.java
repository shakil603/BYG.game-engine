/* Custom-agent orchestration/crypto tests against controlled protocol fixtures, NOT AI inference. MIT. */
import com.shakil.byg.editor.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import javax.crypto.*;
import org.json.*;

public final class AgentWorkflowTest {
    static int checks;
    interface Task{void run()throws Exception;}
    static void ok(boolean v,String name){if(!v)throw new AssertionError(name);checks++;System.out.println("PASS "+name);}
    static void blocked(String name,Task task)throws Exception{try{task.run();}catch(Exception expected){checks++;System.out.println("PASS "+name);return;}throw new AssertionError("Expected refusal: "+name);}
    static AgentConfig cfg(String name)throws Exception{return new AgentConfig(AgentConfig.id(),AgentConfig.id(),name,"https://fixtures.invalid/v1","models/"+name,"Specialty: "+name,false,false);}
    static String response(JSONObject answer)throws Exception{return new JSONObject().put("choices",new JSONArray().put(new JSONObject().put("message",new JSONObject().put("content",answer.toString())).put("finish_reason","stop"))).toString();}
    static class Listener implements AgentRunner.Listener {
        final List<AgentRunner.Record> received=Collections.synchronizedList(new ArrayList<>());
        public void started(AgentConfig a,AiProtocol.Stage s,int i){}
        public void result(AgentRunner.Record r){received.add(r);}
    }
    static class Fixture implements AgentRunner.Transport {
        final String variant;final List<String> calls=Collections.synchronizedList(new ArrayList<>());final AtomicInteger active=new AtomicInteger(),peak=new AtomicInteger();boolean reviewerSawWorkers,reviewerWasLimited;
        Fixture(String variant){this.variant=variant;}
        public String call(AgentConfig a,String request)throws IOException{
            int n=active.incrementAndGet();peak.updateAndGet(old->Math.max(old,n));
            try{
                JSONObject body=new JSONObject(request);JSONObject input=new JSONObject(body.getJSONArray("messages").getJSONObject(1).getString("content"));String stage=input.getString("stage");JSONObject extra=input.getJSONObject("stage_data");calls.add(stage+":"+a.name);Thread.sleep(35);
                if(variant.equals("planner-fail")&&stage.equals("PLAN"))throw new IOException("Fixture planner failure");
                if(variant.equals("worker-fail")&&a.name.equals("WorkerA"))throw new IOException("Fixture worker failure");
                JSONObject answer=new JSONObject().put("summary",stage+" reply from "+a.name).put("files",new JSONArray()).put("notes","Protocol fixture; no real model or execution.");
                if(stage.equals("PLAN")){
                    JSONArray tasks=new JSONArray();JSONArray workers=extra.getJSONArray("team_workers");
                    for(int i=0;i<workers.length();i++){String id=workers.getJSONObject(i).getString("agent_id");if(variant.equals("unknown-id")&&i==0)id=AgentConfig.id();if(variant.equals("missing-task")&&i==0)continue;tasks.put(new JSONObject().put("agent_id",id).put("task","Assigned task for "+workers.getJSONObject(i).getString("name")));if(variant.equals("duplicate-id")&&i==0)tasks.put(new JSONObject().put("agent_id",id).put("task","duplicate"));}
                    answer.put("tasks",tasks);
                }else if(stage.equals("WORK")||stage.equals("BROADCAST")||stage.equals("INDIVIDUAL")){
                    if(stage.equals("WORK")&&!extra.optString("assignment").contains(a.name)&&!variant.equals("two"))throw new IOException("Worker did not receive its assigned task");
                    String path=variant.equals("conflict")?"scripts/shared.gd":"scripts/"+a.name+".gd";String content="extends Node\n# "+a.name+"\n";if(variant.equals("large"))content=String.join("",Collections.nCopies(25000,"x"));
                    answer.put("files",new JSONArray().put(new JSONObject().put("path",path).put("content",content)));
                }else if(stage.equals("REVIEW")){
                    reviewerSawWorkers=extra.getJSONArray("worker_reports").length()>0;reviewerWasLimited=extra.getString("coverage").equals("summary_only");
                    if(variant.equals("large"))answer.put("files",new JSONArray().put(new JSONObject().put("path","not-fully-reviewed.gd").put("content","extends Node")));
                }
                return response(answer);
            }catch(IOException e){throw e;}catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException("Fixture cancelled");}catch(Exception e){throw new IOException("Bad fixture request: "+e.getMessage());}finally{active.decrementAndGet();}
        }
        public void cancel(){}
    }
    public static void main(String[] args)throws Exception{
        AgentConfig planner=cfg("Planner"),a=cfg("WorkerA"),b=cfg("WorkerB"),reviewer=cfg("Reviewer");List<AgentConfig> team=Arrays.asList(planner,a,b,reviewer);AiContext.Snapshot context=AiContext.capture(null,false,Collections.emptyList());
        KeyGenerator gen=KeyGenerator.getInstance("AES");gen.init(256);javax.crypto.SecretKey key=gen.generateKey();String secret="dummy-private-agent-key",binding=a.id+"\n"+a.base;
        AgentCipher.Sealed s=AgentCipher.seal(secret,key,binding);ok(AgentCipher.open(s.iv,s.data,key,binding).equals(secret),"Real AES-GCM agent credential round-trip succeeds");
        blocked("Credential ciphertext cannot be moved to another agent",()->AgentCipher.open(s.iv,s.data,key,b.id+"\n"+a.base));
        blocked("Credential ciphertext cannot be moved to another server",()->AgentCipher.open(s.iv,s.data,key,a.id+"\nhttps://elsewhere.invalid/v1"));
        AgentCipher.Sealed next=AgentCipher.seal(secret,key,binding);ok(!Arrays.equals(s.iv,next.iv)&&!new String(s.data,StandardCharsets.ISO_8859_1).contains(secret),"Credentials use randomized IVs and are not stored as plaintext");
        ok(!a.json().toString().contains("cipher")&&!a.json().toString().contains("key"),"Public agent records contain no private API key material");
        ok(AiEndpoint.normalize("http://127.0.0.1:8000/v1",true).startsWith("http:"),"Opted-in numeric loopback model base is accepted");
        ok(AiEndpoint.normalize("http://192.168.1.4:8000/v1",true).startsWith("http:"),"Opted-in private LAN model base is accepted");
        blocked("Local opt-in rejects public cleartext addresses",()->AiEndpoint.normalize("http://8.8.8.8/v1",true));
        blocked("Local opt-in rejects public DNS names",()->AiEndpoint.normalize("http://model.example/v1",true));
        blocked("Local opt-in rejects non-private 172 ranges",()->AiEndpoint.normalize("http://172.32.0.1/v1",true));
        blocked("Agent private keys are forbidden on HTTP records",()->new AgentConfig(AgentConfig.id(),AgentConfig.id(),"local","http://10.0.0.2/v1","model","",true,true));
        ok(AiContext.selectedPaths("scripts/a.gd\nscripts/b.gd\n").size()==2,"UI context path parser splits actual LF lines correctly");
        ok(AiContext.selectedPaths("scripts/a.gd\r\n\r\nscripts/b.gd").size()==2,"UI context path parser handles CRLF and blank lines");
        blocked("Context path parser enforces eight selected files",()->AiContext.selectedPaths(String.join("\n",Collections.nCopies(9,"a.gd"))));
        blocked("Individual mode rejects multiple agents",()->AgentRunner.plan(AgentRunner.Mode.INDIVIDUAL,team,null,null));
        blocked("Team mode rejects only one agent",()->AgentRunner.plan(AgentRunner.Mode.TEAM,Arrays.asList(a),null,null));
        blocked("Duplicate selected agent IDs are rejected",()->AgentRunner.plan(AgentRunner.Mode.BROADCAST,Arrays.asList(a,a),null,null));
        AgentRunner.Plan two=AgentRunner.plan(AgentRunner.Mode.TEAM,Arrays.asList(planner,a),null,null);ok(two.planner.id.equals(two.reviewer.id)&&two.workers.size()==1&&two.calls==3,"Two-agent team reuses its planner for final review");
        Fixture broadcast=new Fixture("ok");Listener events=new Listener();AgentRunner.Outcome broadcastOut=new AgentRunner(broadcast).run(AgentRunner.plan(AgentRunner.Mode.BROADCAST,team,null,null),"Build a bounded game component",context,2,events);
        ok(broadcastOut.records.size()==4&&broadcast.calls.size()==4,"Broadcast makes one real code-path call per configured agent");
        ok(broadcast.peak.get()==2,"Broadcast requests really overlap while respecting the parallel limit");
        ok(broadcastOut.records.stream().allMatch(r->r.stage==AiProtocol.Stage.BROADCAST),"Broadcast does not pretend to be a collaborating team");
        Fixture fixture=new Fixture("ok");Listener teamEvents=new Listener();AgentRunner.Plan plan=AgentRunner.plan(AgentRunner.Mode.TEAM,team,null,null);AgentRunner.Outcome outcome=new AgentRunner(fixture).run(plan,"Build a bounded game component",context,2,teamEvents);
        ok(outcome.records.size()==4&&fixture.calls.get(0).startsWith("PLAN:")&&fixture.calls.get(3).startsWith("REVIEW:"),"Team executes planner before workers and reviewer after workers");
        ok(fixture.peak.get()==2&&fixture.reviewerSawWorkers,"Workers overlap and actual outputs are passed to the reviewer");
        ok(outcome.combined.size()==2&&!outcome.note.contains("summary-only"),"Non-conflicting complete worker proposals are combined without writing files");
        ok(outcome.records.get(1).request.contains("Assigned task for")&&outcome.records.get(2).request.contains("Assigned task for"),"Planner-specific assignments reach the intended worker requests");
        ok(!new JSONObject(outcome.records.get(3).request).getJSONArray("messages").getJSONObject(1).getString("content").contains("selected secret"),"Reviewer gets bounded team outputs, not hidden extra file reads");
        for(String variant:new String[]{"unknown-id","duplicate-id","missing-task"}){
            Fixture bad=new Fixture(variant);AgentRunner.Outcome stopped=new AgentRunner(bad).run(plan,"Task",context,2,new Listener());ok(bad.calls.size()==1&&stopped.combined.isEmpty(),"Unsafe planner assignment stops further calls: "+variant);
        }
        Fixture failedBroadcast=new Fixture("worker-fail");AgentRunner.Outcome mixed=new AgentRunner(failedBroadcast).run(AgentRunner.plan(AgentRunner.Mode.BROADCAST,team,null,null),"Task",context,2,new Listener());ok(mixed.records.size()==4&&mixed.note.contains("partial")&&mixed.note.contains("failed"),"Broadcast failures are explicitly reported, not labelled as all connected");
        Fixture failedPlanner=new Fixture("planner-fail");AgentRunner.Outcome fail=new AgentRunner(failedPlanner).run(plan,"Task",context,2,new Listener());ok(failedPlanner.calls.size()==1&&fail.note.contains("Planner failed"),"Planner connection failure prevents worker/reviewer dispatch");
        Fixture failedWorker=new Fixture("worker-fail");AgentRunner.Outcome partial=new AgentRunner(failedWorker).run(plan,"Task",context,2,new Listener());ok(partial.records.size()==4&&partial.note.contains("partial")&&failedWorker.reviewerSawWorkers,"Worker failures remain visible and reviewer receives partial status");
        Fixture conflict=new Fixture("conflict");AgentRunner.Outcome conflicts=new AgentRunner(conflict).run(plan,"Task",context,2,new Listener());ok(conflicts.combined.isEmpty()&&conflicts.note.contains("conflicting paths"),"Conflicting generated file versions never use last-writer-wins");
        Fixture large=new Fixture("large");AgentRunner.Outcome limited=new AgentRunner(large).run(plan,"Task",context,2,new Listener());ok(large.reviewerWasLimited&&limited.note.contains("summary-only"),"Oversized worker code is explicitly labelled summary-only for review");
        ok(limited.records.get(limited.records.size()-1).answer.files.isEmpty(),"Reviewer cannot apply invented corrections without complete code context");
        String nested=String.join("",Collections.nCopies(40,"["))+"0"+String.join("",Collections.nCopies(40,"]"));blocked("Deep JSON is bounded before recursive parsing",()->AiProtocol.redact(nested,""));
        String echoed=new JSONObject().put("choices",new JSONArray().put(new JSONObject().put("message",new JSONObject().put("content","Never forward "+secret)))).toString();ok(!AiProtocol.redact(echoed,secret).contains(secret),"Private key echoed in response content is removed before inter-agent sharing");
        CountDownLatch entered=new CountDownLatch(1),release=new CountDownLatch(1);AtomicBoolean transportCancelled=new AtomicBoolean();
        AgentRunner.Transport blocking=new AgentRunner.Transport(){public String call(AgentConfig cfg,String body)throws IOException{entered.countDown();try{release.await();}catch(InterruptedException e){throw new IOException("cancelled");}throw new IOException("cancelled");}public void cancel(){transportCancelled.set(true);release.countDown();}};
        AgentRunner runner=new AgentRunner(blocking);AtomicReference<AgentRunner.Outcome> cancelled=new AtomicReference<>();Thread run=new Thread(()->cancelled.set(runner.run(AgentRunnerPlan(a),"Task",context,1,new Listener())));run.start();if(!entered.await(3,TimeUnit.SECONDS))throw new AssertionError("No worker started");runner.cancel();run.join(3000);ok(!run.isAlive()&&transportCancelled.get()&&cancelled.get().cancelled,"Cancel interrupts pending workflow and transport without file operations");
        JSONObject deepContent=new JSONObject().put("choices",new JSONArray().put(new JSONObject().put("message",new JSONObject().put("content","{\"summary\":\"x\",\"files\":[],\"notes\":"+nested+"}"))));
        blocked("Nested model-content JSON is bounded as well as outer response JSON",()->AiProtocol.parse(deepContent.toString(),AiProtocol.Stage.WORK));
        byte[] altered=s.data.clone();altered[altered.length-1]^=1;blocked("Credential ciphertext tampering fails GCM authentication",()->AgentCipher.open(s.iv,altered,key,binding));
        System.out.println("AGENT_WORKFLOW_CHECKS "+checks);
    }
    static AgentRunner.Plan AgentRunnerPlan(AgentConfig a){try{return AgentRunner.plan(AgentRunner.Mode.INDIVIDUAL,Arrays.asList(a),null,null);}catch(IOException e){throw new RuntimeException(e);}}
}
