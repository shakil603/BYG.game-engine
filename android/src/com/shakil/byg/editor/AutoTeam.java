/* BYG all-configured-model collaboration. MIT. Finite fan-out then a real lead synthesis call. */
package com.shakil.byg.editor;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.*;

public final class AutoTeam {
    public interface Transport{String call(AgentConfig agent,String body)throws IOException;void cancel();}
    public interface Listener{void started(AgentConfig agent,String stage);void record(Record record)throws IOException;}
    public static final class Record {
        public final AgentConfig agent;public final String stage,error;public final AutoAgentProtocol.Answer answer;public final long millis;
        Record(AgentConfig a,String stage,AutoAgentProtocol.Answer answer,String error,long millis){agent=a;this.stage=stage;this.answer=answer;this.error=error;this.millis=millis;}
        public boolean success(){return answer!=null;}
        public String display(){return agent.name+" / "+agent.model+" / "+stage+" / "+(success()?"received":"failed")+" / "+String.format(Locale.ROOT,"%.2f s",millis/1000.0)+"\n"+(success()?answer.project.answer.display():error);}
    }
    public static final class Outcome {
        public final AutoAgentProtocol.Answer answer;public final List<Record> records;
        Outcome(AutoAgentProtocol.Answer answer,List<Record> records){this.answer=answer;this.records=Collections.unmodifiableList(new ArrayList<>(records));}
    }
    private final Transport transport;private final AtomicBoolean cancelled=new AtomicBoolean();private volatile ExecutorService pool;private volatile Thread coordinator;
    public AutoTeam(Transport t){transport=t;}
    public void cancel(){cancelled.set(true);transport.cancel();ExecutorService p=pool;if(p!=null)p.shutdownNow();Thread c=coordinator;if(c!=null&&c!=Thread.currentThread())c.interrupt();}
    public void check()throws IOException{if(cancelled.get()||Thread.currentThread().isInterrupted())throw new IOException("Agent task stopped. Completed calls/writes remain recorded; no completion was invented.");}
    private Record call(AgentConfig agent,String stage,List<ChatProtocol.Turn> history,String goal,String memory,AiContext.Snapshot snapshot,boolean existing,List<String> providers,JSONObject peers,Listener listener)throws IOException {
        check();long start=System.nanoTime();AutoAgentProtocol.Answer answer=null;String failure="";
        try{String body=AutoAgentProtocol.request(agent,history,goal,memory,snapshot,existing,providers,peers);listener.started(agent,stage);String raw=transport.call(agent,body);check();answer=AutoAgentProtocol.parse(raw);}catch(IOException e){failure=ChatProtocol.error(e);}
        Record r=new Record(agent,stage,answer,failure,(System.nanoTime()-start)/1000000);listener.record(r);return r;
    }
    public Outcome run(List<AgentConfig> members,AgentConfig lead,List<ChatProtocol.Turn> history,String goal,String memory,AiContext.Snapshot snapshot,boolean existing,List<String> providers,Listener listener)throws IOException {
        if(members==null||members.isEmpty()||members.size()>AgentConfig.MAX_AGENTS)throw new IOException("Configure 1 to 20 real model/API agents first.");
        Set<String> ids=new HashSet<>();boolean hasLead=false;for(AgentConfig a:members){if(!ids.add(a.id))throw new IOException("Duplicate configured agent.");if(a.fingerprint().equals(lead.fingerprint()))hasLead=true;}if(!hasLead)throw new IOException("The selected lead is not in the approved model roster.");
        coordinator=Thread.currentThread();List<Record> records=new ArrayList<>();pool=Executors.newFixedThreadPool(Math.min(3,members.size()));
        try {
            CompletionService<Record> completion=new ExecutorCompletionService<>(pool);
            for(AgentConfig agent:members)completion.submit(()->call(agent,members.size()==1?"Final":"Team advice",history,goal,memory,snapshot,existing,providers,null,listener));
            for(int i=0;i<members.size();i++){check();try{records.add(completion.take().get());}catch(ExecutionException e){Throwable cause=e.getCause();throw new IOException(cause instanceof IOException?cause.getMessage():"A team result could not be safely saved. No automatic actions followed.");}}
            check();Collections.sort(records,Comparator.comparing(r->r.agent.id));int successes=0;for(Record r:records)if(r.success())successes++;
            if(successes==0)throw new IOException("All model requests failed. Real per-model errors are saved; no project action was taken.");
            Record finalRecord;
            if(members.size()==1)finalRecord=records.get(0);
            else {finalRecord=call(lead,"Lead synthesis",history,goal,memory,snapshot,existing,providers,AutoAgentProtocol.peerData(records),listener);records.add(finalRecord);}
            check();if(!finalRecord.success())throw new IOException("Lead synthesis failed. Peer replies remain saved, but no automatic file/asset action was accepted.");return new Outcome(finalRecord.answer,records);
        }catch(InterruptedException e){cancelled.set(true);Thread.currentThread().interrupt();throw new IOException("Agent task stopped. Some services may already have processed requests; completed replies remain saved.");}
        finally{pool.shutdownNow();transport.cancel();coordinator=null;}
    }
}
