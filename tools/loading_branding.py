#!/usr/bin/env python3
"""BYG editor loading artwork and native window styles; original design, MIT."""
from pathlib import Path
import json
import shutil
import xml.etree.ElementTree as ET
from PIL import Image, ImageDraw, ImageFont
from branding import symbol, master_image, master_bytes, png_bytes, MASTER_NAME, MASTER_SHA256

ROOT=Path(__file__).resolve().parent.parent
A='{http://schemas.android.com/apk/res/android}'
FONT=ROOT/'branding/fonts/NotoSans-Regular.ttf'
OWNER='SHAKIL'
ROLE='OWNER & DEVELOPER'


def font(size):return ImageFont.truetype(str(FONT),size)
def centered(draw, y, text, size, fill, width=900):
    draw.text((width/2,y),text,font=font(size),fill=fill,anchor='mt')


def make_loading_assets():
    folder=ROOT/'branding/loading';folder.mkdir(parents=True,exist_ok=True)
    im=Image.new('RGB',(900,720),(5,5,5));d=ImageDraw.Draw(im)
    # The complete original SVG is rendered as one image; no separately typed
    # BYG name, extracted symbol, removed underline or omitted full-name line.
    mark=master_image().resize((588,343),Image.Resampling.LANCZOS)
    im.paste(mark,(156,20))
    centered(d,364,'NATIVE 2D / 3D ENGINE',23,(137,137,137))
    d.rounded_rectangle((240,416,660,421),radius=2,fill=(39,39,39))
    d.rounded_rectangle((388,416,512,421),radius=2,fill=(244,244,242))
    centered(d,444,'LOADING EDITOR…',34,(172,172,172))
    d.line((408,523,492,523),fill=(43,43,43),width=2)
    centered(d,548,ROLE,30,(137,137,137))
    centered(d,598,OWNER,62,(244,244,242))
    im.save(folder/'byg_loading_poster.png',optimize=True)
    # Android 12+ system splash supports a separate branding image. Older
    # Android uses the complete window poster above; the real native overlay
    # provides animation and lifecycle-based dismissal on all supported APIs.
    brand=Image.new('RGBA',(600,240),(0,0,0,0));b=ImageDraw.Draw(brand)
    centered(b,22,OWNER,64,(244,244,242,255),600)
    centered(b,119,ROLE,32,(155,155,155,255),600)
    brand.save(folder/'byg_loading_owner_branding.png',optimize=True)
    return folder


def install_loading_resources(resource_root):
    """resource_root is the directory containing res/, e.g. decoded APK or src/main."""
    root=Path(resource_root);folder=make_loading_assets();nodpi=root/'res/drawable-nodpi';nodpi.mkdir(parents=True,exist_ok=True)
    for file in folder.glob('*.png'):shutil.copy2(file,nodpi/file.name)
    drawable=root/'res/drawable';drawable.mkdir(parents=True,exist_ok=True)
    (drawable/'byg_loading_background.xml').write_text('''<?xml version="1.0" encoding="utf-8"?>
<layer-list xmlns:android="http://schemas.android.com/apk/res/android">
    <item><shape android:shape="rectangle"><solid android:color="#050505"/></shape></item>
    <item android:gravity="center" android:width="300dp" android:height="240dp">
        <bitmap android:src="@drawable/byg_loading_poster" android:gravity="fill" android:filter="true"/>
    </item>
</layer-list>
''')
    for file in (root/'res').glob('values*/*.xml'):
        tree=ET.parse(file);changed=False
        for style in tree.getroot().findall('style'):
            name=style.get('name');values={}
            if name in ['GodotEditorTheme','GodotEditorSplashScreenTheme','BygHomeTheme']:
                values['android:windowBackground']='@drawable/byg_loading_background'
            if name=='BygHomeTheme':
                values.update({'android:windowSplashScreenBackground':'#050505','android:windowSplashScreenAnimatedIcon':'@mipmap/icon_foreground','android:windowSplashScreenBrandingImage':'@drawable/byg_loading_owner_branding'})
            if name=='GodotEditorSplashScreenTheme':
                values['android:windowSplashScreenBrandingImage']='@drawable/byg_loading_owner_branding'
            if name=='GodotGameTheme':
                values['android:windowBackground']='@android:color/transparent'
            for key,value in values.items():
                item=next((i for i in style.findall('item') if i.get('name')==key),None)
                if item is None:item=ET.SubElement(style,'item',{'name':key})
                item.text=value;changed=True
        if changed:tree.write(file,encoding='utf-8',xml_declaration=True)


def install_loading_assets(byg_assets):
    root=Path(byg_assets);root.mkdir(parents=True,exist_ok=True)
    (root/MASTER_NAME).write_bytes(master_bytes())
    (root/'logo-full.png').write_bytes(png_bytes(master_image()))
    # English native labels use Android's system font; no font asset is shipped.
    shutil.rmtree(root/'fonts',ignore_errors=True)
    (root/'brand.json').write_text(json.dumps({'brand':'BYG','logo_master':MASTER_NAME,'logo_master_sha256':MASTER_SHA256,'logo_composition':'complete original SVG, no crop/retype/recolour/path extraction','logo_display':'lossless whole-logo platform renders on separate white backing','owner_name':OWNER,'owner_role':ROLE,'language':'en','loading_text':'LOADING EDITOR…','setup_text':'PREPARING EDITOR…','scope':'BYG distribution and custom Android workspace; Godot and third-party copyright remains with their contributors','loading':'native editor lifecycle + rendered-frame callbacks, no fake percent or artificial minimum delay'},ensure_ascii=False,indent=2)+'\n')


if __name__=='__main__':
    folder=make_loading_assets();print(folder/'byg_loading_poster.png')
