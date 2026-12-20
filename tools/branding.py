#!/usr/bin/env python3
"""Render the COMPLETE immutable Slipstream master. Never redraw or edit its SVG.

Android/native raster resources use lossless, proportional renders on a separate
white UI backing (the original SVG ink is black). Small fixed native SVG slots
contain a lossless whole-logo PNG render; the exact original SVG is also bundled.
Native and Android code are compiled from source; no binary patching is used.
"""
from pathlib import Path
from io import BytesIO
from functools import lru_cache
import base64
import hashlib
import json
import xml.etree.ElementTree as ET
import cairosvg
from PIL import Image, ImageChops, ImageDraw

ROOT=Path(__file__).resolve().parent.parent
MASTER_NAME='12-BYG-Slipstream.svg'
MASTER=ROOT/'branding'/MASTER_NAME
MASTER_SHA256='5ed795c3ed544ff56de58b666733c679e2c7e292c6032b51f751b1a4db037fa8'
MASTER_WIDTH=960
MASTER_HEIGHT=560


def master_bytes():
    data=MASTER.read_bytes()
    if hashlib.sha256(data).hexdigest()!=MASTER_SHA256:
        raise RuntimeError('The selected Slipstream SVG was changed. Restore the exact user-approved original; do not rewrite it.')
    return data


@lru_cache(maxsize=1)
def master_image():
    # No CSS, colour replacement, path extraction, crop, trim or text/font work.
    # White is the display backing, not a change to the transparent source SVG.
    raw=cairosvg.svg2png(bytestring=master_bytes(),output_width=MASTER_WIDTH,output_height=MASTER_HEIGHT,background_color='#ffffff')
    image=Image.open(BytesIO(raw)).convert('RGB')
    if image.size!=(MASTER_WIDTH,MASTER_HEIGHT):raise RuntimeError('Master renderer changed the aspect ratio.')
    return image


def png_bytes(im):
    # Lossless only. Gray conversion is accepted only when RGB channels agree
    # exactly; unlike 3.0, no quantization or antialias-colour approximation.
    source=im
    if im.mode=='RGBA' and im.getextrema()[3]==(255,255):source=im.convert('RGB')
    if source.mode=='RGB':
        r,g,b=source.split()
        if ImageChops.difference(r,g).getbbox() is None and ImageChops.difference(r,b).getbbox() is None:source=r
    out=BytesIO();source.save(out,format='PNG',optimize=True,compress_level=9)
    return out.getvalue()


def fit_master(canvas,box):
    """Place the entire 12:7 source canvas inside box; no cropping/distortion."""
    x,y,w,h=box
    scale=min(w/MASTER_WIDTH,h/MASTER_HEIGHT)
    # Integer pixels necessarily round; the vector canvas itself is untrimmed.
    target=(max(1,round(MASTER_WIDTH*scale)),max(1,round(MASTER_HEIGHT*scale)))
    picture=master_image().resize(target,Image.Resampling.LANCZOS)
    canvas.paste(picture,(round(x+(w-target[0])/2),round(y+(h-target[1])/2)))


def symbol(size,background=True):
    # A full-logo fit, not a standalone B/Y/G extraction. Content stays inside
    # the adaptive-icon safe zone, so OS masks only trim the neutral backing.
    im=Image.new('RGBA',(size,size),(255,255,255,255) if background else (0,0,0,0))
    if not background:
        ImageDraw.Draw(im).rounded_rectangle((0,0,size-1,size-1),radius=size*.12,fill=(255,255,255,255))
    pad=size*.08
    fit_master(im,(pad,pad,size-2*pad,size-2*pad))
    return im


def splash(width,height):
    im=Image.new('RGB',(width,height),(5,5,5))
    w=min(width*.60,height*1.15);h=w*MASTER_HEIGHT/MASTER_WIDTH
    fit_master(im,((width-w)/2,(height-h)/2,w,h))
    return im


def prepare_logo_assets():
    data=master_bytes()
    # These are byte-identical aliases, not reserialized/edited SVG copies.
    (ROOT/'branding/icon.svg').write_bytes(data)
    png=png_bytes(master_image());(ROOT/'branding/logo-full.png').write_bytes(png)
    encoded=base64.b64encode(png).decode('ascii')
    svg_encoded=base64.b64encode(data).decode('ascii')
    java='''/* Generated whole-logo raster from the immutable original SVG; no retyping/redraw. MIT. */
package com.shakil.byg.editor;
final class BygLogoData {
    static final String MASTER_SHA256="'''+MASTER_SHA256+'''";
    static final String SVG_BASE64="'''+svg_encoded+'''";
    static final String PNG_BASE64="'''+encoded+'''";
    private BygLogoData(){}
}
'''
    (ROOT/'android/src/com/shakil/byg/editor/BygLogoData.java').write_text(java)
    return png


def rebrand_android_assets(decoded):
    root=Path(decoded)
    resource=root/'res/drawable-nodpi/byg_full_logo.png';resource.parent.mkdir(parents=True,exist_ok=True);resource.write_bytes(png_bytes(master_image()))
    for pattern in ['res/mipmap*/icon.webp','res/mipmap*/icon.png']:
        for p in root.glob(pattern):
            size=Image.open(p).size;im=symbol(min(size),True)
            im.save(p,format='WEBP' if p.suffix=='.webp' else 'PNG',**({'lossless':True} if p.suffix=='.webp' else {'optimize':True}))
    for p in root.glob('res/mipmap*/icon_foreground.webp'):
        size=Image.open(p).size;symbol(min(size),False).save(p,format='WEBP',lossless=True)
    for p in root.glob('res/mipmap*/icon_background.webp'):
        size=Image.open(p).size;Image.new('RGB',size,(255,255,255)).save(p,format='WEBP',lossless=True)
    # Preserve resource IDs but replace every old monochrome drawing. Do not
    # offer a themed/recoloured alternative as an adaptive <monochrome> layer.
    for p in root.glob('res/mipmap*/icon_monochrome.*'):
        if p.suffix=='.webp':
            size=Image.open(p).size;symbol(min(size),True).save(p,format='WEBP',lossless=True)
        elif p.suffix=='.xml':
            p.write_text('<bitmap xmlns:android="http://schemas.android.com/apk/res/android" android:src="@drawable/byg_full_logo" android:gravity="center" android:filter="true"/>\n')
    for p in root.glob('res/mipmap*/*.xml'):
        tree=ET.parse(p);changed=False
        for child in list(tree.getroot()):
            if child.tag.rsplit('}',1)[-1]=='monochrome':tree.getroot().remove(child);changed=True
        if changed:tree.write(p,encoding='utf-8',xml_declaration=True)
    for p in root.glob('res/drawable*/splash_icon.webp'):
        size=Image.open(p).size;symbol(min(size),False).save(p,format='WEBP',lossless=True)


if __name__=='__main__':
    prepare_logo_assets()
    print('Complete original master:',MASTER_NAME,MASTER_SHA256)
