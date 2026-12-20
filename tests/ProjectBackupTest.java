import com.shakil.byg.editor.ProjectBackup;
import com.shakil.byg.editor.ProjectFactory;
import java.io.File;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import java.util.zip.ZipEntry;
import java.io.ByteArrayInputStream;

public final class ProjectBackupTest {
    private static int passed;
    private static void check(boolean condition,String name){if(!condition)throw new AssertionError(name);passed++;System.out.println("PASS "+name);}
    private static void write(File file,String value)throws Exception{file.getParentFile().mkdirs();Files.write(file.toPath(),value.getBytes(StandardCharsets.UTF_8));}
    public static void main(String[]args)throws Exception{
        File base=new File(args[0]);base.mkdirs();File project=ProjectFactory.create(base,"Backup Safety",false,"<svg/>");
        write(new File(project,"scripts/player.gd"),"extends Node2D\n");
        write(new File(project,".godot/imported/cached.bin"),"CACHE");write(new File(project,".git/config"),"GIT");write(new File(project,".android/cache.bin"),"CACHE");
        for(String name:new String[]{"export_credentials.cfg","signing/release.keystore","signing/user.jks","signing/PRIVATE.P12","signing/private.pfx"})write(new File(project,name),"SECRET");
        File outside=new File(base,"outside-secret.txt");write(outside,"OUTSIDE");
        Files.createSymbolicLink(new File(project,"outside-link").toPath(),outside.toPath());
        Files.createSymbolicLink(new File(project,"scenes/cycle").toPath(),new File(project,"scenes").toPath());
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();try(ZipOutputStream zip=new ZipOutputStream(bytes)){ProjectBackup.write(project,zip);}
        Map<String,String> entries=new HashMap<>();try(ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(bytes.toByteArray()))){ZipEntry e;byte[]buffer=new byte[8192];while((e=zip.getNextEntry())!=null){ByteArrayOutputStream data=new ByteArrayOutputStream();int n;while((n=zip.read(buffer))!=-1)data.write(buffer,0,n);entries.put(e.getName(),new String(data.toByteArray(),StandardCharsets.UTF_8));}}
        String prefix=project.getName()+"/";
        check(entries.containsKey(prefix+"project.godot"),"real project configuration is backed up");
        check(entries.containsKey(prefix+"scenes/Main.tscn"),"native scene files are backed up");
        check(entries.get(prefix+"scripts/player.gd").equals("extends Node2D\n"),"user-authored source contents are preserved");
        check(entries.keySet().stream().noneMatch(n->n.contains("/.godot/")||n.contains("/.git/")||n.contains("/.android/")),"rebuildable caches and VCS private data are omitted");
        check(entries.values().stream().noneMatch(v->v.equals("SECRET")),"signing credentials and export secrets are omitted case-insensitively");
        check(entries.values().stream().noneMatch(v->v.equals("OUTSIDE")),"symlinks cannot leak files outside the project");
        check(entries.keySet().stream().noneMatch(n->n.contains("cycle")),"in-project symlink cycles are not followed");
        check(entries.keySet().stream().allMatch(n->n.startsWith(prefix)&&!n.contains("../")),"ZIP paths remain inside one project root");
        check(entries.size()==6,"all and only expected project source files are included");
        check(ProjectBackup.MAX_FILES==50000&&ProjectBackup.MAX_BYTES==2147483648L,"mobile backup limits are explicit");
        System.out.println("RESULT "+passed+" passed");
    }
}
