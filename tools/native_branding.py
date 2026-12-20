#!/usr/bin/env python3
"""BYG native-editor chrome audit/patches. Preserve real engine APIs and credits."""
from pathlib import Path
from io import BytesIO
import base64,hashlib,json,re
from PIL import Image
from branding import ROOT,master_image,png_bytes,MASTER_SHA256
from build_native import VERSION

# Only app-facing chrome is renamed. Official formats/backends/docs/copyright
# remain truthful: project.godot, Godot Physics, Godot 3/4 compatibility and APIs.
RULES={
 'editor/editor_node.cpp':[
  ('TTRC("Editor Settings...")','TTRC("BYG Editor Settings...")'),
  ('TTRC("Project Settings...")','TTRC("BYG Project Settings...")'),
  ('TTRC("Open Editor Settings Folder")','TTRC("Open BYG Settings Folder")'),
  ('About Godot...','About BYG...'),('About Godot','About BYG'),
  ('Support Godot Development','Support Upstream Development'),
  ('Files have been modified outside Godot','Files have been modified outside BYG'),
  ('this version of Godot, so it can\'t be opened','this BYG build, so it can\'t be opened')],
 'editor/project_manager/project_manager.cpp':[
  ('About Godot','About BYG'),('It looks like Godot crashed','It looks like BYG crashed'),
  ('this version of\\nGodot uses','this BYG build\\nuses'),('this build of Godot does not have','this BYG build does not have'),
  ('not supported by this build of Godot','not supported by this BYG build')],
 'editor/project_manager/project_dialog.cpp':[
  ('create a Godot project in a non-empty folder','create a BYG project in a non-empty folder')],
 'editor/script/script_editor_plugin.cpp':[
  ('Files have been modified outside Godot','Files have been modified outside BYG'),
  ('%s - Godot Engine','%s - BYG')],
 'editor/run/game_view_plugin.cpp':[('%s - Godot Engine','%s - BYG')],
 'editor/docks/editor_dock_manager.cpp':[('%s - Godot Engine','%s - BYG')],
 'editor/run/editor_run_bar.cpp':[('Godot opened the project in Recovery Mode','BYG opened the project in Recovery Mode')],
 'editor/settings/editor_settings_dialog.cpp':[('TTRC("Editor Settings")','TTRC("BYG Editor Settings")')],
 'editor/settings/project_settings_editor.cpp':[('TTRC("Project Settings (project.godot)")','TTRC("BYG Project Settings (project.godot)")')],
 'editor/settings/editor_feature_profile.cpp':[('Godot Feature Profile','BYG Feature Profile')],
 'editor/gui/editor_about.cpp':[
  ('Thanks from the Godot community!','About BYG & Open-Source Credits'),
  ('TTRC("Authors")','TTRC("Upstream Contributors")')],
 'editor/gui/credits_roll.cpp':[('Thank you for choosing Godot Engine!','Thank you for choosing BYG!')],
}


def put(path,data):
    path=Path(path)
    if not path.exists() or path.read_bytes()!=data:path.write_bytes(data)


