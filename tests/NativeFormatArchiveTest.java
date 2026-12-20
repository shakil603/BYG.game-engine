package com.shakil.byg.editor;
import java.io.*;import java.util.zip.*;
public final class NativeFormatArchiveTest {
 public static void main(String[] args)throws Exception {
  File imported;try(InputStream input=new FileInputStream(args[0])){imported=BygProjectArchive.importPackage(input,new File(args[1]));}
  try(ZipOutputStream output=new ZipOutputStream(new FileOutputStream(args[2]))){BygProjectArchive.write(imported,output);}
  File again;try(InputStream input=new FileInputStream(args[2])){again=BygProjectArchive.importPackage(input,new File(args[1]));}
  System.out.println("NATIVE_ROUNDTRIP_PROJECT "+again.getCanonicalPath());
 }
}
