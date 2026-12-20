#!/usr/bin/env python3
"""Optional high-ratio raw DEFLATE for the large native library, using OSS libdeflate.

Only ZIP compression changes. The decompressed ELF and all executable sections
are independently verified. libdeflate is MIT licensed, a build tool, not bundled
in the Android app. Install Debian's libdeflate0 (or libdeflate-dev).
"""
import ctypes
import ctypes.util
import zipfile

class NativeDeflate:
    def __init__(self):
        name=ctypes.util.find_library('deflate')
        if not name: raise RuntimeError('Install open-source libdeflate0 for native APK compression.')
        self.lib=ctypes.CDLL(name)
        self.lib.libdeflate_alloc_compressor.argtypes=[ctypes.c_int]
        self.lib.libdeflate_alloc_compressor.restype=ctypes.c_void_p
        self.lib.libdeflate_deflate_compress_bound.argtypes=[ctypes.c_void_p,ctypes.c_size_t]
        self.lib.libdeflate_deflate_compress_bound.restype=ctypes.c_size_t
        self.lib.libdeflate_deflate_compress.argtypes=[ctypes.c_void_p,ctypes.c_void_p,ctypes.c_size_t,ctypes.c_void_p,ctypes.c_size_t]
        self.lib.libdeflate_deflate_compress.restype=ctypes.c_size_t
        self.lib.libdeflate_free_compressor.argtypes=[ctypes.c_void_p]
        self.data=bytearray()
    def compress(self,data):
        self.data.extend(data)
        return b''
    def flush(self):
        compressor=self.lib.libdeflate_alloc_compressor(12)
        if not compressor: raise MemoryError('Cannot allocate native DEFLATE compressor.')
        try:
            size=len(self.data);view=(ctypes.c_char*size).from_buffer(self.data)
            bound=self.lib.libdeflate_deflate_compress_bound(compressor,size)
            output=ctypes.create_string_buffer(bound)
            actual=self.lib.libdeflate_deflate_compress(compressor,view,size,output,bound)
            if not actual: raise RuntimeError('Native library compression failed.')
            result=ctypes.string_at(output,actual);self.data=bytearray();return result
        finally: self.lib.libdeflate_free_compressor(compressor)

def install():
    if getattr(zipfile._get_compressor,'_byg',False): return
    original=zipfile._get_compressor
    def factory(kind,compresslevel=None):
        if kind==zipfile.ZIP_DEFLATED and compresslevel==12: return NativeDeflate()
        return original(kind,compresslevel)
    factory._byg=True
    zipfile._get_compressor=factory
