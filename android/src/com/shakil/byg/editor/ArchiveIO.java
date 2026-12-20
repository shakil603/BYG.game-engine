/* BYG bounded archive extraction and portable ZIP writing. MIT. OSS codecs only. */
package com.shakil.byg.editor;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;
import java.util.zip.*;


/** Never executes content, overwrites an existing folder or creates archive links. */
public final class ArchiveIO {
    public static final long MAX_COMPRESSED=512L*1024*1024,MAX_EXPANDED=2L*1024*1024*1024,MAX_FILE=512L*1024*1024;
    public static final int MAX_FILES=50000;
    private ArchiveIO(){}
    public static final class Result {
        public final File folder;public final int files,skipped;public final long bytes;public final String kind;
        Result(File f,Sink s,String k){folder=f;files=s.files;skipped=s.skipped;bytes=s.expanded;kind=k;}
    }
    public static String safeName(String name){
        String n=name==null?"Import":name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]","_").trim();
        if(n.isEmpty()||n.equals(".")||n.equals(".."))n="Import";
        return n.substring(0,Math.min(64,n.length()));
    }
    public static File unique(File parent,String name)throws IOException{
        File p=parent.getCanonicalFile();String clean=safeName(name);
        for(int i=0;i<10000;i++){File out=new File(p,clean+(i==0?"":"-"+(i+1)));if(!out.exists())return out;}
        throw new IOException("Too many folders with this name. Choose another name.");
    }
    public static long copyCompressed(InputStream input,File output)throws IOException{
        long total=0;byte[] buffer=new byte[32768];
        try(FileOutputStream out=new FileOutputStream(output)){int n;while((n=input.read(buffer))!=-1){checkInterrupted();if((total+=n)>MAX_COMPRESSED)throw new IOException("Archive exceeds the 512 MiB compressed limit.");out.write(buffer,0,n);}out.getFD().sync();}
        catch(IOException e){output.delete();throw e;}return total;
    }
    public static Result extract(File archive,File parent,String name)throws IOException{
        if(!archive.isFile()||archive.length()>MAX_COMPRESSED)throw new IOException("Archive is missing or exceeds 512 MiB.");
        File base=parent.getCanonicalFile();if(!base.isDirectory()&&!base.mkdirs())throw new IOException("Cannot create the BYG destination. Grant file access first.");
        File stage=new File(base,".byg-extract-"+UUID.randomUUID());if(!stage.mkdir())throw new IOException("Cannot create archive staging folder.");
        boolean committed=false;Sink sink=new Sink(stage);String kind="";
        try{
            byte[] header=new byte[512];int got;try(InputStream in=new FileInputStream(archive)){got=in.read(header);}
            if(got>=4&&header[0]=='P'&&header[1]=='K'){
                kind="ZIP";try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(new FileInputStream(archive)))){
                    ZipEntry e;while((e=zip.getNextEntry())!=null){sink.copy(e.getName(),e.isDirectory(),e.getSize(),zip);zip.closeEntry();}
                }
            }else if(got>=6&&header[0]==0x37&&header[1]==0x7a&&(header[2]&255)==0xbc&&(header[3]&255)==0xaf&&header[4]==0x27&&header[5]==0x1c){
                kind="7z";requireExtended();ExtendedArchiveIO.seven(archive,sink);
            }else if(got>=2&&(header[0]&255)==31&&(header[1]&255)==139){
                try(PushbackInputStream gzip=new PushbackInputStream(new GZIPInputStream(new BufferedInputStream(new FileInputStream(archive))),512)){
                    byte[] first=new byte[512];int count=readPrefix(gzip,first);if(count>0)gzip.unread(first,0,count);
                    if(count==512&&isTar(first)){kind="TAR/GZ";readTar(gzip,sink);}
                    else{kind="GZIP";String n=safeName(name);if(n.toLowerCase(Locale.ROOT).endsWith(".gz"))n=n.substring(0,n.length()-3);sink.copy(n,false,-1,gzip);}
                }
            }else if(got==512&&isTar(header)){kind="TAR";try(InputStream in=new BufferedInputStream(new FileInputStream(archive))){readTar(in,sink);}}
            else throw new IOException("Unsupported archive. Use ZIP/BYG, 7z, TAR, TAR.GZ/TGZ or GZIP. Encrypted archives and RAR are not supported.");
            if(sink.files==0)throw new IOException("Archive contains no importable regular files.");
            File destination=unique(base,name);if(!stage.renameTo(destination))throw new IOException("Cannot commit the extracted files. Existing folders were not overwritten.");
            committed=true;return new Result(destination,sink,kind);
        }catch(RuntimeException e){throw new IOException("Malformed or unsupported archive: "+e.getClass().getSimpleName(),e);}
        finally{if(!committed)deleteOwned(stage);}
    }
    private static void requireExtended()throws IOException{try{Class.forName("java.nio.file.Path");}catch(ClassNotFoundException e){throw new IOException("Extended archives require Android 8+. ZIP/BYG works on Android 7+.",e);}}
    private static void readTar(InputStream input,Sink sink)throws IOException{requireExtended();ExtendedArchiveIO.tar(input,sink);}
    private static boolean isTar(byte[] b){
        if(b.length<512)return false;long expected=0;boolean digit=false;
        for(int i=148;i<156;i++){int c=b[i]&255;if(c>=48&&c<=55){expected=expected*8+c-48;digit=true;}else if(c!=0&&c!=32)return false;}
        long sum=0;for(int i=0;i<512;i++)sum+=(i>=148&&i<156)?32:(b[i]&255);return digit&&sum==expected;
    }
    private static long littleLong(byte[] b,int offset){long n=0;for(int i=7;i>=0;i--)n=(n<<8)|(b[offset+i]&255L);return n;}
    private static int readPrefix(InputStream in,byte[] b)throws IOException{int n=0,r;while(n<b.length&&(r=in.read(b,n,b.length-n))>0)n+=r;return n;}
    private static void checkInterrupted()throws IOException{if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Archive operation cancelled.");}
    static boolean credential(String p){String x=p.toLowerCase(Locale.ROOT);return x.equals("export_credentials.cfg")||x.endsWith(".p12")||x.endsWith(".pfx")||x.endsWith(".jks")||x.endsWith(".keystore");}
    static boolean excluded(String p){String x=p.toLowerCase(Locale.ROOT);return x.equals(".godot")||x.equals(".git")||x.equals(".android")||x.equals("__macosx")||x.equals(".ds_store")||x.equals("export_credentials.cfg")||x.endsWith(".p12")||x.endsWith(".pfx")||x.endsWith(".jks")||x.endsWith(".keystore");}
    static final class Sink {
        final File root;final Set<String> seen=new HashSet<>();final long deadline=System.nanoTime()+20L*60*1000000000;int entries,files,skipped;long expanded;
        Sink(File root)throws IOException{this.root=root.getCanonicalFile();}
        void copy(String name,boolean directory,long declared,InputStream in)throws IOException{
            checkInterrupted();if(System.nanoTime()>deadline)throw new IOException("Archive processing time limit exceeded.");
            if(++entries>MAX_FILES)throw new IOException("Archive exceeds 50,000 entries.");
            if(name==null||name.isEmpty()||name.length()>512||name.startsWith("/")||name.indexOf('\\')>=0||name.indexOf(':')>=0||name.indexOf('\0')>=0)throw new IOException("Unsafe archive path.");
            String trimmed=name.endsWith("/")?name.substring(0,name.length()-1):name;String[] parts=trimmed.split("/",-1);boolean skip=false;
            if(parts.length>64)throw new IOException("Archive nesting exceeds 64 levels.");
            for(String part:parts){if(part.isEmpty()||part.equals(".")||part.equals(".."))throw new IOException("Unsafe archive path.");if(credential(part))throw new IOException("Archive contains signing credentials or export secrets; remove them first.");if(excluded(part))skip=true;}
            String key=Normalizer.normalize(trimmed,Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
            if(!seen.add(key))throw new IOException("Duplicate or case/Unicode-conflicting archive path.");
            File out=new File(root,trimmed).getCanonicalFile();if(!out.getPath().startsWith(root.getPath()+File.separator))throw new IOException("Archive escapes its destination.");
            if(directory){if(skip){skipped++;return;}if(!out.isDirectory()&&!out.mkdirs())throw new IOException("Conflicting archive directory.");return;}
            if(declared>MAX_FILE||declared>MAX_EXPANDED-expanded)throw new IOException("Archive exceeds the per-file or total size limit.");
            if(skip){skipped++;consume(in,null);return;}
            if(out.exists())throw new IOException("Conflicting archive file.");File parent=out.getParentFile();if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Cannot create archive directory.");
            try(FileOutputStream stream=new FileOutputStream(out)){long copied=consume(in,stream);if(declared>=0&&copied!=declared)throw new IOException("Archive entry length does not match its data.");stream.getFD().sync();}
            files++;
        }
        long consume(InputStream in,OutputStream out)throws IOException{long size=0;byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1){checkInterrupted();size+=n;expanded+=n;if(size>MAX_FILE||expanded>MAX_EXPANDED)throw new IOException("Expanded archive exceeds 512 MiB per file / 2 GiB total.");if(System.nanoTime()>deadline)throw new IOException("Archive time limit exceeded.");if(out!=null)out.write(b,0,n);}return size;}
    }
    static void deleteOwned(File file){if(file==null)return;try{if(!file.getCanonicalFile().equals(file.getAbsoluteFile())){file.delete();return;}}catch(IOException e){return;}File[] children=file.listFiles();if(children!=null)for(File f:children)deleteOwned(f);file.delete();}
    public static void writeFolder(File folder,ZipOutputStream zip)throws IOException{
        File root=folder.getCanonicalFile();if(!root.isDirectory())throw new IOException("Choose an extracted folder.");writeTree(root,root,zip,new long[]{0,0},0);
    }
    private static void writeTree(File root,File folder,ZipOutputStream zip,long[] budget,int depth)throws IOException{
        if(depth>64)throw new IOException("Folder nesting exceeds 64 levels.");File[] files=folder.listFiles();if(files==null)throw new IOException("Cannot read export folder.");Arrays.sort(files,Comparator.comparing(File::getName));
        for(File f:files){checkInterrupted();if(excluded(f.getName()))continue;File canonical=f.getCanonicalFile();if(!canonical.equals(f.getAbsoluteFile())||!canonical.getPath().startsWith(root.getPath()+File.separator))throw new IOException("Export will not follow filesystem links.");if(f.isDirectory()){writeTree(root,f,zip,budget,depth+1);continue;}if(!f.isFile())throw new IOException("Export contains a non-regular file.");if(++budget[0]>MAX_FILES||f.length()>MAX_FILE)throw new IOException("Export file limit exceeded.");String name=root.getName()+"/"+root.toURI().relativize(canonical.toURI()).getPath();zip.putNextEntry(new ZipEntry(name));try(InputStream in=new BufferedInputStream(new FileInputStream(f))){byte[] b=new byte[32768];int n;while((n=in.read(b))!=-1){if((budget[1]+=n)>MAX_EXPANDED)throw new IOException("Export exceeds 2 GiB.");zip.write(b,0,n);}}zip.closeEntry();}
    }
}