def apply_native_branding(source):
    source=Path(source);evidence=[]
    for rel,rules in RULES.items():
        path=source/rel
        if not path.is_file():raise RuntimeError('Native branding audit target missing: '+rel)
        text=path.read_text()
        for old,new in rules:
            before=text.count(old);text=text.replace(old,new)
            if old in text or new not in text:raise RuntimeError('Native branding rule not applied: '+rel+' / '+old)
            evidence.append({'file':rel,'old_ui_text':old,'new_ui_text':new,'replaced_this_pass':before,'present_after_patch':True})
        put(path,text.encode())
    # About used a DIFFERENT stock wordmark (Logo.svg) from toolbar Godot.svg.
    # Supply the whole immutable design as a display image, never an extraction.
    png=png_bytes(master_image());encoded=base64.b64encode(png).decode('ascii')
    logo=('<svg xmlns="http://www.w3.org/2000/svg" xmlns:xlink="http://www.w3.org/1999/xlink" width="160" height="94" viewBox="0 0 960 560"><image width="960" height="560" xlink:href="data:image/png;base64,'+encoded+'"/></svg>').encode()
    put(source/'editor/icons/Logo.svg',logo)
    path=source/'editor/gui/editor_about.cpp';text=path.read_text();marker='// BYG distribution owner; upstream notices below remain intact.'
    if marker not in text:
        needle='_about_text_label->set_text(\n'
        if needle not in text:raise RuntimeError('Native About owner insertion point missing')
        text=text.replace(needle,needle+'                    '+marker+'\n                    String(U"BYG '+VERSION+'\\nSHAKIL — OWNER & DEVELOPER\\n\\n") +\n',1)
    text=re.sub(r'BYG \d+\.\d+\.\d+\\nSHAKIL', lambda m:'BYG '+VERSION+'\\nSHAKIL',text)
    put(path,text.encode())
    path=source/'editor/gui/editor_version_button.cpp';text=path.read_text()
    text=text.replace('return GODOT_VERSION_FULL_CONFIG;','return "'+VERSION+'";')
    text=text.replace('main = "v" GODOT_VERSION_FULL_BUILD;','main = "BYG '+VERSION+' (Godot 4.7.2 engine)";')
    text=text.replace('main = GODOT_VERSION_FULL_NAME;','main = "BYG '+VERSION+'";')
    text=re.sub(r'(?m)(return|main =) "(?:BYG )?\d+\.\d+\.\d+( \(Godot 4\.7\.2 engine\))?";',lambda m:m[1]+' "'+('BYG ' if m[1]=='main =' else '')+VERSION+(m[2] or '')+'";',text)
    put(path,text.encode())
    # Android's native project-manager default must agree with the Java root.
    path=source/'editor/settings/editor_settings.cpp';text=path.read_text()
    if 'BYG shared-storage project default' not in text:
        line='\tconst String fs_dir_default_project_path = OS::get_singleton()->has_environment("HOME") ? OS::get_singleton()->get_environment("HOME") : OS::get_singleton()->get_system_dir(OS::SYSTEM_DIR_DOCUMENTS);'
        if line not in text:raise RuntimeError('Native default-project-path policy insertion point missing')
        replacement='''#ifdef ANDROID_ENABLED
    // BYG shared-storage project default; explicit shared access, not Android/data.
    const String fs_dir_default_project_path = OS::get_singleton()->get_system_dir(OS::SYSTEM_DIR_DOCUMENTS, true).get_base_dir().path_join("BYG").path_join("Projects");
#else
'''+line+'''
#endif'''
        text=text.replace(line,replacement,1)
    put(path,text.encode())
    # Clear BYG ownership in the editor output console; upstream copyright stays.
    path=source/'editor/editor_log.cpp';text=path.read_text()
    marker='// BYG native output identity'
    if marker not in text:
        needle='\tadd_message(GODOT_VERSION_FULL_NAME " (c)'
        index=text.find(needle)
        if index<0:raise RuntimeError('Native output identity insertion point missing')
        text=text[:index]+'\t'+marker+'\n\tadd_message("BYG '+VERSION+' - SHAKIL - OWNER & DEVELOPER");\n'+text[index:]
    text=re.sub(r'BYG \d+\.\d+\.\d+ - SHAKIL', 'BYG '+VERSION+' - SHAKIL',text)
    put(path,text.encode())
    report={'brand':'BYG','version':VERSION,'source_ui_rules':evidence,'rule_count':len(evidence),'about_logo_master_sha256':MASTER_SHA256,'about_uses_complete_master':True,'about_owner':'SHAKIL - OWNER & DEVELOPER','native_android_workspace_default':'Internal storage/BYG/Projects','kept_truthful_technical_identifiers':['project.godot','Godot-compatible version/format warnings','Godot Physics','official Godot documentation/API names','required engine/third-party copyrights'],'native_compilation_required':True,'physical_native_ui_tested':False}
    (ROOT/'docs/native-branding-source-audit.json').write_text(json.dumps(report,indent=2,ensure_ascii=False)+'\n')
    return report
