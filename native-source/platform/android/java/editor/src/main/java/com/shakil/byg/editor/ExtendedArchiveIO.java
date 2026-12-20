/* BYG OSS extended codecs, isolated from Android 7's ZIP-only path. MIT. */
package com.shakil.byg.editor;
import java.io.*;
import org.apache.commons.compress.archivers.tar.*;
import org.apache.commons.compress.archivers.sevenz.*;
final class ExtendedArchiveIO {
    private ExtendedArchiveIO(){}
    static void seven(File archive,ArchiveIO.Sink sink)throws IOException{
        if(archive.length()>128L*1024*1024)throw new IOException("7z archives are limited to 128 MiB compressed on mobile.");
        byte[] header=new byte[32];try(DataInputStream input=new DataInputStream(new FileInputStream(archive))){input.readFully(header);}
        long size=0;for(int i=27;i>=20;i--)size=(size<<8)|(header[i]&255L);
        if(size<0||size>4L*1024*1024)throw new IOException("7z header exceeds the mobile safety limit.");
        try(SevenZFile seven=SevenZFile.builder().setFile(archive).setMaxMemoryLimitKiB(65536).setTryToRecoverBrokenArchives(false).get()){
            SevenZArchiveEntry entry;while((entry=seven.getNextEntry())!=null){
                int attributes=entry.getWindowsAttributes(),mode=(attributes>>>16)&0170000;
                if(entry.isAntiItem()||(entry.getHasWindowsAttributes()&&((attributes&0x400)!=0||(mode!=0&&mode!=0100000&&mode!=0040000))))throw new IOException("7z deletion, link, device or reparse entries are not allowed.");
                final SevenZFile reader=seven;
                InputStream in=new InputStream(){public int read()throws IOException{return reader.read();}public int read(byte[] b,int offset,int count)throws IOException{return reader.read(b,offset,count);}};
                sink.copy(entry.getName(),entry.isDirectory(),entry.getSize(),in);
            }
        }
    }
    static void tar(InputStream input,ArchiveIO.Sink sink)throws IOException{
        try(TarArchiveInputStream tar=new TarArchiveInputStream(input)){
            TarArchiveEntry entry;while((entry=tar.getNextTarEntry())!=null){
                if(!entry.isCheckSumOK()||entry.isSymbolicLink()||entry.isLink()||(!entry.isFile()&&!entry.isDirectory()))throw new IOException("TAR links, devices or invalid headers are not allowed.");
                sink.copy(entry.getName(),entry.isDirectory(),entry.getSize(),tar);
            }
        }
    }
}
