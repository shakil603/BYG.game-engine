/* BYG native reply reader. MIT. Explicit OSS Android TTS engine or approved self-hosted server. */
package com.shakil.byg.editor;
import android.app.Activity;
import android.content.*;
import android.content.pm.*;
import android.media.*;
import android.os.*;
import android.speech.tts.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public final class SpeechController {
    public interface Status{void show(String message);}
    public interface Voices{void loaded(List<SpeechProtocol.Voice> voices);}
    private final Activity activity;private final Status status;private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService worker=Executors.newSingleThreadExecutor();private volatile SpeechProtocol client;private Future<?> job;
    private volatile OssTts tts;private MediaPlayer player;private File audio;private volatile long generation;private volatile boolean closed;
    private volatile Status observer;
    public void observe(Status observer){this.observer=observer;}
    private void show(String message){status.show(message);Status visible=observer;if(visible!=null)visible.show(message);}
    public SpeechController(Activity activity,Status status){this.activity=activity;this.status=status;}
    public static List<String> installed(Context c) {
        Set<String> found=new HashSet<>();
        List<ResolveInfo> services=c.getPackageManager().queryIntentServices(new Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE),0);
        if(services!=null)for(ResolveInfo info:services)if(info.serviceInfo!=null&&info.serviceInfo.enabled)found.add(info.serviceInfo.packageName);
        List<String> out=new ArrayList<>();for(String id:SpeechProtocol.ENGINE_IDS)if(found.contains(id))out.add(id);return out;
    }
    private boolean live(long ticket){return !closed&&generation==ticket&&!activity.isFinishing()&&!activity.isDestroyed();}
    private void error(long ticket,Exception e){main.post(()->{if(live(ticket)){releasePlayer();show("Voice: "+(e.getMessage()==null?"operation failed.":e.getMessage()));}});}
    public void stop() {
        generation++;SpeechProtocol c=client;client=null;if(c!=null)new Thread(c::cancel,"BYG-SpeechStop").start();
        Future<?> current=job;job=null;if(current!=null)current.cancel(true);
        if(tts!=null){tts.close();tts=null;}releasePlayer();
    }
    private void releasePlayer(){MediaPlayer previous=player;player=null;if(previous!=null){try{previous.setOnPreparedListener(null);previous.setOnCompletionListener(null);previous.setOnErrorListener(null);previous.stop();}catch(Exception ignored){}try{previous.release();}catch(Exception ignored){}}File cached=audio;audio=null;if(cached!=null)cached.delete();}
    private void play(File temp,long ticket,CountDownLatch finished,String[] failure){
        if(!live(ticket)){temp.delete();finished.countDown();return;}releasePlayer();audio=temp;MediaPlayer created=new MediaPlayer();player=created;
        try{created.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());created.setDataSource(temp.getAbsolutePath());created.setOnCompletionListener(p->{if(player==p)releasePlayer();finished.countDown();});created.setOnErrorListener((p,what,extra)->{failure[0]="Phone audio decoder refused the TTS audio.";if(player==p)releasePlayer();finished.countDown();return true;});created.setOnPreparedListener(p->{if(!live(ticket)||player!=p){if(player==p)releasePlayer();finished.countDown();return;}try{p.start();show("Reading with your open-source TTS server. Stop from Voice.");}catch(RuntimeException e){failure[0]="Could not start the returned TTS audio.";if(player==p)releasePlayer();finished.countDown();}});created.prepareAsync();}
        catch(Exception e){failure[0]="Could not play the returned TTS audio.";if(player==created)releasePlayer();finished.countDown();}
    }
    private interface Ready{void run(OssTts engine)throws IOException;}
    private void offline(SpeechSettings.Config config,long ticket,Ready ready)throws IOException {
        List<String> engines=installed(activity);String selected=config.engine.isEmpty()?(engines.isEmpty()?"":engines.get(0)):config.engine;
        if(!engines.contains(selected))throw new IOException("Install/open eSpeak NG, RHVoice or SherpaTTS, then choose an installed voice in Voice settings. BYG never falls back to a proprietary engine.");
        OssTts engine=new OssTts(activity,selected);tts=engine;
        job=worker.submit(()->{try{engine.await();if(live(ticket))ready.run(engine);}catch(IOException|RuntimeException e){engine.close();if(tts==engine)tts=null;error(ticket,e);}});
    }
    private static List<Voice> localVoices(OssTts engine)throws IOException {
        List<Voice> available=engine.getVoices();List<Voice> out=new ArrayList<>();
        if(available!=null)for(Voice v:available)if(v!=null&&!v.isNetworkConnectionRequired())out.add(v);
        if(out.size()>SpeechProtocol.MAX_VOICES)throw new IOException("Voice list exceeds the 20,000-voice safety limit; no complete list was claimed.");
        Collections.sort(out,Comparator.comparing(v->v.getLocale().toLanguageTag()+" / "+v.getName()));
        if(out.isEmpty())throw new IOException("This engine has no installed offline voices. Open the engine app to download/activate its voice data.");return out;
    }
    public void voices(SpeechSettings.Config config,Voices callback) {
        stop();long ticket=generation;
        try {
            if(config.mode.equals("offline"))offline(config,ticket,engine->{List<SpeechProtocol.Voice> out=new ArrayList<>();for(Voice v:localVoices(engine))out.add(new SpeechProtocol.Voice(v.getName(),v.getName(),v.getLocale().toLanguageTag()));main.post(()->{if(live(ticket)){callback.loaded(out);show("Loaded all "+out.size()+" installed offline voices from the selected OSS engine.");}});});
            else {
                show("Loading the real voice directory from your open-source TTS server…");SpeechProtocol c=new SpeechProtocol();client=c;
                job=worker.submit(()->{try{List<SpeechProtocol.Voice> out=c.voices(config.base,config.local,SpeechSettings.credential(activity,config));main.post(()->{if(live(ticket)){client=null;callback.loaded(out);show("Loaded "+out.size()+" real server voices. Availability/languages depend on that engine.");}});}catch(IOException e){error(ticket,e);}});
            }
        }catch(IOException e){error(ticket,e);}
    }
    public void automatic(String reply){try{if(SpeechSettings.load(activity).automatic)speak(reply);}catch(IOException e){show("Voice: "+e.getMessage());}}
    public void speak(String reply) {
        stop();long ticket=generation;
        try {
            SpeechSettings.Config config=SpeechSettings.load(activity);String text=SpeechProtocol.readable(reply);List<String> parts=SpeechProtocol.chunks(text,3000);
            if(config.mode.equals("offline"))offline(config,ticket,engine->{
                List<Voice> voices=localVoices(engine);Voice chosen=null;
                if(!config.voice.isEmpty()){for(Voice v:voices)if(v.getName().equals(config.voice))chosen=v;if(chosen==null)throw new IOException("The selected voice is not installed anymore. Choose another voice.");}
                else {
                    String language=text.matches("(?s).*[\\u0980-\\u09ff].*")?"bn":"en";
                    for(Voice v:voices)if(v.getLocale().getLanguage().equals(language)){chosen=v;break;}
                    if(chosen==null)throw new IOException("Install/select a voice for this reply's language. BYG does not silently substitute an unrelated voice.");
                }
                engine.load(chosen);
                String last="byg-"+ticket+"-"+(parts.size()-1);
                engine.progress(new OssTts.Progress(){public void done(String id){if(last.equals(id))main.post(()->{if(live(ticket))show("Voice finished · offline open-source TTS.");});}public void error(String id,int code){SpeechController.this.error(ticket,new IOException("Offline OSS engine reported speech error "+code+"."));}});
                for(int i=0;i<parts.size();i++)engine.speak(parts.get(i),i==0?0:1,chosen,config.speed,config.pitch,"byg-"+ticket+"-"+i);
                String name=chosen.getName();main.post(()->{if(live(ticket))show("Reading with "+name+" · strictly bound offline OSS engine.");});
            });
            else {
                if(config.base.isEmpty()||config.voice.isEmpty())throw new IOException("Save your OSS TTS server, load its voices, then select a real voice first.");
                SpeechProtocol c=new SpeechProtocol();client=c;show("Sending this AI reply to your approved TTS server for speech…");
                job=worker.submit(()->{
                    try {
                        String key=SpeechSettings.credential(activity,config);
                        for(String part:parts){c.check();if(!live(ticket))return;byte[] bytes=c.audio(config.base,config.local,key,SpeechProtocol.request(config.model,config.voice,part,config.speed));c.check();File temp=File.createTempFile("byg-speech-",".audio",activity.getCacheDir());try{try(FileOutputStream out=new FileOutputStream(temp)){out.write(bytes);}CountDownLatch finished=new CountDownLatch(1);final String[] failure={""};
                            main.post(()->play(temp,ticket,finished,failure));
                            while(!finished.await(250,TimeUnit.MILLISECONDS)){c.check();if(!live(ticket))return;}
                            if(!failure[0].isEmpty())throw new IOException(failure[0]);}finally{temp.delete();}
                        }
                        main.post(()->{if(live(ticket)){client=null;show("Voice finished · your open-source TTS server.");}});
                    }catch(InterruptedException e){Thread.currentThread().interrupt();}catch(IOException e){error(ticket,e);}
                });
            }
        }catch(IOException e){error(ticket,e);}
    }
    public void close(){if(closed)return;closed=true;stop();observer=null;worker.shutdownNow();}
}
