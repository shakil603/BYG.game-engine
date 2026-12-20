/* BYG bounded free-asset actions under master consent. MIT. No arbitrary URL tools/purchases. */
package com.shakil.byg.editor;
import java.io.*;
import java.util.*;

public final class AssetAutomation {
    public interface Check{void run()throws IOException;}
    public interface Recorder{void record(String event)throws IOException;}
    private AssetAutomation(){}
    public static void run(List<AutoAgentProtocol.AssetIntent> intents,File project,File cache,AssetService service,Check check,Recorder recorder)throws IOException {
        if(intents.size()>2)throw new IOException("At most 2 automatic asset imports per task.");
        for(AutoAgentProtocol.AssetIntent intent:intents) {
            check.run();service.check();if(project==null){recorder.record("Asset search/import not performed: no selected or newly created project. Choose/request a BYG project first.");continue;}
            if(!intent.provider.equals("any")&&!service.providers().contains(intent.provider)){recorder.record("Asset provider not configured: "+intent.provider+". No unsupported platform request was invented.");continue;}
            recorder.record("Starting actual free-asset search: "+intent.query+" / "+service.label(intent.provider)+". Import not yet completed.");
            AssetService.Search found=service.search(intent.provider,intent.query);List<String> failures=new ArrayList<>();boolean imported=false;int attempts=0;
            for(AssetRecord candidate:found.assets) {
                if(++attempts>3)break;check.run();service.check();File existing=new File(new File(new File(project,"assets"),candidate.provider),candidate.uid);
                if(existing.exists()){failures.add(candidate.name+": already present; existing folder was not overwritten.");continue;}
                File archive=null,committed=null;AssetImporter.Prepared prepared=null;
                try {
                    AssetPlan plan=service.prepare(candidate);check.run();archive=service.download(plan,cache,(done,total)->{});check.run();prepared=AssetImporter.prepare(archive,plan.format.equals("glb"),cache,plan.asset,()->{check.run();service.check();});check.run();
                    File scene=AssetImporter.importTo(project,prepared,()->{check.run();service.check();});committed=scene;
                    // Record filesystem reality before considering a second asset.
                    recorder.record("Imported actual "+candidate.providerLabel+" asset: "+scene.getPath()+"\n"+candidate.credit()+"No scene placement, script, game, test or export was run. Asset imports are new folders; text-file undo does not delete these imported folders.");imported=true;break;
                }catch(IOException e){if(committed!=null)throw new IOException("Asset files imported at "+committed+", but task recording failed: "+e.getMessage());check.run();service.check();failures.add(candidate.name+": "+e.getMessage());}
                finally{if(archive!=null)archive.delete();if(prepared!=null)AssetImporter.remove(prepared.folder);}
            }
            if(!imported){StringBuilder message=new StringBuilder("No asset import completed for: "+intent.query+"\n"+found.note);for(String failure:failures)message.append("\n").append(failure);message.append("\nManual choice needed: try another free asset search, or supply an appropriately licensed asset yourself? Paid/unknown-licence assets were not imported; BYG has no purchase or licence-override tool.");recorder.record(message.toString());}
        }
    }
}
