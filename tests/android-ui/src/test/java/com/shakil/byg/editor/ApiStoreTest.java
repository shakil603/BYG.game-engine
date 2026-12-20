package com.shakil.byg.editor;
import android.app.Application;
import android.content.Context;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
/** Real preference migration code, opaque fixture cipher only; never Keystore decryption. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk={24,28},manifest=Config.NONE,application=BygTestApplication.class)
public class ApiStoreTest {
    Context c;AgentConfig old;
    @Before public void prepare()throws Exception{c=RuntimeEnvironment.getApplication();AgentStore.prefs(c).edit().clear().commit();old=new AgentConfig(AgentConfig.id(),AgentConfig.id(),"Existing custom","https://custom.invalid/v1","old-model","",false,true);JSONObject data=old.json();data.remove("protocol");data.put("cipher","opaque-not-a-real-cipher").put("iv","opaque-not-a-real-iv");AgentStore.prefs(c).edit().putString("custom_agents",new JSONArray().put(data).toString()).commit();}
    @Test public void legacyCompatibleConfigPreservesOpaqueEncryptedKeyAndDefaultsProtocol()throws Exception{AgentConfig loaded=AgentStore.list(c).get(0);assertEquals("openai",loaded.protocol);AgentConfig saved=AgentStore.save(c,loaded.id,loaded.name,loaded.base,"new-model","",false,"",false,"openai");assertTrue(saved.hasKey);JSONObject stored=new JSONArray(AgentStore.prefs(c).getString("custom_agents","")).getJSONObject(0);assertEquals("opaque-not-a-real-cipher",stored.getString("cipher"));assertEquals("openai",stored.getString("protocol"));}
    @Test public void protocolChangeCannotReuseSavedKeyEvenAtSameHost()throws Exception{AgentConfig saved=AgentStore.save(c,old.id,old.name,old.base,"new-model","",false,"",false,"anthropic");assertFalse(saved.hasKey);assertEquals("anthropic",saved.protocol);JSONObject stored=new JSONArray(AgentStore.prefs(c).getString("custom_agents","")).getJSONObject(0);assertEquals("",stored.getString("cipher"));}
    @Test public void serverChangeCannotReuseSavedKey()throws Exception{AgentConfig saved=AgentStore.save(c,old.id,old.name,"https://different.invalid/v1","new-model","",false,"",false,"openai");assertFalse(saved.hasKey);assertEquals("https://different.invalid/v1",saved.base);}
}
