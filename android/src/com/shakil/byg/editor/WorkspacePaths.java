/* BYG visible root-storage workspace. MIT. Private credentials/history stay private. */
package com.shakil.byg.editor;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Environment;
import java.io.File;
import java.io.IOException;

public final class WorkspacePaths {
    private WorkspacePaths(){}
    /** File manager: Internal storage / BYG, not a hidden Android/data directory. */
    public static File brandRoot(){return new File(Environment.getExternalStorageDirectory(),"BYG");}
    /** Read-only discovery of prior default projects; never silently move/delete them. */
    public static File previousProjects(){return new File(new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),"BYG"),"Projects");}
    public static File projects(Context context){
        String selected=context.getSharedPreferences("byg_workspace_v1",Context.MODE_PRIVATE).getString("workspace","");
        return selected.isEmpty()?new File(brandRoot(),"Projects"):new File(selected);
    }
    public static File imports(){return new File(brandRoot(),"Imports");}
    public static File exports(){return new File(brandRoot(),"Exports");}
    public static boolean hasFileAccess(Context context){
        if(Build.VERSION.SDK_INT>=30)return Environment.isExternalStorageManager();
        return Build.VERSION.SDK_INT<23||context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)==PackageManager.PERMISSION_GRANTED;
    }
    public static File ensureBrandDirectories(Context context)throws IOException{
        if(!hasFileAccess(context))throw new IOException("Allow file access to create Internal storage/BYG. Private data and existing project files were not changed.");
        File root=require(context,brandRoot());
        for(String name:new String[]{"Projects","Imports","Exports"})require(context,new File(root,name));
        return root;
    }
    /** SAF is still an explicit save decision; request the visible BYG/Exports start location. */
    public static void preferExportLocation(Context context,android.content.Intent intent)throws IOException{
        if(hasFileAccess(context))requireExports(context);
        if(Build.VERSION.SDK_INT>=26)intent.putExtra(android.provider.DocumentsContract.EXTRA_INITIAL_URI,android.provider.DocumentsContract.buildDocumentUri("com.android.externalstorage.documents","primary:BYG/Exports"));
    }
    public static File requireProjects(Context context)throws IOException{File chosen=projects(context);if(context.getSharedPreferences("byg_workspace_v1",Context.MODE_PRIVATE).getString("workspace","").isEmpty())ensureBrandDirectories(context);return require(context,chosen);}
    public static File requireImports(Context context)throws IOException{ensureBrandDirectories(context);return require(context,imports());}
    public static File requireExports(Context context)throws IOException{ensureBrandDirectories(context);return require(context,exports());}
    private static File require(Context context,File folder)throws IOException{
        if(!hasFileAccess(context))throw new IOException("Allow file access from Home / Workspace options to use Internal storage/BYG. Existing files were not changed.");
        File target=folder.getCanonicalFile();
        if(target.exists()&&!target.isDirectory())throw new IOException("A file already occupies the required BYG folder path: "+target+". Nothing was overwritten.");
        if(!target.isDirectory()&&!target.mkdirs())throw new IOException("Cannot create the BYG folder. Check storage access and available space: "+target);
        if(!target.canWrite())throw new IOException("The BYG workspace is read-only: "+target);
        return target;
    }
}
