/* BYG portable projects: ordinary Godot 4 source ZIPs, optionally named .byg. MIT. */
package com.shakil.byg.editor;

import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.ZipOutputStream;

public final class BygProjectArchive {
    public static final long MAX_COMPRESSED=ArchiveIO.MAX_COMPRESSED,MAX_EXPANDED=ArchiveIO.MAX_EXPANDED;
    public static final String EXTENSION=".byg";
    private BygProjectArchive(){}
    public static String title(File root){
        try{String text=AiContext.text(AiWorkspace.read(new File(root,"project.godot"),1024*1024));Matcher m=Pattern.compile("(?m)^config/name\\s*=\\s*\"((?:\\\\.|[^\"])*)\"").matcher(text);if(m.find())return m.group(1).replace("\\\"","\"").replace("\\\\","\\");}
        catch(IOException ignored){}return root.getName();
    }
    /** ZIP and BYG exports both retain the official project.godot filename. */
    public static void write(File project,ZipOutputStream zip)throws IOException{ProjectBackup.write(project,zip,false);}
    public static File importPackage(InputStream input,File workspace)throws IOException{return importPackage(input,workspace,"Project");}
    public static File importPackage(InputStream input,File workspace,String name)throws IOException{
        File base=workspace.getCanonicalFile();if(!base.isDirectory()&&!base.mkdirs())throw new IOException("Cannot create BYG/Projects. Grant file access first.");
        File compressed=new File(base,".byg-archive-"+UUID.randomUUID()+".tmp");
        try{ArchiveIO.copyCompressed(input,compressed);return importArchive(compressed,base,name);}finally{compressed.delete();}
    }
    public static File importArchive(File archive,File workspace,String name)throws IOException{
        ArchiveIO.Result result=ArchiveIO.extract(archive,workspace,name);File container=result.folder;boolean accepted=false;
        try{
            List<File> configs=new ArrayList<>();findConfigs(container,configs,0);
            if(configs.size()!=1)throw new IOException("Choose an archive with exactly one Godot project.godot configuration. Asset-only archives can be extracted using Files / Archives.");
            File config=configs.get(0);File project=config.getParentFile();String source=AiContext.text(AiWorkspace.read(config,1024*1024));
            if(!Pattern.compile("(?m)^\\s*config_version\\s*=\\s*5\\s*(?:;.*)?$").matcher(source).find())throw new IOException("This project is not a compatible Godot 4 project. Convert older projects separately before importing.");
            if(config.getName().equals("project.byg")){
                File standard=new File(project,"project.godot");if(standard.exists()||!config.renameTo(standard))throw new IOException("Conflicting project configuration.");
            }
            // Remove one redundant wrapper only when it has no siblings. Other
            // README/licence/assets are retained rather than silently discarded.
            File[] children=container.listFiles();
            if(!project.equals(container)&&children!=null&&children.length==1&&children[0].equals(project)){
                File target=ArchiveIO.unique(workspace,title(project));if(!project.renameTo(target))throw new IOException("Cannot commit imported project.");container.delete();project=target;
            }else if(project.equals(container)){
                File target=ArchiveIO.unique(workspace,title(project));if(!project.renameTo(target))throw new IOException("Cannot commit imported project.");project=target;
            }
            accepted=true;return project;
        }finally{if(!accepted)ArchiveIO.deleteOwned(container);}
    }
    private static void findConfigs(File root,List<File> found,int depth)throws IOException{
        if(depth>64)throw new IOException("Project nesting exceeds the supported limit.");File[] files=root.listFiles();if(files==null)throw new IOException("Cannot read extracted project.");
        for(File file:files){if(!file.getCanonicalFile().equals(file.getAbsoluteFile()))throw new IOException("Project contains filesystem links.");if(file.isDirectory())findConfigs(file,found,depth+1);else if(file.getName().equals("project.godot")||file.getName().equals("project.byg")){found.add(file);if(found.size()>1)return;}}
    }
}
