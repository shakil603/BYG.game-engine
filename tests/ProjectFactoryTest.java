import com.shakil.byg.editor.ProjectFactory;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

public final class ProjectFactoryTest {
    private static int passed;
    private static void check(boolean condition,String name){if(!condition)throw new AssertionError(name);passed++;System.out.println("PASS "+name);}
    private static String read(File file)throws Exception{return new String(Files.readAllBytes(file.toPath()),StandardCharsets.UTF_8);}
    public static void main(String[] args)throws Exception{
        File root=new File(args[0]);root.mkdirs();String icon=read(new File(args[1]));
        check(!ProjectFactory.safeFolder("../../My Game").contains("/"),"folder traversal is removed");
        check(!ProjectFactory.safeFolder("...").equals(".."),"empty/dot names have a safe fallback");
        check(ProjectFactory.safeFolder("আমার গেম").contains("আমার"),"Unicode project names are supported");
        check(ProjectFactory.quote("x\"\\\ny").equals("x\\\"\\\\\\ny"),"project names are escaped for Godot configuration");
        boolean rejected=false;try{ProjectFactory.create(root,"  ",false,icon);}catch(IOException expected){rejected=true;}check(rejected,"empty titles are rejected");
        File two=ProjectFactory.create(root,"Native 2D",false,icon),three=ProjectFactory.create(root,"Native 3D",true,icon);
        check(read(new File(two,"scenes/Main.tscn")).contains("type=\"Node2D\""),"2D projects contain a genuine empty Node2D scene");
        check(read(new File(three,"scenes/Main.tscn")).contains("type=\"Node3D\""),"3D projects contain a genuine empty Node3D scene");
        check(read(new File(two,"project.godot")).contains("config_version=5"),"projects use the real Godot resource/project format");
        check(read(new File(three,"project.godot")).contains("gl_compatibility"),"mobile-friendly native renderer is the default");
        check(read(new File(two,"project.godot")).contains("boot_splash/show_image=false"),"new games have no mandatory engine splash");
        check(!read(new File(two,"scenes/Main.tscn")).contains("script ="),"no sample gameplay script is injected");
        try(Stream<java.nio.file.Path> paths=Files.walk(two.toPath())){check(paths.filter(Files::isRegularFile).count()==5,"empty project contains only the five required/authored files");}
        String original=read(new File(two,"project.godot"));File duplicate=ProjectFactory.create(root,"Native 2D",false,icon);
        check(!duplicate.equals(two)&&read(new File(two,"project.godot")).equals(original),"existing work is never overwritten");
        try(Stream<java.nio.file.Path> paths=Files.walk(two.toPath())){check(paths.noneMatch(p->p.toString().endsWith(".gd")||p.toString().endsWith(".glb")||p.toString().endsWith(".pck")),"no demo code, models or game packs are created");}
        File unicode=ProjectFactory.create(root,"বাংলা \"প্রজেক্ট\"",true,icon);
        check(unicode.getName().contains("প্রজেক্ট"),"Bengali combining vowel marks survive folder creation");
        check(read(new File(unicode,"project.godot")).contains("\\\"প্রজেক্ট\\\""),"Bengali titles and quotes are written safely");
        rejected=false;try{ProjectFactory.create(root,new String(new char[81]).replace('\0','x'),false,icon);}catch(IOException expected){rejected=true;}check(rejected,"oversized project names are rejected without partial project creation");
        String astral=new String(Character.toChars(0x20000));String longFolder=new String(new char[70]).replace("\0",astral);
        check(ProjectFactory.safeFolder(longFolder).codePointCount(0,ProjectFactory.safeFolder(longFolder).length())==60,"long Unicode folder names are truncated on code point boundaries");
        System.out.println("RESULT "+passed+" passed");
        System.out.println("PROJECT_2D "+two.getCanonicalPath());System.out.println("PROJECT_3D "+three.getCanonicalPath());System.out.println("PROJECT_UNICODE "+unicode.getCanonicalPath());
    }
}
