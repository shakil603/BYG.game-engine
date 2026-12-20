#!/usr/bin/env python3
"""Robolectric host-test-only AndroidX AAR classpath extraction. Not APK resources."""
import io,sys,zipfile
from pathlib import Path
root=Path(sys.argv[1]);dest=root/'test-classes';dest.mkdir(parents=True,exist_ok=True)
for aar in (root/'aar').glob('*.aar'):
    with zipfile.ZipFile(aar) as z:
        with zipfile.ZipFile(io.BytesIO(z.read('classes.jar'))) as jar:
            for name in jar.namelist():
                if name.endswith('.class'):
                    target=dest/name;target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(jar.read(name))
