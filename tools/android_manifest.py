#!/usr/bin/env python3
"""Canonical BYG Android manifest. Repeat preparation must preserve a launcher.

Pure stdlib so idempotency/launcher regressions can run without build SDKs.
"""
from pathlib import Path
import xml.etree.ElementTree as ET

ANDROID='http://schemas.android.com/apk/res/android'
TOOLS='http://schemas.android.com/tools'
A='{'+ANDROID+'}'
ET.register_namespace('android',ANDROID)
ET.register_namespace('tools',TOOLS)
APP_ID='com.shakil.byg.editor'
HOME=APP_ID+'.BygHomeActivity'
OWNED=['BygHomeActivity','BygChatActivity','BygAssistantActivity','BygAssetsActivity','BygGenerationActivity','ModelPreviewActivity','BygArchiveActivity']
ENGINES=['com.reecedunn.espeak','com.github.olga_yakovleva.rhvoice.android','org.woheller69.ttsengine']

def launcher_components(root):
    app=root.find('application');out=[]
    if app is None or app.get(A+'enabled','true')=='false':return out
    for component in list(app):
        if component.tag not in ['activity','activity-alias'] or component.get(A+'enabled','true')=='false':continue
        for intent in component.findall('intent-filter'):
            actions={x.get(A+'name') for x in intent.findall('action')}
            categories={x.get(A+'name') for x in intent.findall('category')}
            if 'android.intent.action.MAIN' in actions and 'android.intent.category.LAUNCHER' in categories:out.append(component)
    return out

def configure_manifest(path):
    path=Path(path);tree=ET.parse(path);root=tree.getroot();app=root.find('application')
    if app is None:raise ValueError('Android application declaration is required')
    for key,value in {'label':'BYG','icon':'@mipmap/icon','enabled':'true','extractNativeLibs':'true','allowBackup':'false','usesCleartextTraffic':'true','fullBackupContent':'@xml/byg_backup_rules','dataExtractionRules':'@xml/byg_data_extraction_rules'}.items():app.set(A+key,value)
    screens=root.find('supports-screens')
    if screens is None:screens=ET.SubElement(root,'supports-screens')
    screens.set(A+'smallScreens','true')
    # Remove upstream aliases/XR entry points. All entry points, INCLUDING ones
    # already present from an earlier pass, are canonicalized again below.
    for element in list(app):
        if element.tag in ['activity-alias','profileable']:app.remove(element);continue
        if element.tag!='activity':continue
        name=element.get(A+'name','')
        if name.endswith('GodotXRGame'):app.remove(element);continue
        for intent in list(element.findall('intent-filter')):element.remove(intent)
        element.set(A+'exported','false')
        if name.endswith('GodotEditor'):element.set(A+'screenOrientation','sensorLandscape')
        if name.endswith(('GodotGame','EmbeddedGodotGame')):element.set(A+'label','BYG Preview')
    for permission in list(root.findall('uses-permission')):
        name=permission.get(A+'name','')
        if 'XR' in name.upper() or 'com.oculus' in name:root.remove(permission)
    queries=root.find('queries')
    if queries is None:queries=ET.SubElement(root,'queries')
    seen=set()
    for item in list(queries.findall('package')):
        name=item.get(A+'name')
        if name in seen:queries.remove(item)
        else:seen.add(name)
    for package in ENGINES:
        if package not in seen:ET.SubElement(queries,'package',{A+'name':package})
    for intent in list(queries.findall('intent')):
        if any(a.get(A+'name')=='android.intent.action.TTS_SERVICE' for a in intent.findall('action')):queries.remove(intent)
    intent=ET.SubElement(queries,'intent');ET.SubElement(intent,'action',{A+'name':'android.intent.action.TTS_SERVICE'})
    for short in OWNED:
        name=APP_ID+'.'+short;matches=[e for e in app.findall('activity') if e.get(A+'name')==name]
        activity=matches[0] if matches else ET.SubElement(app,'activity')
        for extra in matches[1:]:app.remove(extra)
        # Do not skip existing activities: that was the 1.0.0 launcher-loss bug.
        attrs={'name':name,'exported':'true' if name==HOME else 'false','enabled':'true','theme':'@style/BygHomeTheme','screenOrientation':'unspecified','windowSoftInputMode':'adjustResize'}
        for key,value in attrs.items():activity.set(A+key,value)
        for old in list(activity.findall('intent-filter')):activity.remove(old)
        if name==HOME:
            launcher=ET.SubElement(activity,'intent-filter')
            ET.SubElement(launcher,'action',{A+'name':'android.intent.action.MAIN'})
            ET.SubElement(launcher,'category',{A+'name':'android.intent.category.LAUNCHER'})
    for short,klass in [('BygLoading','BygLoadingPlugin'),('BygAssistant','BygAssistantPlugin')]:
        name='org.godotengine.plugin.v2.'+short;matches=[e for e in app.findall('meta-data') if e.get(A+'name')==name]
        item=matches[0] if matches else ET.SubElement(app,'meta-data')
        for extra in matches[1:]:app.remove(extra)
        item.set(A+'name',name);item.set(A+'value',APP_ID+'.'+klass)
    launchers=launcher_components(root)
    if len(launchers)!=1 or launchers[0].get(A+'name')!=HOME or launchers[0].get(A+'exported')!='true':raise AssertionError('Exactly one enabled/exported BYG Home MAIN/LAUNCHER is required')
    tree.write(path,encoding='utf-8',xml_declaration=True)
    return path
