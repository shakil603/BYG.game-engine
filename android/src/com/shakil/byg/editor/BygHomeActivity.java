/* BYG Native Engine — original native Android workspace, MIT License.
 * Opens the real Godot editor; no WebView, HTML runtime, or preloaded game. */
package com.shakil.byg.editor;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class BygHomeActivity extends Activity {
    private static final int BLACK = Color.rgb(8,8,8), PANEL = Color.rgb(18,18,18), LINE = Color.rgb(48,48,48), WHITE = Color.rgb(243,243,241), MUTED = Color.rgb(140,140,140);
    private static final int PICK_PROJECT = 610, PICK_WORKSPACE = 611, SAVE_BACKUP = 612, REQUEST_STORAGE = 613, IMPORT_BYG = 614;
    private static final String EDITOR = "org.godotengine.editor.GodotEditor";
    private SharedPreferences prefs;
    private LinearLayout content;
    private File pendingBackup;
    private boolean initialized;
    private int projectChoice = 2;
    private boolean portableExport;
    private String workspaceProblem="";
    private static final java.util.concurrent.atomic.AtomicBoolean TRASH_BUSY=new java.util.concurrent.atomic.AtomicBoolean();

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setStatusBarColor(BLACK);
        getWindow().setNavigationBarColor(BLACK);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        prefs = getSharedPreferences("byg_workspace_v1", MODE_PRIVATE);
        ProjectUseState.install(this);
        if (saved != null && saved.getString("backup_path") != null) pendingBackup = new File(saved.getString("backup_path"));
        try { installTheme(false); } catch (Exception e) { message("Theme defaults could not be installed. The native editor is still available."); }
        initialized = true;
        render();
    }
    @Override protected void onResume() { super.onResume(); if (initialized) { initializeWorkspace(); render(); } }
    private void initializeWorkspace(){
        workspaceProblem="";if(WorkspacePaths.hasFileAccess(this))try{
            WorkspacePaths.ensureBrandDirectories(this);
            // Only an actual payload plus the durable, deliberate Trash record
            // authorizes recovery of interrupted list bookkeeping. Unavailable
            // unrelated registered projects are never pruned.
            if(!TRASH_BUSY.get())for(ProjectTrash.Entry entry:projectTrash().list())if(!entry.original.exists())ProjectRegistry.hide(this,entry.original);
        }catch(IOException e){workspaceProblem=e.getMessage();}
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){super.onRequestPermissionsResult(request,permissions,results);if(request==REQUEST_STORAGE){initializeWorkspace();render();}}

    @Override protected void onSaveInstanceState(Bundle out) { super.onSaveInstanceState(out); if (pendingBackup != null) out.putString("backup_path", pendingBackup.getAbsolutePath()); }
    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private GradientDrawable background(int color, int border, int radius) { GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); if (border != 0) d.setStroke(dp(1), border); return d; }
    private LinearLayout column() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row() { LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private TextView text(String value, int sp, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(sp); t.setTextColor(color); t.setFontFeatureSettings("kern"); t.setIncludeFontPadding(false); t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL)); return t;
    }
    private void space(LinearLayout l, int height) { View v = new View(this); l.addView(v, new LinearLayout.LayoutParams(1, dp(height))); }
    private void line(LinearLayout l) { View v = new View(this); v.setBackgroundColor(LINE); l.addView(v, new LinearLayout.LayoutParams(-1, dp(1))); }
    private Button button(String title, boolean primary, View.OnClickListener action) {
        Button b = new Button(this); b.setText(title); b.setTextSize(13); b.setAllCaps(false); b.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL)); b.setTextColor(primary ? BLACK : WHITE); b.setBackground(background(primary ? WHITE : PANEL, primary ? 0 : LINE, 9)); b.setMinHeight(dp(46)); b.setMinimumHeight(dp(46)); b.setPadding(dp(15),dp(2),dp(15),dp(2)); b.setOnClickListener(action); return b;
    }
    private LinearLayout.LayoutParams fill(int height) { return new LinearLayout.LayoutParams(-1, height < 0 ? height : dp(height)); }
    private EditText field(String placeholder, String value) { EditText e = new EditText(this); e.setSingleLine(true); e.setTextSize(15); e.setTextColor(WHITE); e.setHintTextColor(MUTED); e.setPadding(dp(13),dp(12),dp(13),dp(12)); e.setBackground(background(PANEL,LINE,8)); e.setHint(placeholder); e.setText(value); e.setSelectAllOnFocus(true); return e; }
    private void render() {
        FrameLayout root = new FrameLayout(this); root.setBackgroundColor(BLACK);
        ScrollView scroll = new ScrollView(this); scroll.setFillViewport(true); scroll.setClipToPadding(false); scroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        content = column(); content.setPadding(dp(23),dp(24),dp(23),dp(28)); scroll.addView(content,new ScrollView.LayoutParams(-1,-2)); root.addView(scroll,new FrameLayout.LayoutParams(-1,-1)); setContentView(root);
        root.setOnApplyWindowInsetsListener((view,insets) -> { view.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom()); return insets; });
        root.requestApplyInsets();
        LinearLayout header = row();
        Mark mark = new Mark(); LinearLayout.LayoutParams markp = new LinearLayout.LayoutParams(0,dp(136),1); markp.rightMargin=dp(14); header.addView(mark,markp);
        Button menu = button("\u22ef",false,v->workspaceMenu(v));menu.setTextSize(23);menu.setContentDescription("Workspace options");header.addView(menu,new LinearLayout.LayoutParams(dp(43),dp(40)));content.addView(header);space(content,27);line(content);space(content,29);
        TextView label=text("YOUR WORKSPACE",9,MUTED,true);label.setLetterSpacing(.15f);content.addView(label);space(content,12);
        TextView headline=text("Build something\nthat is yours.",33,WHITE,false);headline.setLineSpacing(dp(3),1);content.addView(headline);space(content,13);
        TextView intro=text("A real native editor. 2D and 3D.\nYour projects, without preloaded examples.",13,MUTED,false);intro.setLineSpacing(dp(5),1);content.addView(intro);space(content,25);
        if(!WorkspacePaths.hasFileAccess(this)){content.addView(button("Allow access to BYG workspace",false,v->storagePermission()),fill(44));space(content,10);}
        LinearLayout actions=row();Button create=button("+  Create project",true,v->newProject());Button open=button("Import project",false,v->importByg());LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(0,dp(48),1.2f);ap.rightMargin=dp(9);actions.addView(create,ap);actions.addView(open,new LinearLayout.LayoutParams(0,dp(48),1));content.addView(actions);space(content,10);content.addView(button("Open project.godot folder",false,v->chooseFolder(PICK_PROJECT)),fill(44));space(content,8);content.addView(button("Files / Archives",false,v->startActivity(new Intent(this,BygArchiveActivity.class))),fill(44));space(content,8);content.addView(button("AI Chat  /  Assistant",false,v->openAssistant(null)),fill(44));space(content,8);content.addView(button("3D Assets  /  Providers",false,v->startActivity(new Intent(this,BygAssetsActivity.class))),fill(44));space(content,8);Button generate=button("Generate 2D / 3D",false,v->startActivity(new Intent(this,BygGenerationActivity.class)));generate.setTag("home_generate");content.addView(generate,fill(44));space(content,25);
        List<JSONObject> projects;synchronized(ProjectRegistry.class){projects=readProjects();discoverProjects(projects);writeProjects(projects);}Collections.sort(projects,(a,b)->Long.compare(b.optLong("opened"),a.optLong("opened")));
        LinearLayout projectHeader=row();TextView ptitle=text("PROJECTS",9,MUTED,true);ptitle.setLetterSpacing(.14f);projectHeader.addView(ptitle,new LinearLayout.LayoutParams(0,-2,1));projectHeader.addView(text(String.format(Locale.US,"%02d",projects.size()),10,MUTED,false));content.addView(projectHeader);space(content,12);
        if (projects.isEmpty()) {
            LinearLayout empty=column();empty.setPadding(dp(21),dp(29),dp(21),dp(29));empty.setBackground(background(PANEL,LINE,11));TextView geometric=text("\u25a1",37,WHITE,false);empty.addView(geometric);space(empty,17);empty.addView(text("No projects. No distractions.",17,WHITE,true));space(empty,9);TextView tip=text("Create an empty BYG 2D/3D project, import a Godot source ZIP or BYG archive, or open a project.godot folder. Scenes, resources and scripts use compatible Godot 4 formats.",12,MUTED,false);tip.setLineSpacing(dp(4),1);empty.addView(tip);content.addView(empty,fill(-2));
        } else for (JSONObject project : projects) { projectCard(project);space(content,10); }
        space(content,27);line(content);space(content,18);
        LinearLayout status=row();TextView engine=text("NATIVE CORE  /  2D + 3D",9,Color.rgb(181,181,181),true);status.addView(engine,new LinearLayout.LayoutParams(0,-2,1));status.addView(text("ARM64",9,MUTED,false));content.addView(status);space(content,10);
        TextView rootPath=text("BYG folder: "+WorkspacePaths.brandRoot().getAbsolutePath(),11,MUTED,false);rootPath.setTextIsSelectable(true);content.addView(rootPath);space(content,6);
        if(!workspaceProblem.isEmpty()){TextView issue=text(workspaceProblem,12,WHITE,false);issue.setTextIsSelectable(true);content.addView(issue);space(content,8);}
        if(WorkspacePaths.previousProjects().isDirectory()){TextView previous=text("Previous Documents/BYG projects are discovered in their original location. Nothing was moved or deleted automatically; explicit project deletion is separate.",11,MUTED,false);content.addView(previous);space(content,8);}
        TextView folder=text("Workspace: "+workspace().getAbsolutePath(),10,Color.rgb(105,105,105),false);folder.setLineSpacing(dp(3),1);folder.setTextIsSelectable(true);content.addView(folder);space(content,9);
        TextView footer=text("BYG "+BygBrand.VERSION+"  \u00b7  Open-source native edition",10,Color.rgb(105,105,105),false);content.addView(footer);
        if(TRASH_BUSY.get()){space(content,12);content.addView(text("A project-file operation is finishing. Workspace actions are temporarily locked.",12,WHITE,false));lockProjectActions(content);getWindow().getDecorView().postDelayed(this::watchTrashCompletion,250);}

    }
    private void lockProjectActions(View view){if(view instanceof Button)view.setEnabled(false);if(view instanceof ViewGroup)for(int i=0;i<((ViewGroup)view).getChildCount();i++)lockProjectActions(((ViewGroup)view).getChildAt(i));}
    private void watchTrashCompletion(){if(isFinishing()||isDestroyed())return;if(TRASH_BUSY.get())getWindow().getDecorView().postDelayed(this::watchTrashCompletion,250);else{initializeWorkspace();render();}}
    private void projectCard(JSONObject p) {
        String path=p.optString("path"),name=p.optString("name","Project");int dim=p.optInt("dimension");
        LinearLayout card=column();card.setPadding(dp(17),dp(17),dp(17),dp(16));card.setBackground(background(PANEL,LINE,10));
        LinearLayout top=row();TextView badge=text(dim==2?"2D":dim==3?"3D":"P",12,WHITE,true);badge.setGravity(Gravity.CENTER);badge.setBackground(background(Color.rgb(32,32,32),LINE,7));LinearLayout.LayoutParams badgep=new LinearLayout.LayoutParams(dp(38),dp(38));badgep.rightMargin=dp(11);top.addView(badge,badgep);TextView title=text(name,16,WHITE,true);title.setMaxLines(1);title.setEllipsize(android.text.TextUtils.TruncateAt.END);top.addView(title,new LinearLayout.LayoutParams(0,-2,1));Button more=button("\u22ef",false,v->projectMenu(v,p));more.setTextSize(20);top.addView(more,new LinearLayout.LayoutParams(dp(38),dp(36)));card.addView(top);space(card,12);
        TextView where=text(path,10,MUTED,false);where.setMaxLines(2);where.setEllipsize(android.text.TextUtils.TruncateAt.MIDDLE);card.addView(where);space(card,14);Button open=button("Open native editor  \u2192",true,v->openProject(new File(path)));card.addView(open,fill(43));content.addView(card,fill(-2));
    }
    private void newProject() {
        LinearLayout body=column();body.setPadding(dp(22),dp(11),dp(22),dp(3));
        TextView copy=text("Start empty. The complete native editor opens after creation.",12,MUTED,false);copy.setLineSpacing(dp(4),1);body.addView(copy);space(body,17);
        EditText name=field("Project name","");name.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_WORDS);body.addView(name,fill(49));space(body,16);
        RadioGroup choice=new RadioGroup(this);choice.setOrientation(RadioGroup.HORIZONTAL);
        RadioButton two=new RadioButton(this);two.setId(202);two.setText("2D project");two.setTextColor(WHITE);two.setButtonTintList(android.content.res.ColorStateList.valueOf(WHITE));
        RadioButton three=new RadioButton(this);three.setId(203);three.setText("3D project");three.setTextColor(WHITE);three.setButtonTintList(android.content.res.ColorStateList.valueOf(WHITE));
        choice.addView(two,new RadioGroup.LayoutParams(0,dp(48),1));choice.addView(three,new RadioGroup.LayoutParams(0,dp(48),1));choice.check(projectChoice==3?203:202);body.addView(choice);space(body,10);
        TextView note=text("An empty Main node only. No game, scripts, characters, or demo assets.\n\nRenderer: Compatibility (OpenGL ES 3).",11,MUTED,false);note.setLineSpacing(dp(4),1);body.addView(note);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("New project").setView(body).setNegativeButton("Cancel",null).setPositiveButton("Create & open",null).create();
        dialog.setOnShowListener(v->{styleDialog(dialog);dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(button->{try{projectChoice=choice.getCheckedRadioButtonId()==203?3:2;File f=ProjectFactory.create(WorkspacePaths.requireProjects(this),name.getText().toString(),projectChoice==3,asset("byg/icon.svg"));remember(f,projectChoice);dialog.dismiss();openProject(f);}catch(Exception e){name.setError(e.getMessage());}});});dialog.show();
    }
    private void openProject(File folder) {
        try {
            File canonical=folder.getCanonicalFile();File project=new File(canonical,"project.godot");
            if(!project.isFile()||!project.canRead()) {error("Cannot open this project","Select the existing project root. If it is outside app storage, allow file access in Workspace options.");return;}
            String previous=prefs.getString("last_editor_project","");
            if(!previous.isEmpty()&&!previous.equals(canonical.getPath())){
                AlertDialog confirm=new AlertDialog.Builder(this).setTitle("Switch native project?").setMessage("Save your current editor changes before continuing. Opening another project restarts the native editor; BYG cannot save its unsaved scenes for you.").setNegativeButton("Cancel",null).setPositiveButton("I've saved — open",(v,w)->launchProject(canonical)).create();confirm.setOnShowListener(v->styleDialog(confirm));confirm.show();
            }else launchProject(canonical);
        }catch(Exception e){error("Editor could not start",e.toString());}
    }
    private void launchProject(File folder) {
        try {
            installTheme(false);remember(folder,guessDimension(folder));
            // Explicit, same-package, non-exported activity: no external URI handoff.
            // ACTION_VIEW lets the upstream editor restart when switching projects.
            Intent intent=new Intent(Intent.ACTION_VIEW);
            intent.setComponent(new ComponentName(getPackageName(),EDITOR));
            intent.setDataAndType(Uri.fromFile(new File(folder,"project.godot")),"application/x-godot-project");
            // New projects default to Compatibility in project.godot. Respect the
            // renderer chosen by existing projects rather than force a CLI override.
            intent.putExtra("command_line_params",new String[]{"--editor","--path",folder.getPath()});
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            prefs.edit().putString("last_editor_project",folder.getPath()).apply();
        } catch (Exception e) { error("Editor could not start",e.toString()); }
    }
    private void openAssistant(File project) { Intent i=new Intent(this,BygChatActivity.class);if(project!=null)i.putExtra(BygAssistantActivity.PROJECT_EXTRA,project.getPath());startActivity(i); }
    private void workspaceMenu(View anchor) {
        PopupMenu m=new PopupMenu(this,anchor);m.getMenu().add(0,1,0,"Open existing local project folder");m.getMenu().add(0,2,1,"Allow file access");m.getMenu().add(0,3,2,"Choose BYG workspace folder");m.getMenu().add(0,4,3,"Restore black & white editor theme");m.getMenu().add(0,5,4,"Engine capabilities & export setup");m.getMenu().add(0,6,5,"About & open-source licenses");m.getMenu().add(0,7,6,"Create / verify BYG folders");m.getMenu().add(0,8,7,"Use Internal storage / BYG workspace");m.getMenu().add(0,9,8,"Project Trash — restore / delete permanently");
        m.setOnMenuItemClickListener(i->{switch(i.getItemId()){case 1:chooseFolder(PICK_PROJECT);break;case 2:storagePermission();break;case 3:chooseFolder(PICK_WORKSPACE);break;case 4:try{installTheme(true);message("Theme restored. Close and reopen the editor to apply.");}catch(Exception e){error("Theme",e.toString());}break;case 5:capabilities();break;case 6:licenses();break;case 7:initializeWorkspace();render();if(workspaceProblem.isEmpty()&&WorkspacePaths.hasFileAccess(this))message("BYG folders are ready at "+WorkspacePaths.brandRoot().getAbsolutePath());else if(!WorkspacePaths.hasFileAccess(this))storagePermission();break;case 8:if(!prefs.edit().remove("workspace").commit()){error("Workspace choice not saved","Could not save the default workspace choice. Existing project files were not changed.");break;}initializeWorkspace();render();message("Default BYG workspace selected. Existing project files were not moved.");break;case 9:showProjectTrash();break;}return true;});m.show();
    }
    private void projectMenu(View anchor,JSONObject p) {
        PopupMenu m=new PopupMenu(this,anchor);m.getMenu().add(0,1,0,"Export BYG project (.byg)");m.getMenu().add(0,2,1,"Show project location");m.getMenu().add(0,3,2,"Remove from this list");m.getMenu().add(0,4,3,"AI Chat");m.getMenu().add(0,5,4,"Export Godot source ZIP (.zip)");m.getMenu().add(0,6,5,"Delete project…");
        m.setOnMenuItemClickListener(i->{File f=new File(p.optString("path"));if(i.getItemId()==4)openAssistant(f);if(i.getItemId()==1){portableExport=true;backup(f);}if(i.getItemId()==5){portableExport=false;backup(f);}if(i.getItemId()==2)error("Project location",f.getAbsolutePath()+"\n\nKeep a backup of the whole folder. Default projects live under Internal storage/BYG/Projects and remain separate from private chat/key storage.");if(i.getItemId()==3){try{ProjectRegistry.hide(this,f);render();message("Removed from the list only. Project files were not deleted. Use Delete project to remove the saved folder.");}catch(IOException e){error("List not changed",e.getMessage());}}if(i.getItemId()==6)deleteProject(p);return true;});m.show();
    }
    private ProjectTrash projectTrash()throws IOException{
        List<File> protectedRoots=new ArrayList<>();Collections.addAll(protectedRoots,getDataDir(),getFilesDir(),getCacheDir(),Environment.getExternalStorageDirectory(),WorkspacePaths.brandRoot(),workspace(),new File(WorkspacePaths.brandRoot(),"Projects"),WorkspacePaths.previousProjects(),WorkspacePaths.imports(),WorkspacePaths.exports());
        for(String name:new String[]{"config","byg-conversations-v1","byg-agent-actions","ai-backups","byg-project-trash-v1"})protectedRoots.add(new File(getFilesDir(),name));
        for(String name:new String[]{"shared_prefs","databases","no_backup"})protectedRoots.add(new File(getDataDir(),name));
        for(String name:new String[]{Environment.DIRECTORY_DOCUMENTS,Environment.DIRECTORY_DOWNLOADS,Environment.DIRECTORY_DCIM,Environment.DIRECTORY_PICTURES,Environment.DIRECTORY_MOVIES,Environment.DIRECTORY_MUSIC})protectedRoots.add(Environment.getExternalStoragePublicDirectory(name));
        return new ProjectTrash(new File(getFilesDir(),"byg-project-trash-v1"),protectedRoots);
    }
    private void projectFolderCheck()throws IOException{
        if(!WorkspacePaths.hasFileAccess(this))throw new IOException("Allow file access in Workspace options before moving/restoring/deleting saved project folders.");
        ProjectUseState.assertIdle(this);
    }
    private void deleteProject(JSONObject project){
        if(TRASH_BUSY.get()){error("Project operation running","Wait for the current project-file operation to finish.");return;}
        try{projectFolderCheck();ProjectTrash trash=projectTrash();ProjectTrash.Plan plan=trash.prepare(new File(project.optString("path")));String name=project.optString("name",plan.original.getName());
            LinearLayout body=column();body.setPadding(dp(20),dp(8),dp(20),dp(12));TextView details=text(name+"\n\nSaved folder to remove:\n"+plan.original+"\n\nThe entire folder will MOVE to recoverable BYG Trash beside this project. It will disappear from its original saved location, not just the Home list. No automatic expiry.\n\nSave and close all editor/game windows and stop Chat/Agents/asset work first. Other projects, exported backups and BYG app-private chat/API settings are not deleted.",12,WHITE,false);details.setTextIsSelectable(true);body.addView(details);space(body,14);
            CheckBox consent=new CheckBox(this);consent.setText("This is the folder I want to remove; I saved and closed it.");consent.setTextColor(WHITE);consent.setButtonTintList(android.content.res.ColorStateList.valueOf(WHITE));consent.setTag("project_delete_consent");body.addView(consent);ScrollView scroll=new ScrollView(this);scroll.addView(body);
            AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Delete project?").setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Move to Trash",null).create();
            dialog.setOnShowListener(v->{styleDialog(dialog);Button apply=dialog.getButton(-1);apply.setTag("project_move_to_trash");apply.setEnabled(false);apply.setAlpha(.4f);consent.setOnCheckedChangeListener((x,on)->{apply.setEnabled(on);apply.setAlpha(on?1f:.4f);});apply.setOnClickListener(x->{if(!consent.isChecked())return;dialog.dismiss();runTrashTask("Moving project to Trash…",()->{
                ProjectTrash.Entry moved=trash.move(plan,name,this::projectFolderCheck);String note="Original folder removed:\n"+moved.original+"\n\nRecoverable Trash:\n"+moved.payload+"\n\nRestore or delete permanently from Workspace options → Project Trash. Exported backups and other copies were kept.";
                try{ProjectRegistry.hide(this,moved.original);if(moved.original.getPath().equals(prefs.getString("last_editor_project","")))prefs.edit().remove("last_editor_project").commit();}catch(IOException ex){note+="\n\nFiles were moved, but list bookkeeping needs recovery: "+ex.getMessage();}
                return note+(moved.warning.isEmpty()?"":"\n\n"+moved.warning);
            });});});dialog.show();
        }catch(IOException ex){error("Project deletion blocked",ex.getMessage());}
    }
    private void showProjectTrash(){
        if(TRASH_BUSY.get()){error("Project operation running","Wait for the current project-file operation to finish.");return;}
        try{ProjectTrash trash=projectTrash();List<ProjectTrash.Entry> entries=trash.list();if(entries.isEmpty()){error("Project Trash","No recoverable project folders are currently recorded in BYG Trash. Trash has no automatic expiry. List-only removals do not move files here.");return;}
            String[] labels=new String[entries.size()];for(int i=0;i<labels.length;i++){ProjectTrash.Entry e=entries.get(i);labels[i]=e.name+"\n"+e.original+(e.phase.equals("partially_deleted")?"\nPermanent deletion was interrupted — remaining files only":"");}
            AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Project Trash").setItems(labels,(d,index)->trashEntry(trash,entries.get(index))).setNegativeButton("Close",null).create();dialog.setOnShowListener(v->styleDialog(dialog));dialog.show();
        }catch(IOException ex){error("Trash needs attention",ex.getMessage()+"\nExisting files and private journal records were not reset.");}
    }
    private void trashEntry(ProjectTrash trash,ProjectTrash.Entry entry){
        String date=new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",Locale.US).format(new java.util.Date(entry.deletedAt));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(entry.name).setMessage("Original saved folder:\n"+entry.original+"\n\nActual Trash files:\n"+entry.payload+"\n\nMoved: "+date+"\n\nRestore never overwrites an occupied original path. Permanent deletion is a separate irreversible confirmation. Private chat/key storage and exported backups are separate."+(entry.phase.equals("partially_deleted")?"\n\nWarning: a prior permanent deletion started. Some files may already be gone; Restore can only recover remaining files if project.godot is intact.":"")+(entry.warning.isEmpty()?"":"\n\n"+entry.warning))
            .setNegativeButton("Close",null).setPositiveButton("Restore",(d,n)->runTrashTask("Restoring project…",()->{
                ProjectTrash.Entry restored=trash.restore(entry.id,this::projectFolderCheck);String note="Project files restored to:\n"+restored.original;
                try{ProjectRegistry.remember(this,restored.original,guessDimension(restored.original));}catch(IOException ex){note+="\n\nFiles were restored. Open this existing folder manually if the project list cannot be updated: "+ex.getMessage();}
                return note+(restored.warning.isEmpty()?"":"\n\n"+restored.warning);
            })).setNeutralButton("Delete permanently…",(d,n)->confirmPermanentDelete(trash,entry)).create();dialog.setOnShowListener(v->styleDialog(dialog));dialog.show();
    }
    private void confirmPermanentDelete(ProjectTrash trash,ProjectTrash.Entry entry){
        try{projectFolderCheck();}catch(IOException ex){error("Permanent deletion blocked",ex.getMessage());return;}
        LinearLayout body=column();body.setPadding(dp(20),dp(8),dp(20),dp(12));TextView detail=text(entry.name+"\n\nPermanently remove ALL remaining files in this specific Trash folder:\n"+entry.payload+"\n\nOriginal project location:\n"+entry.original+"\n\nThis cannot be undone by BYG. No other project, private chat/API key or separately exported backup is selected.",12,WHITE,false);detail.setTextIsSelectable(true);body.addView(detail);space(body,12);CheckBox consent=new CheckBox(this);consent.setText("I understand these Trash project files cannot be restored after permanent deletion.");consent.setTextColor(WHITE);consent.setButtonTintList(android.content.res.ColorStateList.valueOf(WHITE));consent.setTag("project_permanent_consent");body.addView(consent);ScrollView scroll=new ScrollView(this);scroll.addView(body);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Delete permanently?").setView(scroll).setNegativeButton("Cancel",null).setPositiveButton("Delete permanently",null).create();dialog.setOnShowListener(v->{styleDialog(dialog);Button apply=dialog.getButton(-1);apply.setTag("project_delete_forever");apply.setEnabled(false);apply.setAlpha(.4f);consent.setOnCheckedChangeListener((x,on)->{apply.setEnabled(on);apply.setAlpha(on?1f:.4f);});apply.setOnClickListener(x->{if(!consent.isChecked())return;dialog.dismiss();runTrashTask("Permanently deleting selected Trash files…",()->{ProjectTrash.Entry removed=trash.deleteForever(entry.id,this::projectFolderCheck);return "Selected Trash project files permanently deleted. Other project folders and exported backups were not selected."+(removed.warning.isEmpty()?"":"\n\n"+removed.warning);});});});dialog.show();
    }
    private interface TrashTask {String run()throws IOException;}
    private void runTrashTask(String heading,TrashTask task){
        if(!TRASH_BUSY.compareAndSet(false,true)){error("Project operation running","Wait for the current project-file operation to finish.");return;}
        ProgressDialog progress=new ProgressDialog(this);progress.setMessage(heading);progress.setIndeterminate(true);progress.setCancelable(false);progress.show();
        new Thread(()->{String result="",failure="";try{result=task.run();}catch(Exception ex){failure=ex.getMessage()==null?ex.toString():ex.getMessage();}final String note=result,problem=failure;
            runOnUiThread(()->{TRASH_BUSY.set(false);if(isFinishing()||isDestroyed())return;progress.dismiss();render();if(!problem.isEmpty()){error("Project operation not completed",problem+"\n\nInspect the actual project/Trash paths before retrying. Existing journal records were kept.");return;}
                AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Project files updated").setMessage(note).setNegativeButton("Close",null).setPositiveButton("Open Project Trash",(d,n)->showProjectTrash()).create();dialog.setOnShowListener(v->styleDialog(dialog));dialog.show();
            });
        },"BYG-ProjectTrash").start();
    }
    private File appExternal() { File f=getExternalFilesDir(null);return f!=null?f:getFilesDir(); }
    private boolean publicAccess() { return Build.VERSION.SDK_INT>=30?Environment.isExternalStorageManager():checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)==PackageManager.PERMISSION_GRANTED; }
    private File workspace() { return ProjectRegistry.workspace(this); }
    private void importByg(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType("*/*");try{startActivityForResult(i,IMPORT_BYG);}catch(Exception e){error("Import unavailable",e.getMessage());}}
    private void storagePermission() {
        if(Build.VERSION.SDK_INT>=30){try{startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,Uri.parse("package:"+getPackageName())));}catch(Exception e){startActivity(new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION));}}
        else requestPermissions(new String[]{Manifest.permission.READ_EXTERNAL_STORAGE,Manifest.permission.WRITE_EXTERNAL_STORAGE},REQUEST_STORAGE);
    }
    private void chooseFolder(int request) { Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);try{startActivityForResult(i,request);}catch(Exception e){pathDialog(request);} }
    private void pathDialog(int request) {
        EditText input=field("/storage/emulated/0/BYG/Projects/MyProject","");LinearLayout body=column();body.setPadding(dp(22),dp(10),dp(22),dp(5));body.addView(text("Enter a local folder path. Cloud/document-provider-only paths cannot be opened by the native engine.",12,MUTED,false));space(body,12);body.addView(input,fill(49));AlertDialog d=new AlertDialog.Builder(this).setTitle(request==PICK_PROJECT?"Open project folder":"Workspace folder").setView(body).setNegativeButton("Cancel",null).setPositiveButton("Use folder",(v,w)->applyFolder(new File(input.getText().toString().trim()),request)).create();d.setOnShowListener(v->styleDialog(d));d.show();
    }
    private File resolveTree(Uri uri) {
        try{
            if("com.android.externalstorage.documents".equals(uri.getAuthority())){
                String[] id=DocumentsContract.getTreeDocumentId(uri).split(":",2);File base="primary".equalsIgnoreCase(id[0])?Environment.getExternalStorageDirectory():new File("/storage/"+id[0]);return id.length>1?new File(base,id[1]):base;
            }
        }catch(Exception ignored){}
        return null;
    }
    private void applyFolder(File dir,int request) {
        if(!dir.isDirectory()){error("Folder unavailable","This folder is not accessible. For public storage, enable Allow file access in Workspace options.");return;}
        if(request==PICK_WORKSPACE){if(!dir.canWrite()){error("Workspace is read-only","Allow file access or choose a writable local folder.");return;}prefs.edit().putString("workspace",dir.getAbsolutePath()).apply();render();message("Workspace changed. Existing project files were not moved.");}
        else {if(!new File(dir,"project.godot").isFile()){error("Select the project root","Choose the project root, not its parent. Import ordinary project ZIPs or BYG archives using Import project.");return;}remember(dir,guessDimension(dir));render();openProject(dir);}
    }
    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);if(result!=RESULT_OK||data==null||data.getData()==null){if(request==SAVE_BACKUP)pendingBackup=null;return;}
        Uri uri=data.getData();
        if(request==IMPORT_BYG){ProgressDialog progress=new ProgressDialog(this);progress.setMessage("Importing BYG project to a new BYG/Projects folder…");progress.setCancelable(false);progress.show();new Thread(()->{File imported=null;String failure="";try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Cannot read project package.");imported=BygProjectArchive.importPackage(in,WorkspacePaths.requireProjects(this));ProjectRegistry.remember(this,imported,0);}catch(IOException e){failure=e.getMessage();}final File f=imported;final String problem=failure;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;progress.dismiss();if(f!=null&&problem.isEmpty()){render();message("BYG project imported. No code was opened or run. Open only trusted projects.");}else error("Project import failed",problem);});},"BygProjectImport").start();return;}

        if(request==PICK_PROJECT||request==PICK_WORKSPACE){try{getContentResolver().takePersistableUriPermission(uri,data.getFlags()&(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION));}catch(Exception ignored){}File dir=resolveTree(uri);if(dir==null){error("Choose a local device folder","The native engine needs a real filesystem directory, not a cloud-only document URI. You can also enter its local path manually.");pathDialog(request);}else applyFolder(dir,request);}
        else if(request==SAVE_BACKUP&&pendingBackup!=null){File project=pendingBackup;pendingBackup=null;ProgressDialog progress=new ProgressDialog(this);progress.setMessage("Backing up project files…");progress.setIndeterminate(true);progress.setCancelable(false);progress.show();new Thread(()->{String failure=null;try(OutputStream raw=getContentResolver().openOutputStream(uri,"wt")){if(raw==null)throw new IOException("Unable to open the destination.");try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(raw))){BygProjectArchive.write(project,zip);}}catch(Exception e){failure=e.toString();}final String error=failure;runOnUiThread(()->{if(!isFinishing())progress.dismiss();if(error==null)message("Project backup saved.");else error("Backup did not finish",error);});},"byg-project-backup").start();}
    }
    private void backup(File project){pendingBackup=project;Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.addCategory(Intent.CATEGORY_OPENABLE);i.setType(portableExport?"application/octet-stream":"application/zip");i.putExtra(Intent.EXTRA_TITLE,project.getName()+(portableExport?".byg":".zip"));try{WorkspacePaths.preferExportLocation(this,i);startActivityForResult(i,SAVE_BACKUP);}catch(Exception e){pendingBackup=null;error("Backup unavailable",e.toString());}}
    private List<JSONObject> readProjects(){List<JSONObject> out=new ArrayList<>();try{JSONArray a=new JSONArray(prefs.getString("projects","[]"));for(int i=0;i<a.length();i++){JSONObject p=a.optJSONObject(i);if(p!=null&&!p.optString("path").isEmpty()&&!prefs.getStringSet("ignored",Collections.emptySet()).contains(p.optString("path")))out.add(p);}}catch(Exception ignored){}return out;}
    private void writeProjects(List<JSONObject> list){JSONArray a=new JSONArray();for(JSONObject p:list)a.put(p);prefs.edit().putString("projects",a.toString()).apply();}
    private void remember(File dir,int dim){try{String path=dir.getCanonicalPath();List<JSONObject> list=readProjects();list.removeIf(o->o.optString("path").equals(path));JSONObject p=new JSONObject();p.put("path",path);p.put("name",readProjectName(dir));p.put("dimension",dim);p.put("opened",System.currentTimeMillis());list.add(p);writeProjects(list);Set<String> ignored=new HashSet<>(prefs.getStringSet("ignored",new HashSet<String>()));ignored.remove(path);prefs.edit().putStringSet("ignored",ignored).apply();}catch(Exception e){message("Project opened, but the recent-project list could not be updated.");}}
    private void discoverProjects(List<JSONObject> list){Set<String> known=new HashSet<>();for(JSONObject p:list)known.add(p.optString("path"));Set<String> ignored=prefs.getStringSet("ignored",new HashSet<String>());int count=0;for(File base:new File[]{workspace(),WorkspacePaths.previousProjects()}){File[] dirs=base.listFiles();if(dirs==null)continue;for(File f:dirs){if(++count>2000)return;if(!f.isDirectory()||!new File(f,"project.godot").isFile())continue;try{String path=f.getCanonicalPath();if(known.contains(path)||ignored.contains(path))continue;JSONObject p=new JSONObject();p.put("path",path);p.put("name",readProjectName(f));p.put("dimension",guessDimension(f));p.put("opened",new File(f,"project.godot").lastModified());list.add(p);known.add(path);}catch(Exception ignoredError){}}}}

    private String readProjectName(File dir){try{String source=readFile(new File(dir,"project.godot"),1024*1024);java.util.regex.Matcher m=java.util.regex.Pattern.compile("(?m)^config/name\\s*=\\s*\"((?:\\\\.|[^\"])*)\"").matcher(source);if(m.find())return m.group(1).replace("\\\"","\"").replace("\\\\","\\");}catch(Exception ignored){}return dir.getName();}
    private int guessDimension(File dir){try{String scene=readFile(new File(dir,"scenes/Main.tscn"),65536);if(scene.contains("type=\"Node3D\""))return 3;if(scene.contains("type=\"Node2D\""))return 2;}catch(Exception ignored){}return 0;}
    private String asset(String path)throws IOException{try(InputStream in=getAssets().open(path)){return readStream(in,1024*1024);}}
    private String readFile(File path,int max)throws IOException{try(InputStream in=new FileInputStream(path)){return readStream(in,max);}}
    private String readStream(InputStream in,int max)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buffer=new byte[8192];int n;while((n=in.read(buffer))!=-1){if(out.size()+n>max)throw new IOException("File exceeds the size limit.");out.write(buffer,0,n);}return new String(out.toByteArray(),StandardCharsets.UTF_8);}
    private void installTheme(boolean overwrite)throws IOException{
        File folder=new File(getFilesDir(),"config/byg");
        if(!folder.exists()&&!folder.mkdirs())throw new IOException("Cannot create the settings folder.");
        File custom=new File(folder,"byg_theme.tres");
        if(!custom.exists()||overwrite)try(OutputStream out=new FileOutputStream(custom)){out.write(asset("byg/byg_theme.tres").getBytes(StandardCharsets.UTF_8));}
        File target=new File(folder,"editor_settings-4.7.tres");
        String chosen=ProjectFactory.quote(workspace().getAbsolutePath());
        String key="filesystem/directories/default_project_path";
        String defaultLine=key+" = \""+chosen+"\"";
        String current=target.exists()?readFile(target,4*1024*1024):"";
        java.util.regex.Pattern pattern=java.util.regex.Pattern.compile("(?m)^filesystem/directories/default_project_path[ \t]*=[^\r\n]*$");
        java.util.regex.Matcher match=pattern.matcher(current);
        boolean present=match.find();String existing=present?match.group():"";
        String value=present?existing.substring(existing.indexOf('=')+1).trim():"";
        boolean customPath=present&&!value.isEmpty()&&!value.equals("\"\"");
        if(target.exists()&&!overwrite){
            // Previous builds had no managed native project-path property.
            // Supply only a missing/blank default. Every explicit user choice,
            // including the old Documents location, remains exactly as saved.
            String next=current;
            if(!present)next=current+"\n"+defaultLine+"\n";
            else if(!customPath)next=match.replaceFirst(java.util.regex.Matcher.quoteReplacement(defaultLine));
            if(!next.equals(current))writeSettings(target,next);
            return;
        }
        String settings=asset("byg/editor_settings-4.7.tres").replace("@BYG_THEME@",ProjectFactory.quote(custom.getAbsolutePath()));
        // Restoring monochrome theme defaults must not reset a chosen folder.
        settings=settings.replace(key+" = \"@BYG_PROJECTS@\"",customPath?existing:defaultLine);
        writeSettings(target,settings);
    }
    private void writeSettings(File target,String text)throws IOException{
        File temporary=new File(target.getParentFile(),target.getName()+".byg-tmp");
        try(FileOutputStream out=new FileOutputStream(temporary)){out.write(text.getBytes(StandardCharsets.UTF_8));out.getFD().sync();}
        if(!temporary.renameTo(target)){temporary.delete();throw new IOException("Could not update native settings. Existing settings were kept.");}
    }

    private void capabilities(){error("The real editor, not a demo","BYG native editor: 2D and 3D scene trees, GDScript, signals, animation, physics, shaders, asset import, and project export workflows. No project is preloaded.\n\nAlways save before opening another project from the BYG workspace; switching can restart the editor.\n\nOn phones: use landscape. Touch gestures are enabled; a keyboard and mouse improve complex editing. Compatibility rendering is the default.\n\nGame APK export needs matching 4.7.2 export templates. Full Gradle/plugin exports additionally need the separate open-source GABE build environment or a desktop build setup; it is not bundled. GABE pairing with this rebranded package is not verified; desktop is the fallback. C#/.NET is not supported by the Android editor.\n\nThe supplied APK is the engine/editor itself, signed with its own independent BYG release identity. It is not a game APK and has not been tested on your physical phone.");}
    private void licenses(){
        try {
            StringBuilder legal=new StringBuilder("BYG Native Engine "+BygBrand.VERSION+"\nBYG owner and developer: "+BygBrand.OWNER_NAME+" — "+BygBrand.OWNER_ROLE+"\nBased on Godot Engine 4.7.2 (MIT).\n\nThe native core and Android workspace are built from the included pinned open-source source tree with BYG identity and branding. No engine logo or splash is mandatory in your games. Legal acknowledgments are preserved.\n\n");
            for(String file:new String[]{"LICENSE-BYG.txt","LICENSE-GODOT.txt","ANDROID-NOTICES.txt","Apache-2.0.txt","LICENSE-BOUNCYCASTLE.txt","LLVM-libcxx-LICENSE.txt","LICENSE-OPENXR-VENDORS.txt","OFL-NotoSans.txt","COPYRIGHT-GODOT.txt","AUTHORS-GODOT.md"})legal.append("\n\n--- ").append(file).append(" ---\n\n").append(asset("byg/legal/"+file));
            ScrollView scroll=new ScrollView(this);TextView t=text(legal.toString(),11,MUTED,false);t.setPadding(dp(22),dp(12),dp(22),dp(16));t.setTextIsSelectable(true);scroll.addView(t);
            AlertDialog d=new AlertDialog.Builder(this).setTitle("About & open-source licenses").setView(scroll).setPositiveButton("Close",null).create();d.setOnShowListener(v->styleDialog(d));d.show();
        }catch(Exception e){error("Licenses",e.toString());}
    }
    private void styleDialog(AlertDialog dialog){if(dialog.getWindow()!=null)dialog.getWindow().setBackgroundDrawable(background(Color.rgb(24,24,24),LINE,12));for(int which:new int[]{AlertDialog.BUTTON_POSITIVE,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_NEUTRAL}){Button b=dialog.getButton(which);if(b!=null){b.setTextColor(WHITE);b.setAllCaps(false);}}}
    private void message(String value){Toast.makeText(this,value,Toast.LENGTH_LONG).show();}
    private void error(String title,String detail){AlertDialog d=new AlertDialog.Builder(this).setTitle(title).setMessage(detail).setPositiveButton("OK",null).create();d.setOnShowListener(v->styleDialog(d));d.show();}
    private final class Mark extends View { Mark(){super(BygHomeActivity.this);setContentDescription("BYG complete Slipstream logo, Build Your Game");} @Override protected void onDraw(Canvas canvas){super.onDraw(canvas);BygLogo.draw(canvas,getWidth(),getHeight());} }
}
