/* Original BYG project registry shared by Home, Chat and Agents. MIT. */
package com.shakil.byg.editor;
import android.content.*;
import java.io.*;
import java.util.*;
import org.json.*;
public final class ProjectRegistry {
    private ProjectRegistry(){}
    public static File workspace(Context c){return WorkspacePaths.projects(c);}
    private static Set<String> ignored(SharedPreferences p){return new HashSet<>(p.getStringSet("ignored",Collections.emptySet()));}
    private static String canonical(String path)throws IOException{return new File(path).getCanonicalPath();}
    private static boolean ignored(Set<String> paths,File folder)throws IOException{return paths.contains(folder.getAbsolutePath())||paths.contains(folder.getCanonicalPath());}
    public static synchronized List<File> list(Context c)throws IOException{
        List<File> out=new ArrayList<>();Set<String> seen=new HashSet<>();SharedPreferences prefs=c.getSharedPreferences("byg_workspace_v1",Context.MODE_PRIVATE);Set<String> hidden=ignored(prefs);
        try{JSONArray a=new JSONArray(prefs.getString("projects","[]"));for(int i=0;i<a.length();i++){JSONObject o=a.optJSONObject(i);if(o!=null&&!o.optString("path").isEmpty())add(out,seen,hidden,new File(o.optString("path")));}}
        catch(JSONException e){throw new IOException("Project registry is damaged; existing files were not changed.");}
        for(File base:new File[]{workspace(c),WorkspacePaths.previousProjects()}){File[] dirs=base.listFiles();if(dirs!=null){int visited=0;for(File f:dirs){if(++visited>1000)break;add(out,seen,hidden,f);}}}return out;
    }
    private static void add(List<File> out,Set<String> seen,Set<String> hidden,File f)throws IOException{
        if(f.getName().equals(ProjectTrash.BUCKET)||!new File(f,"project.godot").isFile()||ignored(hidden,f))return;File root=f.getCanonicalFile();if(seen.add(root.getPath()))out.add(root);
    }
    public static synchronized void remember(Context c,File dir,int dimension)throws IOException{
        try{File f=new AiWorkspace(dir).root;SharedPreferences p=c.getSharedPreferences("byg_workspace_v1",Context.MODE_PRIVATE);JSONArray old=new JSONArray(p.getString("projects","[]")),out=new JSONArray();
            for(int i=0;i<old.length();i++){JSONObject o=old.optJSONObject(i);if(o!=null&&!f.getPath().equals(canonical(o.optString("path"))))out.put(o);}
            out.put(new JSONObject().put("path",f.getPath()).put("name",BygProjectArchive.title(f)).put("dimension",dimension).put("opened",System.currentTimeMillis()));Set<String> hidden=ignored(p);hidden.removeIf(path->{try{return canonical(path).equals(f.getPath());}catch(IOException ex){return path.equals(f.getPath());}});
            if(!p.edit().putString("projects",out.toString()).putStringSet("ignored",hidden).commit())throw new IOException("Could not save the project list.");
        }catch(JSONException e){throw new IOException("Could not register the BYG project.");}
    }
    /** List-only metadata removal. Caller must not describe this as file deletion. */
    public static synchronized void hide(Context c,File dir)throws IOException{
        try{String path=dir.getCanonicalPath();SharedPreferences p=c.getSharedPreferences("byg_workspace_v1",Context.MODE_PRIVATE);JSONArray old=new JSONArray(p.getString("projects","[]")),out=new JSONArray();
            for(int i=0;i<old.length();i++){JSONObject o=old.optJSONObject(i);if(o!=null&&!path.equals(canonical(o.optString("path"))))out.put(o);}
            Set<String> hidden=ignored(p);hidden.add(path);SharedPreferences.Editor edit=p.edit().putString("projects",out.toString()).putStringSet("ignored",hidden);
            if(!edit.commit())throw new IOException("Could not update the project list. Check the actual project/Trash folder before retrying.");
        }catch(JSONException e){throw new IOException("Project registry is damaged; existing registry data was not reset.");}
    }
    public static String icon(Context c){return BygLogo.svg();}
}
