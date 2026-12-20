/* BYG immutable, bounded asset byte plan. MIT. It is metadata, not model-supplied URLs. */
package com.shakil.byg.editor;
import java.io.IOException;
import java.net.URL;
import java.util.*;

public final class AssetPlan {
    public static final class Part {
        public final String path,checksum;public final URL url;public final long size;
        public Part(String path,URL url,long size,String checksum)throws IOException {AssetImporter.path(path);if(size<=0||size>SketchfabClient.MAX_ARCHIVE)throw new IOException("Asset file has no reliable size or exceeds 64 MiB.");if(!checksum.isEmpty()&&!checksum.matches("[a-fA-F0-9]{32}|[a-fA-F0-9]{64}"))throw new IOException("Invalid asset checksum.");this.path=path;this.url=url;this.size=size;this.checksum=checksum;}
    }
    public final AssetRecord asset;public final String format;public final List<Part> parts;public final long size;final AssetConnection connection;
    public AssetPlan(AssetRecord asset,String format,List<Part> parts,AssetConnection connection)throws IOException {
        if(!Arrays.asList("glb","zip","bundle").contains(format)||parts.isEmpty()||parts.size()>AssetImporter.MAX_FILES||(!format.equals("bundle")&&parts.size()!=1))throw new IOException("Unsupported asset download plan.");
        long total=0;Set<String> paths=new HashSet<>();for(Part part:parts){if(!paths.add(part.path.toLowerCase(Locale.ROOT)))throw new IOException("Duplicate/case-conflicting dependency path.");total+=part.size;}if(total>SketchfabClient.MAX_ARCHIVE)throw new IOException("Complete model and dependencies exceed the 64 MiB mobile limit.");
        this.asset=asset;this.format=format;this.parts=Collections.unmodifiableList(new ArrayList<>(parts));size=total;this.connection=connection;
    }
    public String describe(){return asset.describe()+"\n\nComplete download: "+String.format(Locale.ROOT,"%.2f MiB",size/1048576.0)+" / "+parts.size()+" file(s) / "+format+"\n64 MiB download / 192 MiB extracted limit. Source licence/creator are checked again. Tokens are never sent to unrelated media hosts.\nPreview downloads the real model; unsupported compressed/oversized geometry is reported, not faked.";}
}
