/* Original BYG custom-agent workspace. MIT. Native Android; no fixed eight roles.
 * Explicit request approval, bounded parallel calls and human-reviewed file changes. */
package com.shakil.byg.editor;
import android.app.*;
import android.content.*;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public final class BygAssistantActivity extends Activity {
    public static final String PROJECT_EXTRA="byg_ai_project";
    private static final int BG=Color.rgb(8,8,8),PANEL=Color.rgb(20,20,20),LINE=Color.rgb(47,47,47),WHITE=Color.rgb(243,243,241),MUTED=Color.rgb(151,151,151);
    private final ExecutorService control=Executors.newSingleThreadExecutor();
    private final Map<String,Boolean> selection=new HashMap<>();
    private final Map<String,String> connectionStatus=new HashMap<>();
    private final List<View> controls=new ArrayList<>();
    private List<AgentConfig> agents=new ArrayList<>();
    private AiWorkspace workspace,runWorkspace;
    private AiContext.Snapshot runContext;
    private AgentRunner current;
    private AiClient discovery;private ApiSetupDialog apiSetup;
    private boolean busy;
    private String backupId="",conversationId="",runUserId="";private ConversationStore archive;
    private LinearLayout agentViews,results;
    private TextView status,projectLabel,modeHelp;
    private EditText prompt,sharedFiles;
    private CheckBox manifest;
    private Spinner mode,parallel;
    private Button addAgent,runSelected,runAll,cancel,choose,undo;

    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);requestWindowFeature(Window.FEATURE_NO_TITLE);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        String path=getIntent().getStringExtra(PROJECT_EXTRA);if(path!=null&&!path.isEmpty())try{workspace=new AiWorkspace(new File(path));}catch(IOException ignored){}
        render();reloadAgents();loadUndo();
        try{archive=new ConversationStore(new File(getFilesDir(),"byg-conversations-v1"));String provided=getIntent().getStringExtra(BygChatActivity.CONVERSATION_EXTRA);if(provided!=null){ConversationStore.Conversation c=archive.get(provided);if(c.project.equals(workspace==null?"":workspace.root.getPath()))conversationId=c.id;}if(conversationId.isEmpty())conversationId=archive.create(workspace==null?"":workspace.root.getPath(),"").id;}catch(IOException e){status.setText("Conversation archive unavailable: "+e.getMessage());}
        String pending=getIntent().getStringExtra("byg_task_prompt");if(pending!=null)prompt.setText(pending);

    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private GradientDrawable bg(int color){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(9));d.setStroke(dp(1),LINE);return d;}
    private LinearLayout column(){LinearLayout v=new LinearLayout(this);v.setOrientation(LinearLayout.VERTICAL);return v;}
    private LinearLayout row(){LinearLayout v=new LinearLayout(this);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    private TextView label(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setTypeface(Typeface.create("sans-serif",Typeface.NORMAL));t.setLineSpacing(dp(3),1);return t;}
    private EditText edit(String hint,boolean multi){EditText e=new EditText(this);e.setTextColor(WHITE);e.setHintTextColor(MUTED);e.setHint(hint);e.setTextSize(13);e.setBackground(bg(PANEL));e.setPadding(dp(12),dp(9),dp(12),dp(9));e.setSingleLine(!multi);e.setSaveEnabled(false);if(multi){e.setMinLines(2);e.setMaxLines(5);e.setGravity(Gravity.TOP);e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);}return e;}
    private Button button(String name,Runnable run){Button b=new Button(this);b.setText(name);b.setAllCaps(false);b.setTextSize(12);b.setTextColor(WHITE);b.setBackground(bg(PANEL));b.setMinHeight(dp(44));b.setPadding(dp(9),0,dp(9),0);b.setOnClickListener(v->run.run());return b;}
    private void add(LinearLayout p,View v){p.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    private void gap(LinearLayout p,int n){p.addView(new View(this),new LinearLayout.LayoutParams(1,dp(n)));}
    private void pair(LinearLayout p,Button a,Button b){LinearLayout r=row();LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,dp(44),1);left.rightMargin=dp(7);r.addView(a,left);r.addView(b,new LinearLayout.LayoutParams(0,dp(44),1));add(p,r);}
    private Spinner spinner(String[] values){Spinner s=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,values){
        @Override public View getView(int p,View v,ViewGroup g){TextView t=(TextView)super.getView(p,v,g);t.setTextColor(WHITE);t.setTextSize(13);return t;}
        @Override public View getDropDownView(int p,View v,ViewGroup g){TextView t=(TextView)super.getDropDownView(p,v,g);t.setTextColor(WHITE);t.setBackgroundColor(PANEL);t.setPadding(dp(14),dp(12),dp(12),dp(12));return t;}
    };adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);s.setAdapter(adapter);s.setBackgroundTintList(ColorStateList.valueOf(MUTED));return s;}
    private void render(){
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(BG);LinearLayout body=column();body.setPadding(dp(20),dp(18),dp(20),dp(24));scroll.addView(body);setContentView(scroll);
        body.setOnApplyWindowInsetsListener((v,i)->{v.setPadding(dp(20)+i.getSystemWindowInsetLeft(),dp(18)+i.getSystemWindowInsetTop(),dp(20)+i.getSystemWindowInsetRight(),dp(24)+i.getSystemWindowInsetBottom());return i;});body.requestApplyInsets();
        add(body,label("BYG  /  AGENTS",22,WHITE));add(body,label("Your names. Your models. Run alone, broadcast or work as a team.",11,MUTED));gap(body,12);
        status=label("No agents connected. Add your own compatible API connection.",12,WHITE);add(body,status);gap(body,8);
        addAgent=button("+ Add agent",()->editAgent(null));pair(body,addAgent,button("Back",()->finish()));gap(body,10);
        agentViews=column();add(body,agentViews);gap(body,10);
        projectLabel=label(projectText(),11,MUTED);projectLabel.setTextIsSelectable(true);add(body,projectLabel);choose=button("Choose project",()->chooseProject());add(body,choose);add(body,button("Create project / Chat project tasks",()->{Intent i=new Intent(this,BygChatActivity.class);if(workspace!=null)i.putExtra(PROJECT_EXTRA,workspace.root.getPath());if(!conversationId.isEmpty())i.putExtra(BygChatActivity.CONVERSATION_EXTRA,conversationId);i.putExtra("byg_project_mode",true);startActivity(i);}));gap(body,12);
        mode=spinner(new String[]{"Individual","Broadcast — independent replies","Team workflow — plan, work, review"});add(body,mode);modeHelp=label("Individual sends to one agent. Run all uses Broadcast if Individual is selected.",11,MUTED);add(body,modeHelp);
        mode.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener(){public void onNothingSelected(AdapterView<?> p){}public void onItemSelected(AdapterView<?> p,View v,int i,long id){modeHelp.setText(i==2?"Team sends the goal to a planner, then assignments to workers, then bounded outputs to a reviewer. You choose the planner/reviewer before approving. No files are applied automatically.":i==1?"Same input to each selected agent; replies are separate. They do not discuss or coordinate in Broadcast mode.":"Individual sends to one agent. Run all uses Broadcast if Individual is selected.");}});
        LinearLayout limits=row();limits.addView(label("Parallel requests",11,MUTED),new LinearLayout.LayoutParams(0,-2,1));parallel=spinner(new String[]{"1","2","3","4"});parallel.setSelection(1);limits.addView(parallel,new LinearLayout.LayoutParams(dp(85),dp(44)));add(body,limits);gap(body,8);
        prompt=edit("Your task, game brief or question…",true);prompt.setMinLines(3);add(body,prompt);gap(body,8);
        manifest=new CheckBox(this);manifest.setText("Include project file names (optional)");manifest.setTextColor(MUTED);manifest.setTextSize(12);manifest.setButtonTintList(ColorStateList.valueOf(WHITE));add(body,manifest);
        sharedFiles=edit("Optional full-text context: one path per line\nscripts/player.gd",true);add(body,sharedFiles);add(body,button("Select relevant BYG source files",()->{if(workspace==null){alert("Choose a project","Choose an existing BYG project or create one in Chat first.");return;}try{StringBuilder paths=new StringBuilder();for(String p:ProjectTask.suggestedFiles(workspace,prompt.getText().toString())){if(paths.length()>0)paths.append("\n");paths.append(p);}sharedFiles.setText(paths);manifest.setChecked(true);}catch(IOException e){alert("Context",e.getMessage());}}));gap(body,6);
        add(body,label("No project upload by default. Preview destinations and context before running. Team mode also shares earlier replies with the chosen team. Never put secrets in prompts or agent instructions.",10,MUTED));gap(body,10);
        runSelected=button("Run selected",()->prepare(false));runAll=button("Run all",()->prepare(true));pair(body,runSelected,runAll);gap(body,8);
        cancel=button("Cancel run",()->cancelRun());undo=button("Restore last AI change",()->restore());pair(body,cancel,undo);cancel.setEnabled(false);undo.setEnabled(false);gap(body,12);
        results=column();add(body,results);gap(body,12);
        add(body,label("Multiple text API adapters: compatible chat, Responses, Anthropic, Gemini and Ollama. Model/server availability, latency, limits and licensing depend on your provider. No model, binary-media generator, shell, game execution or automatic APK export is bundled. Local/offline use needs your own running local model server.\n\nAI code is untrusted; review before running it. SHAKIL — OWNER & DEVELOPER / BYG "+BygBrand.VERSION,10,MUTED));
    }
    private String projectText(){return workspace==null?"Project: none selected (planning only)":"Project: "+workspace.root.getPath()+"\nOnly explicitly selected context and approved text changes use this folder.";}
    private void reloadAgents(){try{agents=AgentStore.list(this);for(AgentConfig a:agents)if(!selection.containsKey(a.id))selection.put(a.id,true);renderAgents();}catch(IOException e){alert("Cannot load agents",e.getMessage());}}
    private void renderAgents(){
        agentViews.removeAllViews();controls.clear();
        if(agents.isEmpty()){LinearLayout empty=column();empty.setPadding(dp(16),dp(16),dp(16),dp(16));empty.setBackground(bg(PANEL));add(empty,label("No fixed roles. Add your first agent.",16,WHITE));add(empty,label("Choose your API service or custom/local gateway, enter its key and Find all models. No Google-only default or fixed model list. Key-format hints are local and require confirmation.",11,MUTED));add(agentViews,empty);}
        for(AgentConfig a:agents){
            LinearLayout card=column();card.setPadding(dp(13),dp(10),dp(13),dp(12));card.setBackground(bg(PANEL));
            CheckBox pick=new CheckBox(this);pick.setText(a.name);pick.setTextColor(WHITE);pick.setTextSize(16);pick.setButtonTintList(ColorStateList.valueOf(WHITE));pick.setChecked(Boolean.TRUE.equals(selection.get(a.id)));pick.setEnabled(!busy);pick.setOnCheckedChangeListener((v,on)->selection.put(a.id,on));add(card,pick);controls.add(pick);
            add(card,label("Service: "+ProviderPreset.label(a.base,a.protocol)+"\nModel: "+ProviderPreset.modelDisplay(a.base,a.model)+(ProviderPreset.isGemini(a.base)?"":"\nServer: "+a.base)+(a.base.startsWith("http:")?"  [unencrypted local HTTP]":""),10,MUTED));add(card,label(connectionStatus.containsKey(a.id)?connectionStatus.get(a.id):"Saved / not tested this session",11,MUTED));gap(card,7);
            Button connect=button("Connect",()->connect(a)),edit=button("Edit",()->editAgent(a));pair(card,connect,edit);controls.add(connect);controls.add(edit);connect.setEnabled(!busy);edit.setEnabled(!busy);gap(card,5);
            Button remove=button("Delete agent",()->deleteAgent(a));remove.setEnabled(!busy);controls.add(remove);add(card,remove);add(agentViews,card);gap(agentViews,8);
        }
        if(AgentStore.hasLegacy(this)){
            Button legacy=button("Import previous connection",()->{if(busy)return;try{AgentConfig a=AgentStore.importLegacy(this);selection.put(a.id,true);reloadAgents();status.setText("Previous connection imported as one custom agent. No fixed roles were recreated.");}catch(IOException e){alert("Import not completed",e.getMessage());}});legacy.setEnabled(!busy);controls.add(legacy);add(agentViews,legacy);gap(agentViews,6);
        }
    }
    private void editAgent(AgentConfig existing){
        if(busy||(apiSetup!=null&&apiSetup.isShowing()))return;
        apiSetup=new ApiSetupDialog(this,existing,true,new ApiSetupDialog.Host(){
            public AgentConfig save(AgentConfig old,ApiConnection c,String name,String model,String instructions,String key,boolean clear)throws IOException{return AgentStore.save(BygAssistantActivity.this,old==null?null:old.id,name,c.base,model,instructions,c.local,key,clear,c.protocol);}
            public ModelCatalog models(AgentConfig old,ApiConnection c,String key,AiClient client,AiClient.DirectoryProgress progress)throws IOException{return client.models(c,ApiSetupDialog.credential(BygAssistantActivity.this,old,c,key),progress);}
            public void saved(AgentConfig cfg,boolean test){selection.put(cfg.id,true);connectionStatus.remove(cfg.id);reloadAgents();status.setText("Agent saved. Model: "+cfg.model+" / "+cfg.protocol+". No connection is claimed by saving/listing.");if(test)connect(cfg);}
        });apiSetup.show();
    }
    private void deleteAgent(AgentConfig a){if(busy)return;AlertDialog d=new AlertDialog.Builder(this).setTitle("Delete "+a.name+"?").setMessage("Remove this agent and its encrypted credential from this app. Project files and AI file backups are not deleted.").setNegativeButton("Cancel",null).setPositiveButton("Delete",(x,y)->{try{AgentStore.delete(this,a.id);selection.remove(a.id);connectionStatus.remove(a.id);reloadAgents();}catch(IOException e){alert("Could not delete agent",e.getMessage());}}).create();d.setOnShowListener(v->style(d));d.show();}
    private void chooseProject(){
        if(busy)return;List<File> paths=new ArrayList<>();List<String> names=new ArrayList<>();names.add("No project (planning only)");
        try{JSONArray array=new JSONArray(getSharedPreferences("byg_workspace_v1",MODE_PRIVATE).getString("projects","[]"));for(int i=0;i<array.length();i++){JSONObject p=array.getJSONObject(i);File f=new File(p.optString("path"));if(new File(f,"project.godot").isFile()){paths.add(f);names.add(p.optString("name",f.getName())+"\n"+f.getPath());}}}catch(Exception ignored){}
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Choose a project").setItems(names.toArray(new String[0]),(v,i)->{try{workspace=i==0?null:new AiWorkspace(paths.get(i-1));if(archive!=null)conversationId=archive.create(workspace==null?"":workspace.root.getPath(),"").id;projectLabel.setText(projectText());sharedFiles.setText("");manifest.setChecked(false);results.removeAllViews();loadUndo();}catch(IOException e){alert("Cannot select project",e.getMessage());}}).setNegativeButton("Cancel",null).create();d.setOnShowListener(v->style(d));d.show();
    }
    private void prepare(boolean all){
        if(busy)return;List<AgentConfig> chosen=new ArrayList<>();for(AgentConfig a:agents)if(all||Boolean.TRUE.equals(selection.get(a.id)))chosen.add(a);
        if(chosen.isEmpty()){alert("Choose agents","Add an agent and select it before running.");return;}
        AgentRunner.Mode selected=mode.getSelectedItemPosition()==2?AgentRunner.Mode.TEAM:mode.getSelectedItemPosition()==1?AgentRunner.Mode.BROADCAST:AgentRunner.Mode.INDIVIDUAL;
        if(all&&selected==AgentRunner.Mode.INDIVIDUAL&&chosen.size()>1)selected=AgentRunner.Mode.BROADCAST;
        if(selected==AgentRunner.Mode.INDIVIDUAL&&chosen.size()>1){String[] names=new String[chosen.size()];for(int i=0;i<names.length;i++)names[i]=chosen.get(i).name;AlertDialog d=new AlertDialog.Builder(this).setTitle("Run one agent").setItems(names,(x,i)->preview(AgentRunner.Mode.INDIVIDUAL,Arrays.asList(chosen.get(i)),null,null,false)).setNegativeButton("Cancel",null).create();d.setOnShowListener(v->style(d));d.show();return;}
        if(selected==AgentRunner.Mode.TEAM){teamSetup(chosen);return;}preview(selected,chosen,null,null,false);
    }
    private void teamSetup(List<AgentConfig> chosen){
        if(chosen.size()<2){alert("Team needs two agents","Use Individual mode for one agent, or add/select another custom agent.");return;}
        LinearLayout body=column();body.setPadding(dp(18),dp(10),dp(18),dp(12));String[] names=new String[chosen.size()];for(int i=0;i<names.length;i++)names[i]=chosen.get(i).name;
        add(body,label("Planner",12,MUTED));Spinner planner=spinner(names);add(body,planner);add(body,label("Reviewer",12,MUTED));Spinner reviewer=spinner(names);reviewer.setSelection(chosen.size()==2?0:chosen.size()-1);add(body,reviewer);
        add(body,label("All other selected agents are workers. For two agents, the planner also reviews. Planner runs first; workers can run in parallel; review runs last. Earlier outputs are shared with these selected servers. No agent can add destinations or apply files.",11,MUTED));
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Team workflow").setView(body).setNegativeButton("Cancel",null).setPositiveButton("Preview run",null).create();d.setOnShowListener(v->{style(d);d.getButton(-1).setOnClickListener(b->{String p=chosen.get(planner.getSelectedItemPosition()).id,r=chosen.get(reviewer.getSelectedItemPosition()).id;try{AgentRunner.plan(AgentRunner.Mode.TEAM,chosen,p,r);d.dismiss();preview(AgentRunner.Mode.TEAM,chosen,p,r,false);}catch(IOException e){alert("Team settings",e.getMessage());}});});d.show();
    }
    private void connect(AgentConfig agent){if(!busy)preview(AgentRunner.Mode.TEST,Arrays.asList(agent),null,null,true);}
    private void preview(AgentRunner.Mode requested,List<AgentConfig> chosen,String planner,String reviewer,boolean test){
        try{
            AgentRunner.Plan plan=AgentRunner.plan(requested,chosen,planner,reviewer);List<String> files=test?new ArrayList<>():AiContext.selectedPaths(sharedFiles.getText().toString());
            AiContext.Snapshot baseSnapshot=AiContext.capture(test?null:workspace,!test&&manifest.isChecked(),files);AiContext.Snapshot snapshot=!test&&archive!=null?AiContext.withMemory(baseSnapshot,ConversationMemory.recall(archive,archive.get(conversationId),prompt.getText().toString())):baseSnapshot;String text=test?"Reply OK. Connection test only; no project data or tools.":prompt.getText().toString();
            AgentRunner dummy=new AgentRunner(new NetworkTransport());String initial=dummy.initialRequest(plan,text,snapshot);int concurrency=parallel.getSelectedItemPosition()+1;AiWorkspace target=test?null:workspace;
            StringBuilder out=new StringBuilder(plan.describe());out.append("\nParallel worker limit: ").append(concurrency).append("\n\nYour prompt, bounded saved BYG conversation/project memory and explicitly selected context go to these servers. API keys are separate authorization headers, never project/prompt data. HTTPS certificate checks remain enabled; redirects are refused. Local HTTP is unencrypted and keyless.\n");
            if(requested==AgentRunner.Mode.TEAM)out.append("\nTEAM CONSENT: this starts the listed staged calls, sharing planner output with workers and bounded worker output with the reviewer. Later payloads depend on earlier replies and cannot all be previewed in advance. Destinations and the shared project snapshot are frozen. You can cancel; servers may already process requests.\n");
            out.append("\nNo files are applied or code executed by Run. Server speed/cost/limits are not guaranteed.\n\nEXACT FIRST WIRE REQUEST JSON (other agents use their own approved model/protocol/instructions):\n").append(new JSONObject(ApiAdapter.request(ApiConnection.of(plan.mode==AgentRunner.Mode.TEAM?plan.planner:plan.members.get(0)),ProviderPreset.model((plan.mode==AgentRunner.Mode.TEAM?plan.planner:plan.members.get(0)).base,(plan.mode==AgentRunner.Mode.TEAM?plan.planner:plan.members.get(0)).model),initial)).toString(2));
            AlertDialog d=new AlertDialog.Builder(this).setTitle(test?"Connect agent?":"Review and approve run").setView(textPanel(out.toString())).setNegativeButton("Cancel",null).setPositiveButton(test?"Connect now":"Start approved run",(x,y)->start(plan,text,snapshot,target,concurrency)).create();d.setOnShowListener(v->style(d));d.show();
        }catch(Exception e){alert("Run not started",e.getMessage());}
    }
    private final class NetworkTransport implements AgentRunner.Transport {
        private final Set<AiClient> active=Collections.synchronizedSet(new HashSet<>());private volatile boolean stopped;
        public String call(AgentConfig cfg,String body)throws IOException{
            if(stopped)throw new IOException("Run cancelled.");String secret=AgentStore.credential(BygAssistantActivity.this,cfg);AiClient client=new AiClient();active.add(client);
            try{if(stopped){client.cancel();throw new IOException("Run cancelled.");}return client.complete(cfg,secret,body);}finally{active.remove(client);}
        }
        public void cancel(){stopped=true;synchronized(active){for(AiClient c:active)c.cancel();}}
    }
    private void start(AgentRunner.Plan plan,String text,AiContext.Snapshot snapshot,AiWorkspace target,int concurrency){
        if(busy)return;try{if(archive==null)throw new IOException("Conversation storage must be available before running.");runUserId=archive.user(conversationId,text,plan.mode==AgentRunner.Mode.TEST?"connection_test":"project","custom agent workflow").id;}catch(IOException e){alert("Run not started",e.getMessage());return;}results.removeAllViews();runContext=snapshot;runWorkspace=target;AgentRunner runner=new AgentRunner(new NetworkTransport());current=runner;setBusy(true);status.setText("Starting "+plan.calls+" approved call(s)… No files have been changed.");
        control.execute(()->{
            AgentRunner.Outcome outcome=runner.run(plan,text,snapshot,concurrency,new AgentRunner.Listener(){
                public void started(AgentConfig a,AiProtocol.Stage stage,int index){runOnUiThread(()->{if(current!=runner||isFinishing()||isDestroyed())return;status.setText("Working: "+a.name+" / "+stage+". Responses and timings appear when actually received.");});}
                public void result(AgentRunner.Record r){try{if(r.success()){JSONObject data=r.answer.files.isEmpty()?null:ProjectTask.saved(new ProjectTask.Result(r.answer,null),snapshot,target==null?"":target.root.getPath());archive.reply(conversationId,runUserId,"AGENT: "+r.agent.name+" / "+r.title()+"\n"+r.answer.display(),data==null?"agent":"project",r.agent.name,data);}else archive.failure(conversationId,runUserId,r.title()+": "+r.error);}catch(IOException disk){runOnUiThread(()->alert("Agent result not saved",disk.getMessage()));}runOnUiThread(()->{if(current!=runner||isFinishing()||isDestroyed())return;connectionStatus.put(r.agent.id,r.success()?"Last call received / "+String.format(Locale.ROOT,"%.2f s",r.millis/1000.0):"Last call failed: "+r.error);renderAgents();showRecord(r,snapshot,target);});}
            });
            runOnUiThread(()->{if(current!=runner||isFinishing()||isDestroyed())return;current=null;setBusy(false);status.setText(outcome.note);add(results,label(outcome.note,12,MUTED));if(!outcome.combined.isEmpty()){gap(results,8);add(results,button("Review combined proposals",()->review(outcome.combined,snapshot,target)));}if(plan.mode==AgentRunner.Mode.TEST)add(results,label("Connection tests verify the actual API/model response and measured latency, not model quality or permanent availability. No project data was included.",10,MUTED));});
        });
    }
    private String wire(AgentRunner.Record r){try{return ApiAdapter.request(ApiConnection.of(r.agent),ProviderPreset.model(r.agent.base,r.agent.model),r.request);}catch(IOException e){return "No valid wire request was prepared: "+e.getMessage();}}
    private void showRecord(AgentRunner.Record r,AiContext.Snapshot snapshot,AiWorkspace target){
        LinearLayout card=column();card.setPadding(dp(12),dp(12),dp(12),dp(12));card.setBackground(bg(PANEL));add(card,label(r.title(),13,WHITE));String text=r.success()?r.answer.display():r.error;add(card,label(text.length()>2200?text.substring(0,2200)+"\n[Open full reply]":text,12,MUTED));gap(card,8);
        pair(card,button("Full reply",()->showText(r.title(),r.success()?r.answer.display()+"\n\nRAW MODEL CONTENT\n"+r.answer.raw:r.error)),button("Sent request",()->showText("Actual wire request (no key)",wire(r))));
        gap(card,5);add(card,button("Copy reply",()->copy(r.success()?r.answer.display()+"\n\n"+r.answer.raw:r.error)));
        if(r.success()&&!r.answer.files.isEmpty()){gap(card,5);add(card,button("Review this agent's files",()->review(r.answer.files,snapshot,target)));}add(results,card);gap(results,9);
    }
    private void cancelRun(){AgentRunner runner=current;if(runner!=null){cancel.setEnabled(false);status.setText("Cancelling outstanding calls… The servers may already have processed requests.");new Thread(()->runner.cancel(),"BygAgentCancel").start();}}
    private void setBusy(boolean b){ProjectUseState.busy(this,b);busy=b;addAgent.setEnabled(!b);runSelected.setEnabled(!b);runAll.setEnabled(!b);choose.setEnabled(!b);mode.setEnabled(!b);parallel.setEnabled(!b);prompt.setEnabled(!b);manifest.setEnabled(!b);sharedFiles.setEnabled(!b);cancel.setEnabled(b&&current!=null);undo.setEnabled(!b&&!backupId.isEmpty());for(View v:controls)v.setEnabled(!b);}
    private File backupStore(){return new File(getFilesDir(),"ai-backups");}
    private void loadUndo(){backupId="";if(workspace!=null){String id=AgentStore.prefs(this).getString("last_batch_"+ConversationStore.projectId(workspace.root.getPath()),AgentStore.prefs(this).getString("last_batch",""));try{AiWorkspace.Batch b=workspace.load(backupStore(),id);if(!"restored".equals(b.meta.getProperty("state")))backupId=id;}catch(IOException ignored){}}if(undo!=null)undo.setEnabled(!busy&&!backupId.isEmpty());}
    private void review(List<AiWorkspace.Proposal> proposals,AiContext.Snapshot snapshot,AiWorkspace target){
        if(busy){alert("Run still active","Wait for the run to finish or cancel it before applying files.");return;}
        try{
            if(target==null)throw new IOException("This run had no project. Choose a project and send a new request before applying files.");AiWorkspace.Draft draft=target.prepare(proposals,snapshot.hashes);
            LinearLayout body=column();CheckBox consent=new CheckBox(this);consent.setText("I saved/closed affected files and reviewed all generated code.");consent.setTextColor(WHITE);consent.setButtonTintList(ColorStateList.valueOf(WHITE));consent.setPadding(dp(12),dp(8),dp(12),dp(8));add(body,consent);body.addView(textPanel(target.review(draft)),new LinearLayout.LayoutParams(-1,dp(300)));
            AlertDialog d=new AlertDialog.Builder(this).setTitle("Review complete file changes").setView(body).setNegativeButton("Cancel",null).setPositiveButton("Apply reviewed files",null).create();d.setOnShowListener(v->{style(d);Button apply=d.getButton(-1);apply.setEnabled(false);consent.setOnCheckedChangeListener((x,on)->apply.setEnabled(on));apply.setOnClickListener(x->{if(!consent.isChecked())return;d.dismiss();setBusy(true);status.setText("Applying approved files with private backups…");control.execute(()->{try{AiWorkspace.Batch batch=target.apply(draft,backupStore());AgentStore.prefs(this).edit().putString("last_batch_"+ConversationStore.projectId(target.root.getPath()),batch.id()).commit();recordTask(target,"Applied "+draft.files.size()+" reviewed files. No script/test/export was run.");runOnUiThread(()->{if(isFinishing()||isDestroyed())return;backupId=batch.id();setBusy(false);status.setText("Applied "+draft.files.size()+" reviewed file(s). No script was run or APK exported. Reopen/import and test in the real editor.");});}catch(IOException e){runOnUiThread(()->{if(isFinishing()||isDestroyed())return;setBusy(false);alert("Changes not completed",e.getMessage());});}});});});d.show();
        }catch(IOException e){alert("Changes blocked",e.getMessage());}
    }
    private void restore(){
        if(busy||workspace==null||backupId.isEmpty())return;AiWorkspace target=workspace;String id=backupId;
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Restore last AI change?").setMessage("Save/close affected files first. Restore originals and remove generated new files only when recorded hashes still match. Later edits cause a conflict, not an overwrite.").setNegativeButton("Cancel",null).setPositiveButton("Restore",(a,b)->{setBusy(true);control.execute(()->{try{target.restore(target.load(backupStore(),id));recordTask(target,"Restored the last reviewed AI batch. No code was executed.");runOnUiThread(()->{if(isFinishing()||isDestroyed())return;backupId="";setBusy(false);status.setText("Previous files restored. No game code was executed.");});}catch(IOException e){runOnUiThread(()->{if(isFinishing()||isDestroyed())return;setBusy(false);alert("Restore blocked",e.getMessage());});}});}).create();d.setOnShowListener(v->style(d));d.show();
    }
    private void recordTask(AiWorkspace target,String text)throws IOException{if(archive!=null){archive.event(conversationId,text,null);archive.event(archive.projectMemory(target.root.getPath()).id,text,null);}}
    private void copy(String text){((ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("BYG agent reply",text));Toast.makeText(this,"Reply copied. API keys are not included.",Toast.LENGTH_LONG).show();}
    private ScrollView textPanel(String text){ScrollView s=new ScrollView(this);TextView t=label(text,11,WHITE);t.setPadding(dp(18),dp(10),dp(18),dp(12));t.setTextIsSelectable(true);s.addView(t);return s;}
    private void showText(String title,String text){AlertDialog d=new AlertDialog.Builder(this).setTitle(title).setView(textPanel(text)).setPositiveButton("Close",null).create();d.setOnShowListener(v->style(d));d.show();}
    private void alert(String title,String message){AlertDialog d=new AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("Close",null).create();d.setOnShowListener(v->style(d));d.show();}
    private void style(AlertDialog d){if(d.getWindow()!=null)d.getWindow().setBackgroundDrawable(bg(PANEL));for(int id:new int[]{-1,-2,-3}){Button b=d.getButton(id);if(b!=null){b.setTextColor(WHITE);b.setAllCaps(false);}}}
    @Override protected void onDestroy(){if(apiSetup!=null)apiSetup.close();AiClient listing=discovery;discovery=null;if(listing!=null)new Thread(()->listing.cancel(),"BygModelDestroy").start();AgentRunner run=current;if(run!=null)new Thread(()->run.cancel(),"BygAgentClose").start();current=null;control.shutdownNow();ProjectUseState.afterShutdown(this,control);super.onDestroy();}
}
