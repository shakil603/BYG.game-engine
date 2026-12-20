/* BYG strict open-source Android TTS client. MIT.
 * Wire compatibility: AOSP ITextToSpeechService/ITextToSpeechCallback, Apache-2.0.
 * Uses public Binder/Parcel/Voice APIs, no reflection/non-SDK Java calls.
 * Binds ONE selected package, never Android TextToSpeech's proprietary/default fallback.
 * Service method order was checked against Android 7, 14 and current AOSP; changes fail closed. */
package com.shakil.byg.editor;
import android.content.*;
import android.os.*;
import android.speech.tts.Voice;
import android.text.TextUtils;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;

public final class OssTts {
    public interface Progress{void done(String id);void error(String id,int code);}
    static final String SERVICE="android.speech.tts.ITextToSpeechService",CALLBACK="android.speech.tts.ITextToSpeechCallback";
    private final Context context;private final String selected;private final IBinder caller=new Binder();private final CountDownLatch ready=new CountDownLatch(1);
    private volatile IBinder service;private volatile String failure="";private volatile boolean closed,bound,verified;private volatile Progress progress;
    private final ServiceConnection connection=new ServiceConnection(){
        public void onServiceConnected(ComponentName name,IBinder binder){if(closed){ready.countDown();return;}if(!selected.equals(name.getPackageName()))failure="Unexpected TTS package was refused.";else service=binder;ready.countDown();}
        public void onServiceDisconnected(ComponentName name){service=null;failure="Selected OSS speech engine disconnected.";ready.countDown();Progress p=progress;if(p!=null)p.error("",-4);}
        public void onNullBinding(ComponentName name){failure="Selected OSS engine did not expose a usable TTS service.";ready.countDown();}
        public void onBindingDied(ComponentName name){onServiceDisconnected(name);}
    };
    private final Binder callback=new Binder(){
        @Override protected boolean onTransact(int code,Parcel data,Parcel reply,int flags)throws RemoteException {
            if(code==IBinder.INTERFACE_TRANSACTION){if(reply!=null)reply.writeString(CALLBACK);return true;}
            if(code>=1&&code<=7){data.enforceInterface(CALLBACK);String id=data.readString();Progress p=progress;if(p!=null&&!closed){if(code==2)p.done(id);else if(code==4)p.error(id,data.readInt());}return true;}
            return super.onTransact(code,data,reply,flags);
        }
    };
    public OssTts(Context context,String selected)throws IOException {
        boolean known=false;for(String id:SpeechProtocol.ENGINE_IDS)if(id.equals(selected))known=true;if(!known)throw new IOException("Only an explicitly supported OSS TTS engine can be bound.");
        this.context=context;this.selected=selected;
        try{bound=context.bindService(new Intent("android.intent.action.TTS_SERVICE").setPackage(selected),connection,Context.BIND_AUTO_CREATE);if(!bound){failure="Selected OSS TTS service could not be bound. No default/proprietary fallback was attempted.";ready.countDown();}}
        catch(SecurityException e){failure="Android did not permit binding to this OSS TTS engine. Open/install its official app first.";ready.countDown();}
    }
    private void available()throws IOException {if(closed||Thread.currentThread().isInterrupted())throw new IOException("Speech stopped.");if(!failure.isEmpty())throw new IOException(failure);if(service==null)throw new IOException("Open-source speech engine is not connected.");}
    public void await()throws IOException {
        try{if(!ready.await(15,TimeUnit.SECONDS))throw new IOException("OSS TTS engine did not connect within 15 seconds. No fallback was used.");available();if(!SERVICE.equals(service.getInterfaceDescriptor()))throw new IOException("The selected service does not implement Android TTS.");verified=true;setCallback();}
        catch(InterruptedException e){Thread.currentThread().interrupt();throw new IOException("Speech stopped.");}catch(RemoteException e){throw new IOException("OSS TTS service could not be verified.");}
    }
    private interface Writer{void write(Parcel data);}
    private Parcel exchange(int method,Writer writer)throws IOException {
        available();if(!verified)throw new IOException("The exact OSS TTS service has not been verified.");Parcel data=Parcel.obtain(),reply=Parcel.obtain();boolean success=false;
        try{data.writeInterfaceToken(SERVICE);writer.write(data);if(!service.transact(method,data,reply,0))throw new IOException("OSS engine does not support this TTS protocol operation.");reply.readException();success=true;return reply;}
        catch(RemoteException|RuntimeException e){throw new IOException("OSS TTS engine call failed. No different engine was substituted.");}
        finally{data.recycle();if(!success)reply.recycle();}
    }
    private void setCallback()throws IOException {Parcel reply=exchange(12,data->{data.writeStrongBinder(caller);data.writeStrongBinder(callback);});reply.recycle();}
    public List<Voice> getVoices()throws IOException {Parcel reply=exchange(13,data->{});try{List<Voice> result=reply.createTypedArrayList(Voice.CREATOR);if(result==null)return Collections.emptyList();if(result.size()>SpeechProtocol.MAX_VOICES)throw new IOException("Voice list exceeds 20,000 entries; no complete list was claimed.");return result;}catch(RuntimeException e){throw new IOException("Invalid OSS voice directory.");}finally{reply.recycle();}}
    public void progress(Progress listener){progress=listener;}
    public void load(Voice voice)throws IOException {Parcel reply=exchange(14,data->{data.writeStrongBinder(caller);data.writeString(voice.getName());});try{if(reply.readInt()!=0)throw new IOException("Selected OSS voice could not be loaded. Install its voice data first.");}finally{reply.recycle();}}
    private static String isoLanguage(Locale locale){try{return locale.getISO3Language();}catch(MissingResourceException e){return locale.getLanguage();}}
    private static String isoCountry(Locale locale){try{return locale.getISO3Country();}catch(MissingResourceException e){return locale.getCountry();}}
    public void speak(String text,int queue,Voice voice,float rate,float pitch,String id)throws IOException {
        Bundle params=new Bundle();params.putString("voiceName",voice.getName());params.putString("language",isoLanguage(voice.getLocale()));params.putString("country",isoCountry(voice.getLocale()));params.putString("variant",voice.getLocale().getVariant());params.putInt("rate",Math.round(100*rate));params.putInt("pitch",Math.round(100*pitch));params.putFloat("volume",1);params.putInt("streamType",3);
        Parcel reply=exchange(1,data->{data.writeStrongBinder(caller);data.writeInt(1);TextUtils.writeToParcel(text,data,0);data.writeInt(queue);data.writeInt(1);params.writeToParcel(data,0);data.writeString(id);});try{if(reply.readInt()!=0)throw new IOException("OSS engine refused this utterance.");}finally{reply.recycle();}
    }
    public void close(){if(closed)return;closed=true;ready.countDown();IBinder binder=service;service=null;progress=null;
        if(binder!=null&&verified)new Thread(()->{for(int method:new int[]{12,6}){Parcel data=Parcel.obtain(),reply=Parcel.obtain();try{data.writeInterfaceToken(SERVICE);data.writeStrongBinder(caller);if(method==12)data.writeStrongBinder(null);binder.transact(method,data,reply,0);}catch(Exception ignored){}finally{data.recycle();reply.recycle();}}},"BYG-OSS-TtsStop").start();
        if(bound){bound=false;try{context.unbindService(connection);}catch(IllegalArgumentException ignored){}}
    }
}
