/* Host JVM execution of real BYG AI safety/context/protocol code. MIT.
 * Test responses are fixtures, NOT a real model or a simulated in-app feature. */
import com.shakil.byg.editor.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.json.*;

public final class AiSafetyTest {
    static int passed;
    interface Work{void run()throws Exception;}
    static void ok(boolean value,String title){if(!value)throw new AssertionError(title);passed++;System.out.println("PASS "+title);}
    static void blocks(String title,Work action)throws Exception{try{action.run();}catch(IOException e){passed++;System.out.println("PASS "+title);return;}throw new AssertionError("Not blocked: "+title);}
    static byte[] bytes(String s){return s.getBytes(StandardCharsets.UTF_8);}
    static void put(File f,String s)throws Exception{f.getParentFile().mkdirs();Files.write(f.toPath(),bytes(s));}
    static String read(File f)throws Exception{return new String(Files.readAllBytes(f.toPath()),StandardCharsets.UTF_8);}
    static List<AiWorkspace.Proposal> files(String path,String data){return Arrays.asList(new AiWorkspace.Proposal(path,data));}
    static String response(String content,String finish)throws Exception{JSONObject m=new JSONObject();m.put("content",content);JSONObject c=new JSONObject();c.put("message",m);c.put("finish_reason",finish);JSONObject r=new JSONObject();r.put("choices",new JSONArray().put(c));return r.toString();}
    public static void main(String[] args)throws Exception{
        File base=new File(args[0]);base.mkdirs();File root=new File(base,"project"),store=new File(base,"private-backups");root.mkdirs();put(new File(root,"project.godot"),"config_version=5\n[application]\nconfig/name=\"Private Project\"\n");AiWorkspace w=new AiWorkspace(root); final AgentConfig cfg=new AgentConfig(AgentConfig.id(),AgentConfig.id(),"My Coder","https://model.example/v1","model","Gameplay",false,false);
        ok(cfg.name.equals("My Coder"),"Agent names are user-defined, not fixed role titles");
        ok(AgentConfig.MAX_AGENTS==20,"The custom registry is bounded to 20 agents, not a fixed eight-role list");
        ok(AgentConfig.from(cfg.json()).fingerprint().equals(cfg.fingerprint()),"Public agent configuration round-trips without a key");
        ok(AiEndpoint.normalize("https://model.example/v1///").equals("https://model.example/v1"),"HTTPS base URL is normalized");
        blocks("Missing model server is not silently replaced by a fake provider",()->AiEndpoint.normalize(""));
        blocks("Plain HTTP endpoints are refused",()->AiEndpoint.normalize("http://localhost:8000/v1"));
        blocks("URL credentials are refused",()->AiEndpoint.normalize("https://user:secret@model.example/v1"));
        blocks("Query-string credentials are refused",()->AiEndpoint.normalize("https://model.example/v1?key=secret"));
        blocks("URL fragments are refused",()->AiEndpoint.normalize("https://model.example/v1#fragment"));
        blocks("Ambiguous dot path is refused",()->AiEndpoint.normalize("https://model.example/x/../v1"));
        blocks("Full chat endpoint must not be used as a base",()->AiEndpoint.normalize("https://model.example/v1/chat/completions"));
        blocks("Invalid port is refused",()->AiEndpoint.normalize("https://model.example:99999/v1"));
        ok(AiEndpoint.model("community/model:instruct-v1").equals("community/model:instruct-v1"),"Open-source server model identifiers can include repository/tag notation");
        blocks("Invalid model identifier is refused",()->AiEndpoint.model("model\r\nInjected"));
        blocks("Header-injection API key is refused",()->AiEndpoint.key("secret\r\nInjected: true"));
        for(String p:new String[]{"../out.gd","/absolute.gd","scripts/../../out.gd","scripts//out.gd","scripts/.hidden.gd","addons/plugin.gd","android/build.gd","keys/private.txt","secret.txt","credentials.json","other.godot","mesh.glb","image.png","scripts\\out.gd","a.gd/../b.gd"})blocks("Unsafe/protected path refused: "+p,()->AiWorkspace.path(p));
        Path outside=new File(base,"outside").toPath();Files.createDirectories(outside);Files.createSymbolicLink(new File(root,"linked").toPath(),outside);
        blocks("Symlink directory cannot escape the project",()->w.resolve("linked/out.gd"));
        put(new File(base,"outside.gd"),"outside");Files.createSymbolicLink(new File(root,"alias.gd").toPath(),new File(base,"outside.gd").toPath());blocks("Symlink file is refused",()->w.resolve("alias.gd"));
        Map<String,String> none=Collections.emptyMap();
        blocks("Empty change set is refused",()->w.prepare(Collections.emptyList(),none));
        blocks("Duplicate/case-folded paths are refused",()->w.prepare(Arrays.asList(new AiWorkspace.Proposal("a.gd","one"),new AiWorkspace.Proposal("A.gd","two")),none));
        blocks("NUL/binary content is refused",()->w.prepare(files("a.gd","bad\0data"),none));
        blocks("Oversized single proposal is refused",()->w.prepare(files("a.gd",String.join("",Collections.nCopies(65537,"x"))),none));
        List<AiWorkspace.Proposal> tooMany=new ArrayList<>();for(int i=0;i<7;i++)tooMany.add(new AiWorkspace.Proposal("f"+i+".gd","x"));blocks("More than six proposals are refused",()->w.prepare(tooMany,none));
        List<AiWorkspace.Proposal> tooLarge=new ArrayList<>();for(int i=0;i<5;i++)tooLarge.add(new AiWorkspace.Proposal("big"+i+".gd",String.join("",Collections.nCopies(60000,"x"))));blocks("Aggregate proposal size is bounded",()->w.prepare(tooLarge,none));
        for(String s:new String[]{"@tool\nextends Node","extends EditorPlugin","extends EditorScript","static func _static_init(): pass","preload(\"thing.gdextension\")"})blocks("Editor-executed/native extension marker refused",()->w.prepare(files("a.gd",s),none));
        blocks("SVG script is refused",()->w.prepare(files("art/a.svg","<svg><script>bad</script></svg>"),none));
        blocks("SVG external reference is refused",()->w.prepare(files("art/a.svg","<svg><image href=\"https://remote/secret\"/></svg>"),none));
        blocks("SVG entity declaration is refused",()->w.prepare(files("art/a.svg","<!DOCTYPE svg [<!ENTITY x SYSTEM 'file:///private'>]><svg/>"),none));
        ok(w.prepare(files("art/a.svg","<svg xmlns=\"http://www.w3.org/2000/svg\"><path d=\"M0 0L1 1\"/></svg>"),none).files.size()==1,"Original simple SVG art is accepted as text");
        File existing=new File(root,"scripts/player.gd");put(existing,"extends Node2D\nvar speed = 1\n");
        blocks("Blind overwrite of an unshared existing file is refused",()->w.prepare(files("scripts/player.gd","replacement"),none));
        AiContext.Snapshot empty=AiContext.capture(w,false,Collections.emptyList());ok(empty.hashes.isEmpty()&&!empty.json.contains("Private Project")&&!empty.json.contains("player.gd"),"No file names or contents are uploaded by default");
        AiContext.Snapshot snap=AiContext.capture(w,false,Arrays.asList("scripts/player.gd"));ok(snap.json.contains("var speed")&&snap.hashes.containsKey("scripts/player.gd"),"Only explicitly selected full text is captured and hashed");
        blocks("Duplicate context selections are refused",()->AiContext.capture(w,false,Arrays.asList("scripts/player.gd","scripts/player.gd")));
        blocks("Context without a selected project is refused",()->AiContext.capture(null,true,Collections.emptyList()));
        put(new File(root,"secrets.json"),"do not upload");put(new File(root,".env"),"do not upload");put(new File(root,"addons/plugin.gd"),"do not upload");
        AiContext.Snapshot manifest=AiContext.capture(w,true,Collections.emptyList());ok(manifest.json.contains("player.gd")&&!manifest.json.contains("secrets.json")&&!manifest.json.contains("addons")&&!manifest.json.contains(".env")&&!manifest.json.contains("linked"),"Opt-in name manifest omits hidden/private/addon/symlink data");
        blocks("Protected secret text cannot be selected",()->AiContext.capture(w,false,Arrays.asList("secrets.json")));
        put(new File(root,"large.txt"),String.join("",Collections.nCopies(24577,"x")));blocks("Selected context is bounded per file",()->AiContext.capture(w,false,Arrays.asList("large.txt")));
        Files.write(new File(root,"invalid.txt").toPath(),new byte[]{(byte)0xff});blocks("Invalid UTF-8 context is refused",()->AiContext.capture(w,false,Arrays.asList("invalid.txt")));
        AiWorkspace.Draft draft=w.prepare(Arrays.asList(new AiWorkspace.Proposal("scripts/player.gd","extends Node2D\nvar speed = 2\n"),new AiWorkspace.Proposal("scripts/new.gd","extends Node\n")),snap.hashes);
        ok(w.review(draft).contains("--- BEFORE ---")&&w.review(draft).contains("--- AFTER ---"),"Review exposes complete before and after text");
        blocks("Private backups may not be placed in the project",()->w.apply(draft,new File(root,"backups")));
        AiWorkspace.Batch batch=w.apply(draft,store);ok(read(existing).contains("speed = 2")&&new File(root,"scripts/new.gd").isFile(),"Approved batch actually writes Godot text files");
        ok(new File(batch.folder,"0.before").isFile()&&!batch.folder.getPath().startsWith(root.getPath()),"Original bytes and journal are retained outside the project");
        AiWorkspace.Batch loaded=w.load(store,batch.id());w.restore(loaded);ok(read(existing).contains("speed = 1")&&!new File(root,"scripts/new.gd").exists(),"Persisted undo restores originals and removes only generated new files");
        blocks("Restored batch cannot be restored twice",()->w.restore(loaded));
        AiWorkspace.Draft stale=w.prepare(files("scripts/player.gd","replacement"),snap.hashes);put(existing,"user saved a new version\n");blocks("Pre-apply hash conflict preserves the user's new version",()->w.apply(stale,store));ok(read(existing).startsWith("user saved"),"Conflicting user edits remain byte-preserved");
        put(existing,"original\n");Map<String,String> h=new HashMap<>();h.put("scripts/player.gd",AiWorkspace.hash(bytes("original\n")));
        AiWorkspace.Draft both=w.prepare(Arrays.asList(new AiWorkspace.Proposal("first.gd","new"),new AiWorkspace.Proposal("scripts/player.gd","changed")),h);put(existing,"later\n");blocks("Whole-batch preflight catches a later-file conflict",()->w.apply(both,store));ok(!new File(root,"first.gd").exists(),"Preflight conflict writes no earlier proposal");
        put(existing,"original\n");AiWorkspace.Batch undoBatch=w.apply(w.prepare(Arrays.asList(new AiWorkspace.Proposal("scripts/player.gd","generated"),new AiWorkspace.Proposal("retained.gd","generated")),h),store);put(existing,"user edit after apply\n");blocks("Undo refuses to overwrite later edits",()->w.restore(undoBatch));ok(new File(root,"retained.gd").isFile()&&read(existing).startsWith("user edit"),"Undo conflict touches neither generated nor user-edited files");
        blocks("Path traversal cannot select a backup journal",()->w.load(store,"../bad"));
        String request=AiProtocol.request(cfg,AiProtocol.Stage.WORK,"Write a player script",snap,new JSONObject());JSONObject req=new JSONObject(request);ok(req.getJSONArray("messages").length()==2&&!req.getBoolean("stream")&&req.getString("model").equals("model"),"Chat request has role instructions and one bounded context message");
        ok(!request.contains(root.getCanonicalPath()),"Absolute private project path is never included automatically");
        blocks("Empty user request is refused",()->AiProtocol.request(cfg,AiProtocol.Stage.PLAN,"",empty,new JSONObject()));
        String plan="{\"summary\":\"Create a script\",\"files\":[{\"path\":\"new.gd\",\"content\":\"extends Node\\n\"}],\"notes\":\"Inspect before running.\"}";
        AiProtocol.Answer parsed=AiProtocol.parse(response(plan,"stop"),AiProtocol.Stage.WORK);ok(parsed.structured&&parsed.files.size()==1&&parsed.display().contains("not applied"),"Valid structured answer becomes proposals, not immediate side effects");
        ok(AiProtocol.parse(response("A plain explanation","stop"),AiProtocol.Stage.PLAN).files.isEmpty(),"Unstructured model prose is read-only");
        ok(AiProtocol.parse(response(plan,"length"),AiProtocol.Stage.WORK).files.isEmpty(),"Token-truncated response can never be applied");
        blocks("Planner stage cannot return writable files",()->AiProtocol.parse(response(plan,"stop"),AiProtocol.Stage.PLAN));
        blocks("Unknown command operations are refused",()->AiProtocol.parse(response("{\"summary\":\"x\",\"files\":[],\"command\":\"rm -rf\"}","stop"),AiProtocol.Stage.WORK));
        blocks("Delete operations are refused",()->AiProtocol.parse(response("{\"summary\":\"x\",\"files\":[{\"path\":\"a.gd\",\"delete\":true}],\"notes\":\"\"}","stop"),AiProtocol.Stage.WORK));
        blocks("Response schema requires text contents",()->AiProtocol.parse(response("{\"summary\":\"x\",\"files\":[{\"path\":\"a.gd\",\"content\":42}]}","stop"),AiProtocol.Stage.WORK));
        blocks("Response cannot propose external paths",()->AiProtocol.parse(response(plan.replace("new.gd","../outside.gd"),"stop"),AiProtocol.Stage.WORK));
        JSONObject toolMessage=new JSONObject();toolMessage.put("content","text");toolMessage.put("tool_calls",new JSONArray().put(new JSONObject().put("name","shell")));JSONObject t=new JSONObject().put("choices",new JSONArray().put(new JSONObject().put("message",toolMessage)));blocks("Native/shell tool calls are never executed",()->AiProtocol.parse(t.toString(),AiProtocol.Stage.WORK));
        ok(!new File(base,"outside.gd").getPath().equals(existing.getPath())&&read(new File(base,"outside.gd")).equals("outside"),"All external test files remained unchanged");
        System.out.println("AI_SAFETY_CHECKS "+passed);
    }
}
