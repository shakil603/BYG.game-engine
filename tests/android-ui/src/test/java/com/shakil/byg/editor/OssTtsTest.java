package com.shakil.byg.editor;
import android.app.*;
import android.content.*;
import android.os.*;
import android.speech.tts.Voice;
import android.text.TextUtils;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;
/** Real public Parcel/Binder wire execution on host Android; not an installed phone engine. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk={24,28},manifest=Config.NONE,application=BygTestApplication.class)
public class OssTtsTest {
    static final String ENGINE=SpeechProtocol.ENGINE_IDS[0];
    static class Engine extends Binder {
        final List<Voice> voices=Arrays.asList(new Voice("bn",new Locale("bn"),300,300,false,Collections.emptySet()),new Voice("en",Locale.ENGLISH,300,300,false,Collections.emptySet()));
        IBinder callback;String said,selected,id;Bundle params;int calls;CountDownLatch stopped=new CountDownLatch(1);
        Engine(){attachInterface(null,OssTts.SERVICE);}
        @Override protected boolean onTransact(int code,Parcel data,Parcel reply,int flags)throws RemoteException {
            if(code==IBinder.INTERFACE_TRANSACTION)return super.onTransact(code,data,reply,flags);
            data.enforceInterface(OssTts.SERVICE);calls++;reply.writeNoException();
            if(code==12){assertNotNull(data.readStrongBinder());callback=data.readStrongBinder();}
            else if(code==13)reply.writeTypedList(voices);
            else if(code==14){assertNotNull(data.readStrongBinder());selected=data.readString();reply.writeInt(0);}
            else if(code==1){assertNotNull(data.readStrongBinder());assertEquals(1,data.readInt());said=TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(data).toString();data.readInt();assertEquals(1,data.readInt());params=Bundle.CREATOR.createFromParcel(data);id=data.readString();reply.writeInt(0);}
            else if(code==6){data.readStrongBinder();stopped.countDown();reply.writeInt(0);}
            else return false;
            return true;
        }
        void success()throws Exception{Parcel data=Parcel.obtain();try{data.writeInterfaceToken(OssTts.CALLBACK);data.writeString(id);assertTrue(callback.transact(2,data,null,IBinder.FLAG_ONEWAY));}finally{data.recycle();}}
    }
    static class Binding extends ContextWrapper {
        Intent last;int binds,unbinds;boolean permit=true;String actual=ENGINE;IBinder engine;
        Binding(IBinder engine){super(RuntimeEnvironment.getApplication());this.engine=engine;}
        @Override public boolean bindService(Intent intent,ServiceConnection connection,int flags){last=intent;binds++;if(permit)connection.onServiceConnected(new ComponentName(actual,actual+".TtsService"),engine);return permit;}
        @Override public void unbindService(ServiceConnection connection){unbinds++;}
    }
    interface Call{void run()throws Exception;}
    void refused(Call call)throws Exception{try{call.run();fail("Expected closed failure");}catch(IOException expected){assertNotNull(expected.getMessage());}}
    @Test public void bindsOnlyExplicitOssPackageAndEnumeratesRealDirectory()throws Exception{Engine engine=new Engine();Binding context=new Binding(engine);OssTts tts=new OssTts(context,ENGINE);try{tts.await();assertEquals(1,context.binds);assertEquals(ENGINE,context.last.getPackage());assertEquals("android.intent.action.TTS_SERVICE",context.last.getAction());assertEquals(2,tts.getVoices().size());assertEquals("bn",tts.getVoices().get(0).getName());}finally{tts.close();}assertEquals(1,context.unbinds);}
    @Test public void refusedSelectedEngineNeverAttemptsDefaultFallback()throws Exception{Binding context=new Binding(new Engine());context.permit=false;OssTts tts=new OssTts(context,ENGINE);try{refused(tts::await);assertEquals(1,context.binds);assertEquals(ENGINE,context.last.getPackage());}finally{tts.close();}assertEquals(0,context.unbinds);}
    @Test public void proprietaryEngineCannotBeConstructedOrBound()throws Exception{Binding context=new Binding(new Engine());refused(()->new OssTts(context,"com.google.android.tts"));assertEquals(0,context.binds);}
    @Test public void unexpectedBoundComponentFailsBeforeAnyEngineTransaction()throws Exception{Engine engine=new Engine();Binding context=new Binding(engine);context.actual="com.google.android.tts";OssTts tts=new OssTts(context,ENGINE);try{refused(tts::await);assertEquals(0,engine.calls);}finally{tts.close();}}
    @Test public void wrongBinderDescriptorCannotReceiveSpeech()throws Exception{Binder wrong=new Binder();wrong.attachInterface(null,"not.tts");Binding context=new Binding(wrong);OssTts tts=new OssTts(context,ENGINE);try{refused(tts::await);refused(()->tts.getVoices());}finally{tts.close();}}
    @Test public void verifiedWireLoadsVoiceRatePitchAndExactUtterance()throws Exception{Engine engine=new Engine();Binding context=new Binding(engine);OssTts tts=new OssTts(context,ENGINE);try{tts.await();Voice bn=tts.getVoices().get(0);tts.load(bn);tts.speak("Real spoken reply",0,bn,1.25f,0.8f,"utterance-1");assertEquals("bn",engine.selected);assertEquals("Real spoken reply",engine.said);assertEquals("bn",engine.params.getString("voiceName"));assertEquals("ben",engine.params.getString("language"));assertEquals(125,engine.params.getInt("rate"));assertEquals(80,engine.params.getInt("pitch"));}finally{tts.close();}assertTrue(engine.stopped.await(2,TimeUnit.SECONDS));assertNull("Close must unregister the remote callback, not leak an Activity through the engine",engine.callback);}
    @Test public void actualBinderProgressCallbackAndCloseStopAreDelivered()throws Exception{Engine engine=new Engine();Binding context=new Binding(engine);OssTts tts=new OssTts(context,ENGINE);final List<String> done=new ArrayList<>();try{tts.await();tts.progress(new OssTts.Progress(){public void done(String id){done.add(id);}public void error(String id,int code){fail("Unexpected callback");}});tts.speak("Reply",0,tts.getVoices().get(0),1,1,"complete-1");engine.success();assertEquals(Arrays.asList("complete-1"),done);}finally{tts.close();}assertTrue(engine.stopped.await(2,TimeUnit.SECONDS));assertNull("Close must unregister the remote callback, not leak an Activity through the engine",engine.callback);refused(()->tts.getVoices());}
}
