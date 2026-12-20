package com.shakil.byg.editor;
import android.app.*;
import android.content.*;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;

/** Real Activity lifecycle/private filesystem + widgets; fixture inference, not real provider/phone. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk={24,28},manifest=Config.NONE,application=BygTestApplication.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class MemoryProjectUiTest {
 public static class Fixture extends ChatUiTest.FixtureActivity {
  String projectReply="";boolean savedBeforeRequest;
  @Override protected String request(AgentConfig cfg,String body,AiClient client)throws IOException{
   ConversationStore store=new ConversationStore(conversationDirectory());String id=AgentStore.prefs(this).getString("active_conversation_id","");ConversationStore.Conversation c=store.get(id);savedBeforeRequest=!c.entries.isEmpty()&&c.entries.get(c.entries.size()-1).role.equals("user")&&c.entries.get(c.entries.size()-1).status.equals("pending");
   if(projectReply.isEmpty())return super.request(cfg,body,client);requests.add(body);try{return new JSONObject().put("choices",new JSONArray().put(new JSONObject().put("finish_reason","stop").put("message",new JSONObject().put("content",projectReply)))).toString();}catch(JSONException e){throw new IOException("Fixture JSON");}
  }
 }
 ActivityController<Fixture> ctl;Fixture a;
 @Before public void start(){ctl=Robolectric.buildActivity(Fixture.class);a=ctl.get();a.setTheme(android.R.style.Theme_Material_NoActionBar);ctl.create().start().resume().visible();}
 @After public void close(){ctl.pause().stop().destroy();}
 void idle(){Shadows.shadowOf(Looper.getMainLooper()).idle();}
 View tag(String key){return a.getWindow().getDecorView().findViewWithTag(key);}
 View tag(AlertDialog d,String key){return d.getWindow().getDecorView().findViewWithTag(key);}
 AlertDialog latest(){idle();return ShadowAlertDialog.getLatestAlertDialog();}
 boolean text(View v,String s){if(v instanceof TextView&&((TextView)v).getText().toString().contains(s))return true;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)if(text(((ViewGroup)v).getChildAt(i),s))return true;return false;}
 View button(View v,String s){if(v instanceof Button&&((Button)v).getText().toString().equals(s))return v;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){View found=button(((ViewGroup)v).getChildAt(i),s);if(found!=null)return found;}return null;}
 ListView list(View v){if(v instanceof ListView)return(ListView)v;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){ListView found=list(((ViewGroup)v).getChildAt(i));if(found!=null)return found;}return null;}
 void choose(AlertDialog d,int index){list(d.getWindow().getDecorView()).performItemClick(null,index,index);idle();}
 void setup()throws Exception{tag("chat_settings").performClick();AlertDialog d=latest();tag(d,"chat_service").performClick();choose(latest(),2);((EditText)tag(d,"chat_model")).setText("fixture/model");((EditText)tag(d,"chat_key")).setText("dummy-only");d.getButton(-1).performClick();idle();}
 void send(String s){((EditText)tag("chat_message")).setText(s);tag("chat_send").performClick();idle();}
 void waitText(String s)throws Exception{for(int i=0;i<200;i++){idle();if(text(a.getWindow().getDecorView(),s))return;Thread.sleep(10);}fail("Missing "+s);}
 void reopen()throws Exception{List<AgentConfig> saved=new ArrayList<>(a.configs);ctl.pause().stop().destroy();ctl=Robolectric.buildActivity(Fixture.class);a=ctl.get();a.configs.addAll(saved);a.setTheme(android.R.style.Theme_Material_NoActionBar);ctl.create().start().resume().visible();idle();}
 File existing()throws Exception{File f=ProjectFactory.create(ProjectRegistry.workspace(a),"Existing BYG Game",false,ProjectRegistry.icon(a));File script=new File(f,"scripts/player.gd");script.getParentFile().mkdirs();Files.write(script.toPath(),"extends Node2D\nvar speed = 2\n".getBytes(StandardCharsets.UTF_8));ProjectRegistry.remember(a,f,2);tag("chat_project").performClick();choose(latest(),2);choose(latest(),1);return f;}
 void proposeExisting()throws Exception{a.projectReply=new JSONObject().put("summary","Actual fixture project update proposed").put("notes","Not run").put("files",new JSONArray().put(new JSONObject().put("path","scripts/player.gd").put("content","extends Node2D\nvar speed = 9\n"))).toString();send("Update player speed to nine");assertEquals(0,a.requests.size());AlertDialog approval=latest();assertTrue(text(approval.getWindow().getDecorView(),"scripts/player.gd"));approval.getButton(-1).performClick();waitText("Actual fixture project update proposed");}
 @Test public void savePrecedesNetworkAndColdLifecycleRestoresChat()throws Exception{setup();send("Remember Aurora47 and my 2D player");waitText("Actual fixture reply 1");assertTrue(a.savedBeforeRequest);reopen();assertTrue(text(a.getWindow().getDecorView(),"Aurora47"));assertTrue(text(a.getWindow().getDecorView(),"Actual fixture reply 1"));send("What did I say?");waitText("Actual fixture reply 1");for(int i=0;i<200&&a.requests.size()==0;i++){idle();Thread.sleep(5);}assertTrue(a.requests.get(0).contains("Aurora47"));}
 @Test public void editingApiSettingsKeepsSavedConversation()throws Exception{setup();send("Persistent design requirement Indigo72");waitText("Actual fixture reply 1");setup();assertTrue(text(a.getWindow().getDecorView(),"Indigo72"));send("Continue");waitText("Actual fixture reply 2");assertTrue(a.requests.get(1).contains("Indigo72"));}
 @Test public void memoryNotesSurviveRecreationAndAppearInRealRequestBody()throws Exception{setup();tag("chat_memory").performClick();AlertDialog d=latest();((EditText)tag(d,"chat_memory_notes")).setText("Confirmed: my player's name is Nila; never rename it.");d.getButton(-1).performClick();reopen();send("Who is my player?");waitText("Actual fixture reply 1");assertTrue(a.requests.get(0).contains("my player's name is Nila"));}
 @Test public void draftIsSavedWithoutSending()throws Exception{((EditText)tag("chat_message")).setText("Unsent draft খসড়া");reopen();assertEquals("Unsent draft খসড়া",((EditText)tag("chat_message")).getText().toString());assertEquals(0,a.requests.size());}
 @Test public void newConversationDoesNotEraseOldHistory()throws Exception{setup();send("Keep CopperHarbor88 forever in archive");waitText("Actual fixture reply 1");tag("chat_history").performClick();choose(latest(),0);assertFalse(text(a.getWindow().getDecorView(),"CopperHarbor88"));tag("chat_history").performClick();AlertDialog d=latest();int found=-1;for(int i=6;i<d.getListView().getAdapter().getCount();i++)if(d.getListView().getAdapter().getItem(i).toString().contains("CopperHarbor88"))found=i;assertTrue(found>=6);choose(d,found);assertTrue(text(a.getWindow().getDecorView(),"CopperHarbor88"));}
 @Test public void existingProjectNeedsContextAndWriteConsentThenActuallyChangesFile()throws Exception{setup();File root=existing();proposeExisting();assertTrue(new String(Files.readAllBytes(new File(root,"scripts/player.gd").toPath()),StandardCharsets.UTF_8).contains("speed = 2"));button(a.getWindow().getDecorView(),"Review project proposal").performClick();AlertDialog d=latest();assertFalse(d.getButton(-1).isEnabled());((CheckBox)tag(d,"chat_apply_consent")).setChecked(true);assertTrue(d.getButton(-1).isEnabled());d.getButton(-1).performClick();waitText("Reviewed project changes saved");assertTrue(new String(Files.readAllBytes(new File(root,"scripts/player.gd").toPath()),StandardCharsets.UTF_8).contains("speed = 9"));}
 @Test public void cancelProjectReviewLeavesExistingSourceUntouched()throws Exception{setup();File root=existing();proposeExisting();button(a.getWindow().getDecorView(),"Review project proposal").performClick();latest().getButton(-2).performClick();assertTrue(new String(Files.readAllBytes(new File(root,"scripts/player.gd").toPath()),StandardCharsets.UTF_8).contains("speed = 2"));}
 @Test public void aiCanCreateRealNewProjectOnlyAfterReview()throws Exception{setup();tag("chat_project").performClick();choose(latest(),1);a.projectReply=new JSONObject().put("summary","New BYG world proposed by fixture").put("notes","Not executed").put("new_project",new JSONObject().put("name","AI World 3D").put("dimension",3)).put("files",new JSONArray().put(new JSONObject().put("path","scripts/world.gd").put("content","extends Node3D\n"))).toString();send("Create a 3D project called AI World 3D");latest().getButton(-1).performClick();waitText("New BYG world proposed by fixture");assertFalse(new File(ProjectRegistry.workspace(a),"AI-World-3D").exists());button(a.getWindow().getDecorView(),"Review project proposal").performClick();AlertDialog d=latest();assertFalse(d.getButton(-1).isEnabled());((CheckBox)tag(d,"chat_apply_consent")).setChecked(true);d.getButton(-1).performClick();waitText("Reviewed project changes saved");File root=new File(ProjectRegistry.workspace(a),"AI-World-3D");assertTrue(new File(root,"scripts/world.gd").isFile());assertTrue(new String(Files.readAllBytes(new File(root,"scenes/Main.tscn").toPath()),StandardCharsets.UTF_8).contains("Node3D"));}
 @Test public void staleFileChangeIsBlockedThroughActualReviewWidget()throws Exception{setup();File root=existing();proposeExisting();Files.write(new File(root,"scripts/player.gd").toPath(),"extends Node2D\n# my later edit\n".getBytes(StandardCharsets.UTF_8));button(a.getWindow().getDecorView(),"Review project proposal").performClick();AlertDialog d=latest();assertTrue(text(d.getWindow().getDecorView(),"changed after sharing"));assertFalse(text(d.getWindow().getDecorView(),"Apply reviewed files"));}
 @Test public void homeUsesOfficialZipFilenameForPhoneSavedProject()throws Exception{File f=ProjectFactory.create(ProjectRegistry.workspace(a),"My World",false,ProjectRegistry.icon(a));ActivityController<BygHomeActivity> home=Robolectric.buildActivity(BygHomeActivity.class);BygHomeActivity h=home.get();h.setTheme(android.R.style.Theme_Material_NoActionBar);home.create().start().resume().visible();java.lang.reflect.Method backup=BygHomeActivity.class.getDeclaredMethod("backup",File.class);backup.setAccessible(true);backup.invoke(h,f);Intent export=Shadows.shadowOf(h).getNextStartedActivity();assertEquals(Intent.ACTION_CREATE_DOCUMENT,export.getAction());assertEquals("My-World.zip",export.getStringExtra(Intent.EXTRA_TITLE));assertEquals("application/zip",export.getType());java.lang.reflect.Field format=BygHomeActivity.class.getDeclaredField("portableExport");format.setAccessible(true);format.setBoolean(h,true);backup.invoke(h,f);Intent custom=Shadows.shadowOf(h).getNextStartedActivity();assertEquals("My-World.byg",custom.getStringExtra(Intent.EXTRA_TITLE));assertFalse(export.getStringExtra(Intent.EXTRA_TITLE).toLowerCase(Locale.ROOT).contains("godot"));home.pause().stop().destroy();}

}
