/* Host-JVM policy regression tests; no Android lifecycle/GPU execution claim. MIT. */
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import com.shakil.byg.editor.EditorLoadingState;
import com.shakil.byg.editor.BygBrand;

public final class EditorLoadingStateTest {
    private static int checks;
    private static void check(boolean ok,String name) { if(!ok) throw new AssertionError(name);checks++;System.out.println("PASS "+name); }
    private static EditorLoadingState editor() { EditorLoadingState s=new EditorLoadingState();if(!s.bindHost(EditorLoadingState.EDITOR_ACTIVITY))throw new AssertionError();return s; }
    public static void main(String[] args) throws Exception {
        check(BygBrand.OWNER_NAME.equals("SHAKIL"),"Owner name is exactly SHAKIL");
        check(BygBrand.OWNER_ROLE.equals("OWNER & DEVELOPER"),"Owner/developer credit is exactly English user copy");
        check(BygBrand.LOADING_TEXT.equals("LOADING EDITOR…")&&BygBrand.SETUP_TEXT.equals("PREPARING EDITOR…"),"Both loading status messages are English");
        EditorLoadingState s=new EditorLoadingState();
        check(!s.bindHost(null),"Null host cannot receive editor loading UI");
        for(String host:new String[]{"com.shakil.byg.editor.BygHomeActivity","org.godotengine.editor.GodotGame","org.godotengine.editor.GodotEmbeddedGame","org.godotengine.editor.GodotXRGame","org.godotengine.editor.GodotEditorFake"}) {
            EditorLoadingState game=new EditorLoadingState();boolean shown=game.bindHost(host);game.mainLoopStarted();
            boolean done=false;for(int i=0;i<10;i++)done|=game.renderedFrame();
            check(!shown&&!game.shouldShow()&&!done,"No overlay/completion in non-editor host: "+host);
        }
        s=editor();check(s.shouldShow(),"Real pinned editor host shows loading UI");
        boolean premature=false;for(int i=0;i<100;i++)premature|=s.renderedFrame();
        check(!premature&&s.shouldShow(),"Frames before actual main-loop startup never dismiss loading UI");
        s.mainLoopStarted();check(s.shouldShow(),"Main-loop callback alone is not a rendered frame");
        check(!s.renderedFrame()&&s.shouldShow(),"First rendered frame keeps loading UI until a second actual frame");
        check(s.renderedFrame()&&!s.shouldShow(),"Second rendered frame completes immediately without timer or percentage");
        boolean twice=false;for(int i=0;i<100;i++)twice|=s.renderedFrame();
        check(!twice,"Completion is emitted once only");
        s.mainLoopStarted();check(!s.renderedFrame(),"Duplicate startup callback cannot reactivate a completed overlay");
        s=editor();s.destroy();s.mainLoopStarted();check(!s.shouldShow()&&!s.renderedFrame(),"Destroy before startup prevents stale UI callbacks");
        s=editor();s.mainLoopStarted();s.renderedFrame();s.destroy();check(!s.shouldShow()&&!s.renderedFrame(),"Destroy between frames prevents deferred fade");
        s=new EditorLoadingState();s.mainLoopStarted();check(s.bindHost(EditorLoadingState.EDITOR_ACTIVITY)&&!s.renderedFrame()&&s.renderedFrame(),"Early main-loop callback is safely retained until editor host binds");
        final EditorLoadingState concurrent=editor();concurrent.mainLoopStarted();
        AtomicInteger completions=new AtomicInteger();CountDownLatch ready=new CountDownLatch(8),go=new CountDownLatch(1);Thread[] threads=new Thread[8];
        for(int i=0;i<threads.length;i++){threads[i]=new Thread(()->{ready.countDown();try{go.await();}catch(InterruptedException e){throw new RuntimeException(e);}for(int j=0;j<1000;j++)if(concurrent.renderedFrame())completions.incrementAndGet();});threads[i].start();}
        ready.await();go.countDown();for(Thread t:threads)t.join();
        check(completions.get()==1&&!concurrent.shouldShow(),"Concurrent renderer callbacks deliver exactly one completion");
        System.out.println("LOADING_POLICY_CHECKS "+checks);
    }
}
