package com.shakil.byg.editor;
import java.io.*;import java.nio.charset.StandardCharsets;import java.nio.file.Files;import java.util.*;import java.util.zip.*;
import org.apache.commons.compress.archivers.tar.*;import org.apache.commons.compress.archivers.sevenz.*;

/** Real ZIP/7z/TAR/GZIP filesystem tests, not simulated extraction results. */
public final class ArchiveFormatsTest {
 static int passed;interface Work{void run()throws Exception;}
 static void ok(boolean value,String text){if(!value)throw new AssertionError(text);passed++;System.out.println("PASS "+text);}
 static void blocked(String text,Work action)throws Exception{try{action.run();throw new AssertionError(text);}catch(IOException expected){ok(true,text);}}
 static File put(File parent,String name,byte[] bytes)throws Exception{File f=new File(parent,name);Files.write(f.toPath(),bytes);return f;}
 static byte[] bytes(String text){return text.getBytes(StandardCharsets.UTF_8);}
 static String text(File f)throws Exception{return new String(Files.readAllBytes(f.toPath()),StandardCharsets.UTF_8);}
 static byte[] zip(String[] names,String[] data)throws Exception{ByteArrayOutputStream raw=new ByteArrayOutputStream();try(ZipOutputStream z=new ZipOutputStream(raw)){for(int i=0;i<names.length;i++){z.putNextEntry(new ZipEntry(names[i]));z.write(bytes(data[i]));z.closeEntry();}}return raw.toByteArray();}
 static byte[] tar(String name,String content,boolean link)throws Exception{ByteArrayOutputStream raw=new ByteArrayOutputStream();try(TarArchiveOutputStream out=new TarArchiveOutputStream(raw)){TarArchiveEntry e=link?new TarArchiveEntry(name,TarConstants.LF_SYMLINK):new TarArchiveEntry(name);if(link)e.setLinkName("../../outside");else e.setSize(bytes(content).length);out.putArchiveEntry(e);if(!link)out.write(bytes(content));out.closeArchiveEntry();}return raw.toByteArray();}
 static byte[] gzip(byte[] value)throws Exception{ByteArrayOutputStream b=new ByteArrayOutputStream();try(GZIPOutputStream out=new GZIPOutputStream(b)){out.write(value);}return b.toByteArray();}
 public static void main(String[] args)throws Exception{
  File root=new File(args[0]);root.mkdirs();File imports=new File(root,"Imports");imports.mkdir();
  File z=put(root,"normal.zip",zip(new String[]{"images/icon.svg","scripts/test.gd"},new String[]{"<svg/>","extends Node2D\n"}));
  ArchiveIO.Result normal=ArchiveIO.extract(z,imports,"Assets");ok(normal.files==2&&normal.kind.equals("ZIP"),"ordinary asset ZIP extracts actual files without a BYG manifest");ok(text(new File(normal.folder,"scripts/test.gd")).contains("Node2D"),"script bytes are copied unchanged, not executed");
  ArchiveIO.Result duplicate=ArchiveIO.extract(z,imports,"Assets");ok(!duplicate.folder.equals(normal.folder)&&normal.folder.isDirectory(),"repeat extraction uses a separate collision-safe folder");
  blocked("ZIP traversal is refused",()->ArchiveIO.extract(put(root,"traversal.zip",zip(new String[]{"../outside"},new String[]{"bad"})),imports,"Unsafe"));ok(!new File(root,"outside").exists(),"traversal writes nothing outside the destination");
  blocked("ZIP absolute paths are refused",()->ArchiveIO.extract(put(root,"absolute.zip",zip(new String[]{"/outside"},new String[]{"bad"})),imports,"Unsafe"));
  blocked("ZIP backslash paths are refused",()->ArchiveIO.extract(put(root,"backslash.zip",zip(new String[]{"folder\\outside"},new String[]{"bad"})),imports,"Unsafe"));
  blocked("ZIP drive/ADS paths are refused",()->ArchiveIO.extract(put(root,"drive.zip",zip(new String[]{"C:/outside"},new String[]{"bad"})),imports,"Unsafe"));
  blocked("case-conflicting ZIP names are refused",()->ArchiveIO.extract(put(root,"case.zip",zip(new String[]{"A.txt","a.txt"},new String[]{"1","2"})),imports,"Unsafe"));
  blocked("Unicode-normalization collisions are refused",()->ArchiveIO.extract(put(root,"unicode.zip",zip(new String[]{"caf\u00e9.txt","cafe\u0301.txt"},new String[]{"1","2"})),imports,"Unsafe"));
  blocked("signing credentials are refused",()->ArchiveIO.extract(put(root,"credentials.zip",zip(new String[]{"keys/release.p12"},new String[]{"secret"})),imports,"Unsafe"));
  File cacheZip=put(root,"cache.zip",zip(new String[]{".godot/cache.bin","__MACOSX/._file","Main.tscn"},new String[]{"cache","cache","[gd_scene format=3]\n"}));ArchiveIO.Result cleaned=ArchiveIO.extract(cacheZip,imports,"Clean");ok(cleaned.files==1&&cleaned.skipped==2&&!new File(cleaned.folder,".godot").exists(),"cache and OS metadata are skipped without rejecting ordinary project files");
  byte[] encrypted=zip(new String[]{"test.txt"},new String[]{"safe"});encrypted[6]|=1;blocked("encrypted ZIP gives a real error",()->ArchiveIO.extract(put(root,"encrypted.zip",encrypted),imports,"Unsafe"));
  ArchiveIO.Result tar=ArchiveIO.extract(put(root,"data.tar",tar("folder/readme.txt","actual TAR data",false)),imports,"Tar");ok(tar.kind.equals("TAR")&&text(new File(tar.folder,"folder/readme.txt")).equals("actual TAR data"),"TAR decodes actual file content");
  ArchiveIO.Result tgz=ArchiveIO.extract(put(root,"data.tgz",gzip(tar("nested/source.gd","extends Node\n",false))),imports,"TGZ");ok(tgz.kind.equals("TAR/GZ")&&tgz.files==1,"TAR.GZ/TGZ is detected by real compressed data");
  ArchiveIO.Result gz=ArchiveIO.extract(put(root,"text.gz",gzip(bytes("single GZIP file"))),imports,"note.txt.gz");ok(gz.kind.equals("GZIP")&&text(new File(gz.folder,"note.txt")).equals("single GZIP file"),"single-file GZIP is separate from TAR/GZ");
  blocked("TAR symlinks are refused",()->ArchiveIO.extract(put(root,"link.tar",tar("link","",true)),imports,"Unsafe"));
  blocked("TAR traversal is refused",()->ArchiveIO.extract(put(root,"escape.tar",tar("../outside","bad",false)),imports,"Unsafe"));
  TarArchiveEntry oversized=new TarArchiveEntry("huge.bin");oversized.setSize(ArchiveIO.MAX_FILE+1);byte[] huge=new byte[1536];oversized.writeEntryHeader(huge);blocked("declared oversize TAR is blocked before expansion",()->ArchiveIO.extract(put(root,"huge.tar",huge),imports,"Unsafe"));
  File seven=new File(root,"actual.7z");try(SevenZOutputFile out=new SevenZOutputFile(seven)){SevenZArchiveEntry e=new SevenZArchiveEntry();e.setName("real.txt");e.setSize(7);out.putArchiveEntry(e);out.write(bytes("seven-z"));out.closeArchiveEntry();}ArchiveIO.Result s=ArchiveIO.extract(seven,imports,"Seven");ok(s.kind.equals("7z")&&text(new File(s.folder,"real.txt")).equals("seven-z"),"7z OSS LZMA decoding produces real bytes");
  File badSeven=new File(root,"escape.7z");try(SevenZOutputFile out=new SevenZOutputFile(badSeven)){SevenZArchiveEntry e=new SevenZArchiveEntry();e.setName("../outside");e.setSize(3);out.putArchiveEntry(e);out.write(bytes("bad"));out.closeArchiveEntry();}blocked("7z traversal is refused",()->ArchiveIO.extract(badSeven,imports,"Unsafe"));
  byte[] header=Files.readAllBytes(seven.toPath());Arrays.fill(header,20,28,(byte)127);blocked("oversized 7z header is refused before decoder allocation",()->ArchiveIO.extract(put(root,"header.7z",header),imports,"Unsafe"));
  File projects=new File(root,"Projects");projects.mkdir();String config="config_version=5\n[application]\nconfig/name=\"Official Project\"\n";
  File official=BygProjectArchive.importPackage(new ByteArrayInputStream(zip(new String[]{"MyGame/project.godot","MyGame/scenes/Main.tscn"},new String[]{config,"[gd_scene format=3]\n"})),projects);ok(new File(official,"project.godot").isFile(),"official Godot source ZIP imports without custom configuration names");
  File custom=BygProjectArchive.importPackage(new ByteArrayInputStream(zip(new String[]{"Game/project.byg"},new String[]{config})),projects);ok(new File(custom,"project.godot").isFile()&&!new File(custom,"project.byg").exists(),"BYG configuration compatibility creates a standard project.godot source file");
  blocked("multiple source projects are not silently selected",()->BygProjectArchive.importPackage(new ByteArrayInputStream(zip(new String[]{"A/project.godot","B/project.godot"},new String[]{config,config})),projects));
  blocked("old engine configuration is not falsely declared compatible",()->BygProjectArchive.importPackage(new ByteArrayInputStream(zip(new String[]{"project.godot"},new String[]{"config_version=4\n"})),projects));
  ByteArrayOutputStream packed=new ByteArrayOutputStream();try(ZipOutputStream out=new ZipOutputStream(packed)){BygProjectArchive.write(official,out);}boolean hasOfficial=false,hasCustom=false;try(ZipInputStream in=new ZipInputStream(new ByteArrayInputStream(packed.toByteArray()))){ZipEntry e;while((e=in.getNextEntry())!=null){hasOfficial|=e.getName().endsWith("/project.godot");hasCustom|=e.getName().endsWith("/project.byg");}}ok(hasOfficial&&!hasCustom,"ZIP and BYG exports retain the official Godot configuration filename");
  ByteArrayOutputStream files=new ByteArrayOutputStream();try(ZipOutputStream out=new ZipOutputStream(files)){ArchiveIO.writeFolder(normal.folder,out);}ok(files.size()>0,"generic extracted assets can be saved as a standard ZIP");
  Thread.currentThread().interrupt();try{blocked("cancelled extraction does not report success",()->ArchiveIO.extract(z,imports,"Cancelled"));}finally{Thread.interrupted();}
  File[] leftovers=imports.listFiles((d,n)->n.startsWith(".byg-extract-"));ok(leftovers!=null&&leftovers.length==0,"failed/cancelled operations remove their own staging directories");
  AiWorkspace workspace=new AiWorkspace(official);AiWorkspace.path("project.godot");ok(workspace.resolve("project.godot").equals(new File(official,"project.godot")),"AI review supports the actual official configuration path");
  Map<String,String> hashes=new HashMap<>();hashes.put("project.godot",AiWorkspace.hash(Files.readAllBytes(new File(official,"project.godot").toPath())));hashes.put("project.byg",hashes.get("project.godot"));
  blocked("official/custom aliases cannot target one file twice",()->workspace.prepare(Arrays.asList(new AiWorkspace.Proposal("project.godot",config),new AiWorkspace.Proposal("project.byg",config)),hashes));
  System.out.println("ARCHIVE_FORMAT_CHECKS "+passed);
 }
}
