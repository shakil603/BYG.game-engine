/* BYG manual archive tools. MIT. Explicit selection, bounded new-folder extraction. */
package com.shakil.byg.editor;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.UUID;
import java.util.zip.ZipOutputStream;

public final class BygArchiveActivity extends Activity {
    private static final int PICK=810,SAVE=811;
    private TextView status;private Button extract,project,save;private File selected,result;private String name="Archive";private Thread job;private boolean busy;
    @Override public void onCreate(Bundle state){super.onCreate(state);getWindow().setStatusBarColor(Color.BLACK);getWindow().setNavigationBarColor(Color.BLACK);render();}
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView label(String text,int size){TextView v=new TextView(this);v.setText(text);v.setTextSize(size);v.setTextColor(Color.rgb(235,235,235));v.setPadding(0,dp(8),0,dp(8));return v;}
    private Button button(String text,View.OnClickListener click){Button b=new Button(this);b.setText(text);b.setAllCaps(false);b.setTextColor(Color.WHITE);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.rgb(30,30,30)));b.setOnClickListener(click);return b;}
    private void render(){
        ScrollView scroll=new ScrollView(this);scroll.setBackgroundColor(Color.rgb(8,8,8));LinearLayout body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);body.setPadding(dp(22),dp(22),dp(22),dp(24));scroll.addView(body);setContentView(scroll);
        body.addView(label("Files / Archives",25));
        body.addView(label("ZIP / BYG: extract or import editable Godot 4 projects.\n7z, TAR, TAR.GZ/TGZ and GZIP: bounded extraction on Android 8+. Save extracted files as standard ZIP.\n\nNo encrypted archives, RAR creation/extraction or PCK recovery. Nothing is executed during extraction.",13));
        body.addView(button("Choose archive",v->choose()));
        body.addView(button("Allow BYG file access",v->permission()));
        status=label("No archive selected. Files are extracted into a new Internal storage/BYG/Imports folder; existing folders are never overwritten.",13);status.setTextIsSelectable(true);body.addView(status);
        extract=button("Extract files to BYG / Imports",v->extract(false));extract.setEnabled(false);body.addView(extract);
        project=button("Import Godot project to BYG / Projects",v->extract(true));project.setEnabled(false);body.addView(project);
        save=button("Save extracted folder as ZIP",v->save());save.setEnabled(false);body.addView(save);
        body.addView(button("Back",v->finish()));
    }
    @Override protected void onResume(){super.onResume();if(WorkspacePaths.hasFileAccess(this))try{WorkspacePaths.ensureBrandDirectories(this);}catch(IOException e){status.setText("BYG folders are not ready: "+e.getMessage());}}
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==812&&WorkspacePaths.hasFileAccess(this))try{WorkspacePaths.ensureBrandDirectories(this);status.setText("BYG folders are ready: "+WorkspacePaths.brandRoot().getAbsolutePath());}catch(IOException e){status.setText("BYG folders are not ready: "+e.getMessage());}}
    private void choose(){if(busy)return;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");startActivityForResult(i,PICK);}
    private void permission(){if(Build.VERSION.SDK_INT>=30){try{startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:"+getPackageName())));}catch(Exception e){startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));}}else requestPermissions(new String[]{android.Manifest.permission.READ_EXTERNAL_STORAGE,android.Manifest.permission.WRITE_EXTERNAL_STORAGE},812);}
    private void busy(boolean value,String text){busy=value;extract.setEnabled(!value&&selected!=null);project.setEnabled(!value&&selected!=null);save.setEnabled(!value&&result!=null);status.setText(text);}
    private void start(String text,Work work){if(busy)return;busy(true,text);job=new Thread(()->{String message;try{message=work.run();}catch(Exception e){message="Not completed: "+e.getMessage();}final String done=message;runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())busy(false,done);});},"BYG-Archive");job.start();}
    private interface Work{String run()throws Exception;}
    private boolean extended(File file)throws IOException{try(InputStream in=new FileInputStream(file)){return in.read()!='P'||in.read()!='K';}}
    private void extract(boolean asProject){
        if(selected==null)return;
        start(asProject?"Validating and importing source project…":"Extracting bounded archive data…",()->{
            if(Build.VERSION.SDK_INT<26&&extended(selected))throw new IOException("Extended archive formats require Android 8+. ZIP/BYG works on Android 7+.");
            if(asProject){File f=BygProjectArchive.importArchive(selected,WorkspacePaths.requireProjects(this),strip(name));ProjectRegistry.remember(this,f,0);result=f;return "Project imported: "+BygProjectArchive.title(f)+"\n"+f.getAbsolutePath()+"\nNo scripts were opened or run. Open only trusted source projects from Home.";}
            ArchiveIO.Result out=ArchiveIO.extract(selected,WorkspacePaths.requireImports(this),strip(name));result=out.folder;
            return "Extracted "+out.files+" files / "+out.bytes+" bytes ("+out.kind+"). Skipped cache/OS metadata entries: "+out.skipped+".\n"+out.folder.getAbsolutePath()+"\nNo code was executed.";
        });
    }
    private static String strip(String value){String name=ArchiveIO.safeName(value);String lower=name.toLowerCase(java.util.Locale.ROOT);for(String suffix:new String[]{".tar.gz",".tgz",".zip",".byg",".7z",".tar",".gz"})if(lower.endsWith(suffix))return name.substring(0,name.length()-suffix.length());return name;}
    private void save(){if(busy||result==null)return;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("application/zip");i.putExtra(Intent.EXTRA_TITLE,ArchiveIO.safeName(result.getName())+".zip");try{WorkspacePaths.preferExportLocation(this,i);startActivityForResult(i,SAVE);}catch(Exception e){status.setText("Save location unavailable: "+e.getMessage());}}
    private String displayName(Uri uri){try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())return c.getString(0);}catch(Exception ignored){}return "Archive";}
    @Override protected void onActivityResult(int request,int code,Intent data){super.onActivityResult(request,code,data);if(code!=RESULT_OK||data==null||data.getData()==null)return;Uri uri=data.getData();
        if(request==PICK){name=displayName(uri);start("Copying selected archive into a bounded private job…",()->{File folder=new File(getCacheDir(),"byg-archives/"+UUID.randomUUID());if(!folder.mkdirs())throw new IOException("Cannot create archive job.");File input=new File(folder,"input.bin");try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Cannot read selected archive.");long bytes=ArchiveIO.copyCompressed(in,input);File previous=selected;selected=input;if(previous!=null)previous.delete();return "Selected: "+name+"\n"+bytes+" compressed bytes. Choose Extract or Import. Existing files will not be overwritten.";}catch(Exception e){input.delete();folder.delete();throw e;}});}
        else if(request==SAVE&&result!=null){File source=result;start("Writing a standard ZIP from actual extracted files…",()->{try(OutputStream raw=getContentResolver().openOutputStream(uri,"wt")){if(raw==null)throw new IOException("Cannot open ZIP destination.");try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(raw))){ArchiveIO.writeFolder(source,zip);}}return "ZIP saved from actual files. It does not include editor caches or recognized signing credentials. Review ordinary project files for secrets before sharing.";});}
    }
    @Override protected void onDestroy(){if(job!=null&&job.isAlive())job.interrupt();if(selected!=null)selected.delete();super.onDestroy();}
}
