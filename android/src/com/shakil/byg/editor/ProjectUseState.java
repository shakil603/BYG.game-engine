/* BYG conservative project-file lifecycle interlock. MIT. */
package com.shakil.byg.editor;
import android.app.*;
import android.content.Context;
import android.os.Bundle;
import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;

public final class ProjectUseState {
    private static final Map<Activity,Boolean> editors=new WeakHashMap<>(),workers=new WeakHashMap<>();
    private static java.lang.ref.WeakReference<Application> installedFor=new java.lang.ref.WeakReference<>(null);
    private ProjectUseState(){}
    static boolean nativeWindow(String name){return name!=null&&(name.endsWith(".GodotEditor")||name.endsWith(".GodotGame")||name.endsWith(".EmbeddedGodotGame"));}
    public static synchronized void install(Context context){
        Application app=(Application)context.getApplicationContext();if(installedFor.get()==app)return;
        app.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks(){
            public void onActivityCreated(Activity a,Bundle b){if(nativeWindow(a.getClass().getName()))synchronized(ProjectUseState.class){editors.put(a,true);}}
            public void onActivityDestroyed(Activity a){synchronized(ProjectUseState.class){editors.remove(a);}}
            public void onActivityStarted(Activity a){}public void onActivityResumed(Activity a){}public void onActivityPaused(Activity a){}public void onActivityStopped(Activity a){}public void onActivitySaveInstanceState(Activity a,Bundle b){}
        });installedFor=new java.lang.ref.WeakReference<>(app);
    }
    public static synchronized void busy(Activity owner,boolean active){if(active)workers.put(owner,true);else workers.remove(owner);}
    /** A destroyed screen is not proof its worker stopped. Keep the interlock
     * until the actual interrupted executor has terminated, not just UI stop. */
    public static void afterShutdown(Activity owner,ExecutorService executor){
        synchronized(ProjectUseState.class){if(!workers.containsKey(owner))return;}
        if(executor.isTerminated()){busy(owner,false);return;}
        Thread waiter=new Thread(()->{try{if(executor.awaitTermination(Long.MAX_VALUE,TimeUnit.NANOSECONDS))busy(owner,false);}catch(InterruptedException ignored){Thread.currentThread().interrupt();}},"BYG-ProjectWriterShutdown");waiter.setDaemon(true);waiter.start();
    }
    public static void assertIdle(Context context)throws IOException{
        install(context);
        synchronized(ProjectUseState.class){
            for(Activity a:editors.keySet())if(a!=null&&a.getApplication()==context.getApplicationContext()&&!a.isDestroyed())throw new IOException("Save and close all native editor/game windows before changing project folders. Returning to Home alone does not close the editor.");
            boolean active=false;for(Activity a:workers.keySet())if(a!=null&&a.getApplication()==context.getApplicationContext()){active=true;break;}
            if(active)throw new IOException("Stop and wait for active Chat/Agents/asset work to finish before changing project folders. No project files were moved by this check.");
        }
        // Preview/game windows use separate Android processes. Own app-task
        // inspection is deliberately conservative; no other app is inspected.
        ActivityManager manager=(ActivityManager)context.getSystemService(Context.ACTIVITY_SERVICE);
        if(manager!=null)try{for(ActivityManager.AppTask task:manager.getAppTasks()){
            ActivityManager.RecentTaskInfo info=task.getTaskInfo();if(info==null||info.numActivities<=0)continue;
            if(info.baseIntent!=null&&info.baseIntent.getComponent()!=null&&nativeWindow(info.baseIntent.getComponent().getClassName()))throw new IOException("A native editor/game task is still open. Save and close it before deleting/restoring project files.");
        }}catch(SecurityException ex){throw new IOException("Cannot verify native editor/game task state; project deletion was blocked safely.",ex);}
    }
}
