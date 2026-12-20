#!/usr/bin/env python3
"""Install BYG-owned source/resources into the official source Android modules."""
from pathlib import Path
import json,shutil,re,xml.etree.ElementTree as ET
from branding import ROOT,MASTER_NAME,master_bytes,prepare_logo_assets,rebrand_android_assets
from loading_branding import install_loading_resources,install_loading_assets
from fetch_deps import fetch
from android_manifest import configure_manifest
from build_native import VERSION,VERSION_CODE
from prepare_native import put
A='{http://schemas.android.com/apk/res/android}'
ET.register_namespace('android','http://schemas.android.com/apk/res/android')
ET.register_namespace('tools','http://schemas.android.com/tools')

def prepare_android(source):
    source=Path(source);android=source/'platform/android/java';editor=android/'editor';main=editor/'src/main';lib=android/'lib/src/main'
    prepare_logo_assets()
    target=main/'java/com/shakil/byg/editor';target.mkdir(parents=True,exist_ok=True)
    for p in (ROOT/'android/src/com/shakil/byg/editor').glob('*.java'):put(target/p.name,p.read_bytes())
    # All shipped legacy/adaptive icons and splash layers use the same whole logo.
    for resources in [main,lib]:rebrand_android_assets(resources)
    for secret in (main/'assets').rglob('*'):
        if secret.is_file() and secret.suffix.lower() in ['.keystore','.jks','.p12','.pfx','.pk8']:secret.unlink()
    assets=main/'assets/byg';assets.mkdir(parents=True,exist_ok=True);install_loading_assets(assets)
    for name in ['icon.svg','editor_settings-4.7.tres','byg_theme.tres']:put(assets/name,(ROOT/'branding'/name).read_bytes())
    legal=assets/'legal';legal.mkdir(exist_ok=True)
    for src,name in [('LICENSE.txt','LICENSE-GODOT.txt'),('COPYRIGHT.txt','COPYRIGHT-GODOT.txt'),('AUTHORS.md','AUTHORS-GODOT.md')]:put(legal/name,(source/src).read_bytes())
    put(legal/'LICENSE-BYG.txt',(ROOT/'LICENSE').read_bytes())
    for p in (ROOT/'legal').iterdir():
        if p.is_file() and p.name not in ['LICENSE.txt','COPYRIGHT.txt','AUTHORS.md']:put(legal/p.name,p.read_bytes())
    libs=editor/'libs';libs.mkdir(exist_ok=True)
    for p in fetch():put(libs/p.name,p.read_bytes())
    # Required project-controlled identity. Never fall back to a debug/reused key.
    p=editor/'build.gradle';s=p.read_text()
    s=s.replace('applicationId "org.godotengine.editor.v4"','applicationId "com.shakil.byg.editor"').replace('versionCode generateVersionCode()','versionCode 10100').replace('versionName generateVersionName()','versionName "1.0.0"').replace('editorAppName: "Godot Engine 4"','editorAppName: "BYG"')
    s=re.sub(r'(?m)^(\s*)versionCode\s+\d+\s*$',lambda m:m[1]+'versionCode '+str(VERSION_CODE),s)
    s=re.sub(r'(?m)^(\s*)versionName\s+"[^"]+"\s*$',lambda m:m[1]+'versionName "'+VERSION+'"',s)
    s=s.replace('signingConfig signingConfigs.debug','signingConfig signingConfigs.release')
    s=s.replace('GODOT_ANDROID_SIGN_KEYSTORE','BYG_ANDROID_SIGN_KEYSTORE').replace('GODOT_ANDROID_KEYSTORE_ALIAS','BYG_ANDROID_KEYSTORE_ALIAS').replace('GODOT_ANDROID_SIGN_PASSWORD','BYG_ANDROID_SIGN_PASSWORD')
    marker='        release {\n            if (hasReleaseSigningConfigs())'
    if marker in s:
        start=s.index(marker)
        end=s.index('\n        }',start)+len('\n        }')
        s=s[:start]+'''        release {
            if (!hasReleaseSigningConfigs()) throw new GradleException("The private BYG release identity is required; no debug-key fallback.")
            signingConfig signingConfigs.release
        }'''+s[end:]
    s=s.replace('        ndk { debugSymbolLevel \'NONE\' }','        ndk { debugSymbolLevel \'NONE\'; abiFilters "arm64-v8a" }')
    if 'META-INF/LICENSE*' not in s:s=s.replace('    packagingOptions {', "    packagingOptions {\n        resources { excludes += ['META-INF/LICENSE*', 'META-INF/NOTICE*', 'META-INF/DEPENDENCIES', 'META-INF/INDEX.LIST', 'META-INF/versions/9/module-info.class'] }",1)
    # Native source output is extracted at install time and compressed in the APK.
    if 'useLegacyPackaging = true' not in s:s=s.replace('    packagingOptions {','    packagingOptions {\n        jniLibs { useLegacyPackaging = true }',1)
    if 'checkReleaseBuilds false' not in s:s=s.replace('    compileSdkVersion versions.compileSdk','    lintOptions { checkReleaseBuilds false; abortOnError false }\n    compileSdkVersion versions.compileSdk',1)
    put(p,s.encode())
    lib_gradle=android/'lib/build.gradle'
    lib_text=lib_gradle.read_text()
    if 'checkReleaseBuilds false' not in lib_text:put(lib_gradle,lib_text.replace('    lintOptions {','    lintOptions {\n        checkReleaseBuilds false').encode())
    p=android/'settings.gradle';put(p,p.read_text().replace('rootProject.name = "Godot"','rootProject.name = "BYG"').encode())
    p=android/'app/config.gradle';put(p,p.read_text().replace('appId = "com.godot.game"','appId = "com.shakil.byg.game"').encode())
    configure_manifest(main/'AndroidManifest.xml')
    values=main/'res/values';values.mkdir(parents=True,exist_ok=True)
    put(values/'byg_theme.xml',b'''<?xml version="1.0" encoding="utf-8"?><resources><style name="BygHomeTheme" parent="@android:style/Theme.Material.NoActionBar"><item name="android:windowActionModeOverlay">true</item><item name="android:fontFamily">sans</item><item name="android:colorAccent">#eeeeee</item><item name="android:windowLightStatusBar">false</item><item name="android:windowBackground">#080808</item><item name="android:statusBarColor">#080808</item><item name="android:navigationBarColor">#080808</item></style></resources>''')
    xml=main/'res/xml';xml.mkdir(parents=True,exist_ok=True)
    put(xml/'byg_backup_rules.xml',b'<full-backup-content><exclude domain="root" path="."/><exclude domain="file" path="."/><exclude domain="sharedpref" path="."/><exclude domain="database" path="."/></full-backup-content>')
    put(xml/'byg_data_extraction_rules.xml',b'<data-extraction-rules><cloud-backup><exclude domain="root" path="."/><exclude domain="file" path="."/><exclude domain="sharedpref" path="."/></cloud-backup><device-transfer><exclude domain="root" path="."/><exclude domain="file" path="."/><exclude domain="sharedpref" path="."/></device-transfer></data-extraction-rules>')
    labels=main/'res/values/strings.xml'
    if labels.is_file():put(labels,labels.read_text().replace('>Godot Play window<','>BYG Play window<').encode())
    install_loading_resources(main)
    sdk=Path.home()/'.cache/byg-build/sdk';put(android/'local.properties',('sdk.dir='+str(sdk)+'\n').encode())
    put(android/'gradle.properties',b'org.gradle.jvmargs=-Xmx512m -XX:MaxMetaspaceSize=320m\norg.gradle.workers.max=1\nkotlin.compiler.execution.strategy=in-process\nandroid.useAndroidX=true\nandroid.suppressUnsupportedCompileSdk=36\n')
    return android

if __name__=='__main__':
    from prepare_native import SOURCE
    print(prepare_android(SOURCE))
