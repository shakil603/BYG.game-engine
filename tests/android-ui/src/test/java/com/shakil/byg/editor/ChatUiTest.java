package com.shakil.byg.editor;
import android.app.*;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowAlertDialog;
import static org.junit.Assert.*;

/** Production Android widget/events. Fixtures are not provider/Keystore/phone tests. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk={24,28},manifest=Config.NONE,application=BygTestApplication.class)
@LooperMode(LooperMode.Mode.PAUSED)
public class ChatUiTest {
    public static class FixtureActivity extends BygChatActivity {
        final List<AgentConfig> configs=new ArrayList<>();final List<String> requests=new CopyOnWriteArrayList<>();int modelCalls;boolean deny;
        @Override protected List<AgentConfig> loadAgents(){return new ArrayList<>(configs);}
        @Override protected AgentConfig saveSettings(AgentConfig previous,ApiConnection c,String name,String model,String instructions,String key,boolean clear)throws IOException{
            boolean keep=!clear&&previous!=null&&previous.base.equals(c.base)&&previous.protocol.equals(c.protocol);AgentConfig cfg=new AgentConfig(previous==null?AgentConfig.id():previous.id,AgentConfig.id(),name,c.base,model,instructions,c.local,!key.isEmpty()||keep&&previous.hasKey,c.protocol);configs.clear();configs.add(cfg);return cfg;
        }
        @Override protected String request(AgentConfig cfg,String body,AiClient client)throws IOException{requests.add(body);if(deny)throw new IOException("Model server returned HTTP 404.");try{return new JSONObject().put("choices",new JSONArray().put(new JSONObject().put("message",new JSONObject().put("content","Actual fixture reply "+requests.size())).put("finish_reason","stop"))).toString();}catch(Exception e){throw new IOException("fixture");}}
        @Override protected ModelCatalog models(AgentConfig old,ApiConnection c,String key,AiClient client,AiClient.DirectoryProgress progress)throws IOException{modelCalls++;try{JSONArray rows=new JSONArray();for(int i=0;i<300;i++)rows.put(new JSONObject().put("id",String.format(Locale.ROOT,"api-model-%03d",i)));progress.page(1,300);return ModelCatalog.parse(new JSONObject().put("data",rows).toString());}catch(JSONException e){throw new IOException("fixture");}}
    }
    ActivityController<FixtureActivity> controller;FixtureActivity a;
    @Before public void create(){controller=Robolectric.buildActivity(FixtureActivity.class);a=controller.get();a.setTheme(android.R.style.Theme_Material_NoActionBar);controller.create().start().resume().visible();}
    @After public void close(){controller.pause().stop().destroy();}
    void idle(){Shadows.shadowOf(Looper.getMainLooper()).idle();}
    View tagged(String tag){return a.getWindow().getDecorView().findViewWithTag(tag);}
    View tag(AlertDialog d,String tag){return d.getWindow().getDecorView().findViewWithTag(tag);}
    int edits(View v){if(v.getVisibility()!=View.VISIBLE)return 0;int n=v instanceof EditText?1:0;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)n+=edits(((ViewGroup)v).getChildAt(i));return n;}
    boolean text(View v,String s){if(v instanceof TextView&&((TextView)v).getText().toString().contains(s))return true;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++)if(text(((ViewGroup)v).getChildAt(i),s))return true;return false;}
    ListView list(View v){if(v instanceof ListView)return(ListView)v;if(v instanceof ViewGroup)for(int i=0;i<((ViewGroup)v).getChildCount();i++){ListView result=list(((ViewGroup)v).getChildAt(i));if(result!=null)return result;}return null;}
    AlertDialog setup(){tagged("chat_settings").performClick();idle();return ShadowAlertDialog.getLatestAlertDialog();}
    void provider(AlertDialog setup,int index){tag(setup,"chat_service").performClick();idle();AlertDialog picker=ShadowAlertDialog.getLatestAlertDialog();list(picker.getWindow().getDecorView()).performItemClick(null,index,index);idle();}
    void setupKey(){AlertDialog d=setup();provider(d,2);((EditText)tag(d,"chat_model")).setText("fixture/model");((EditText)tag(d,"chat_key")).setText("dummy-ui-only-key");d.getButton(-1).performClick();idle();}
    void waitText(String expected)throws Exception{for(int i=0;i<100;i++){idle();if(text(a.getWindow().getDecorView(),expected)||ShadowAlertDialog.getLatestAlertDialog()!=null&&text(ShadowAlertDialog.getLatestAlertDialog().getWindow().getDecorView(),expected))return;Thread.sleep(10);}fail("Missing UI text: "+expected);}
    @Test public void defaultChatIsProviderNeutral(){assertNotNull(tagged("chat_root"));assertNotNull(tagged("chat_message"));assertEquals("Choose model",((Button)tagged("chat_selected_model")).getText().toString());assertEquals("Send",((Button)tagged("chat_send")).getText().toString());assertFalse(text(a.getWindow().getDecorView(),"Gemini 2.5 Flash is preselected"));}
    @Test public void twoPrimaryFieldsServiceChoiceAndSaveNoNetwork(){AlertDialog d=setup();assertEquals("",((EditText)tag(d,"chat_model")).getText().toString());assertEquals(2,edits(d.getWindow().getDecorView()));provider(d,2);assertEquals(2,edits(d.getWindow().getDecorView()));((EditText)tag(d,"chat_model")).setText("fixture/model");((EditText)tag(d,"chat_key")).setText("dummy-ui-only-key");d.getButton(-1).performClick();assertFalse(d.isShowing());assertEquals(0,a.requests.size());assertEquals(0,a.modelCalls);assertEquals("https://api.openai.com/v1",a.configs.get(0).base);assertTrue(text(a.getWindow().getDecorView(),"Settings saved"));}
    @Test public void actualSendMaintainsConversation()throws Exception{setupKey();((EditText)tagged("chat_message")).setText("First question");tagged("chat_send").performClick();waitText("Actual fixture reply 1");((EditText)tagged("chat_message")).setText("Follow up");tagged("chat_send").performClick();waitText("Actual fixture reply 2");assertEquals(2,a.requests.size());JSONArray messages=new JSONObject(a.requests.get(1)).getJSONArray("messages");assertEquals("Actual fixture reply 1",messages.getJSONObject(2).getString("content"));assertEquals("fixture/model",new JSONObject(a.requests.get(1)).getString("model"));assertEquals(0,a.modelCalls);}
    @Test public void honestModelErrorNeverFakeConnected()throws Exception{setupKey();a.deny=true;((EditText)tagged("chat_message")).setText("Hello");tagged("chat_send").performClick();waitText("Model unavailable (404)");assertTrue(text(a.getWindow().getDecorView(),"Request failed"));assertEquals("Send",((Button)tagged("chat_send")).getText().toString());}
    @Test public void agentsStaySeparate(){tagged("chat_agents").performClick();assertEquals("com.shakil.byg.editor.BygAssistantActivity",Shadows.shadowOf(a).getNextStartedActivity().getComponent().getClassName());}
    @Test public void assetsStaySeparate(){tagged("chat_assets").performClick();assertEquals("com.shakil.byg.editor.BygAssetsActivity",Shadows.shadowOf(a).getNextStartedActivity().getComponent().getClassName());assertEquals(0,a.requests.size());}
    @Test public void localKeyHintNeedsConsentAndNoNetwork(){AlertDialog d=setup();((EditText)tag(d,"chat_key")).setText("gsk_dummy-ui-format-only");tag(d,"api_identify").performClick();idle();AlertDialog hint=ShadowAlertDialog.getLatestAlertDialog();assertTrue(text(hint.getWindow().getDecorView(),"api.groq.com"));assertEquals(0,a.modelCalls);hint.getButton(-1).performClick();idle();assertEquals("Groq",((Button)tag(d,"chat_service")).getText().toString());assertEquals("gsk_dummy-ui-format-only",((EditText)tag(d,"chat_key")).getText().toString());assertEquals(0,a.requests.size());assertEquals(0,a.modelCalls);}
    @Test public void unknownKeyDoesNotGuessOrProbe(){AlertDialog d=setup();((EditText)tag(d,"chat_key")).setText("sk-ambiguous-ui-only");tag(d,"api_identify").performClick();idle();assertTrue(text(d.getWindow().getDecorView(),"ambiguous/unknown"));assertEquals("Choose API service",((Button)tag(d,"chat_service")).getText().toString());assertEquals(0,a.modelCalls);}
    @Test public void nativeAnthropicIsSelectableWithoutURL(){AlertDialog d=setup();provider(d,3);assertEquals(View.GONE,tag(d,"api_base").getParent() instanceof View?((View)tag(d,"api_base").getParent()).getVisibility():-1);((EditText)tag(d,"chat_model")).setText("claude-fixture");((EditText)tag(d,"chat_key")).setText("dummy-ui-only-key");d.getButton(-1).performClick();assertEquals("anthropic",a.configs.get(0).protocol);assertEquals("https://api.anthropic.com/v1",a.configs.get(0).base);assertEquals(0,a.modelCalls);}
    @Test public void modelPickerContainsAll300IdsAndSearchesLast()throws Exception{AlertDialog d=setup();provider(d,4);((EditText)tag(d,"chat_key")).setText("dummy-ui-key");tag(d,"chat_models_optional").performClick();waitText("API catalog reached its reported end");AlertDialog picker=ShadowAlertDialog.getLatestAlertDialog();ListView view=list(picker.getWindow().getDecorView());assertEquals(300,view.getAdapter().getCount());((EditText)tag(picker,"api_model_search")).setText("299");idle();assertEquals(1,view.getAdapter().getCount());view.performItemClick(null,0,0);idle();assertEquals("api-model-299",((EditText)tag(d,"chat_model")).getText().toString());assertEquals(1,a.modelCalls);assertEquals(0,a.requests.size());}
    @Test public void customAPIProtocolCanBeConfiguredWithoutRebuild(){AlertDialog d=setup();provider(d,1);((EditText)tag(d,"api_base")).setText("https://custom.invalid/v1");((Spinner)tag(d,"api_protocol")).setSelection(1);idle();((EditText)tag(d,"chat_model")).setText("custom-model");d.getButton(-1).performClick();assertEquals("responses",a.configs.get(0).protocol);assertEquals("https://custom.invalid/v1",a.configs.get(0).base);assertEquals(0,a.requests.size());}
    @Test public void changingProviderDoesNotTransferSavedCredential(){setupKey();AlertDialog d=setup();provider(d,3);assertEquals("",((EditText)tag(d,"chat_key")).getText().toString());((EditText)tag(d,"chat_model")).setText("claude-fixture");d.getButton(-1).performClick();assertFalse(a.configs.get(0).hasKey);assertEquals("anthropic",a.configs.get(0).protocol);}
    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk=28,qualifiers="w360dp-h720dp-xhdpi") public void nativeNeutralChatRenders()throws Exception{View view=a.getWindow().getDecorView();view.measure(View.MeasureSpec.makeMeasureSpec(720,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1440,View.MeasureSpec.EXACTLY));view.layout(0,0,720,1440);idle();android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(720,1440,android.graphics.Bitmap.Config.ARGB_8888);view.draw(new android.graphics.Canvas(b));assertNotNull(tagged("chat_message"));String output=System.getProperty("byg.ui.preview","");if(!output.isEmpty())try(FileOutputStream out=new FileOutputStream(output)){b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,out);}}
}
