#!/usr/bin/env python3
"""Check the immutable full BYG artwork and actual source-level native SVG assets."""
from pathlib import Path
from io import BytesIO
import argparse,base64,hashlib,json,re,subprocess,os,xml.etree.ElementTree as ET
from PIL import Image,ImageChops
from build_native import ROOT,CACHE,VERSION
from branding import MASTER_SHA256,MASTER_NAME,master_bytes,master_image,png_bytes,symbol,prepare_logo_assets
from prepare_native import SOURCE

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--godot',type=Path,default=CACHE/'linux/Godot_v4.7.2-stable_linux.x86_64');args=parser.parse_args();checks=[]
    def check(ok,text):
        if not ok:raise AssertionError(text)
        checks.append(text);print('PASS',text)
    data=master_bytes();prepare_logo_assets();check(hashlib.sha256(data).hexdigest()==MASTER_SHA256,'Original complete SVG SHA-256 is unchanged')
    check((ROOT/'branding/icon.svg').read_bytes()==data,'Default source alias is byte-identical to the original file')
    tree=ET.fromstring(data);check(tree.get('viewBox')=='0 0 960 560' and tree.get('color')=='#111111','Full source composition, aspect ratio and original ink are retained')
    image=master_image();check(image.size==(960,560),'Whole viewBox is rendered without trimming')
    png=png_bytes(image);check(Image.open(BytesIO(png)).convert('RGB').tobytes()==image.tobytes(),'Display PNG encoding is lossless')
    java=(ROOT/'android/src/com/shakil/byg/editor/BygLogoData.java').read_text()
    for kind,expected in [('SVG',data),('PNG',png)]:
        encoded=re.search(r'static final String '+kind+r'_BASE64="([^"]+)";',java)[1]
        check(base64.b64decode(encoded)==expected,'Compiled '+kind+' data contains the complete original/render')
    for size in [48,72,96,128,144,192,432]:
        icon=symbol(size,True).convert('RGB');outside=sum(1 for y in range(size) for x in range(size) if (x+.5-size/2)**2+(y+.5-size/2)**2>(size/2)**2 and min(icon.getpixel((x,y)))<230)
        check(outside==0,'Whole visible logo fits circular platform mask at '+str(size))
    for name in ['Godot.svg','GodotMonochrome.svg']:
        native=ET.parse(SOURCE/'editor/icons'/name).getroot();link=native.find('{http://www.w3.org/2000/svg}image').get('{http://www.w3.org/1999/xlink}href');raw=base64.b64decode(link.split(',',1)[1])
        check(native.get('width')=='16' and raw==png_bytes(symbol(256,True)),'Source native '+name+' uses a 256px whole-logo render at 16px logical size, without binary patching')
    about=ET.parse(SOURCE/'editor/icons/Logo.svg').getroot();payload=about.find('{http://www.w3.org/2000/svg}image').get('{http://www.w3.org/1999/xlink}href').split(',',1)[1]
    check(Image.open(BytesIO(base64.b64decode(payload))).convert('RGB').tobytes()==image.tobytes(),'Native About Logo.svg uses the complete lossless master, not the upstream wordmark')
    work=CACHE/'logo-loader-check';work.mkdir(parents=True,exist_ok=True);(work/'project.godot').write_text('config_version=5\n');(work/'master.svg').write_bytes(data);(work/'toolbar.svg').write_bytes((SOURCE/'editor/icons/Godot.svg').read_bytes());(work/'about.svg').write_bytes((SOURCE/'editor/icons/Logo.svg').read_bytes())
    (work/'check.gd').write_text('''extends SceneTree
func _initialize():
    for label in ["master","toolbar","about"]:
        var image=Image.new()
        if image.load_svg_from_string(FileAccess.get_file_as_string("res://"+label+".svg"))!=OK:
            quit(1)
            return
        var dark=0
        for y in range(image.get_height()):
            for x in range(image.get_width()):
                var c=image.get_pixel(x,y)
                if c.a>0.1 and c.r<0.9:
                    dark+=1
        if dark<5:
            quit(1)
            return
        print("BYG_SVG_LOADER_OK ",label)
    quit(0)
''')
    if not args.godot.exists():raise RuntimeError('Real compatible native SVG loader required; pass --godot.')
    output=subprocess.check_output([str(args.godot),'--headless','--path',str(work),'--script','check.gd'],stderr=subprocess.STDOUT,text=True,env={**os.environ,'GODOT_SILENCE_ROOT_WARNING':'1','XDG_CONFIG_HOME':str(work/'config'),'XDG_DATA_HOME':str(work/'data'),'XDG_CACHE_HOME':str(work/'cache')},timeout=120)
    for label in ['master','toolbar','about']:check('BYG_SVG_LOADER_OK '+label in output,'Actual native loader renders '+label)
    check('ERROR:' not in output and 'Parse Error' not in output,'Native SVG loader reports no errors')
    report={'brand':'BYG','version':VERSION,'passed':len(checks),'checks':checks,'master_sha256':MASTER_SHA256,'source_svg_unchanged':True,'native_assets_from_source_not_binary_patch':True,'physical_phone_tested':False}
    (ROOT/'docs/logo-verification.json').write_text(json.dumps(report,indent=2)+'\n');print('WHOLE LOGO CHECKS:',len(checks),'passed.')
if __name__=='__main__':main()
