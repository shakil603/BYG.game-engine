/* Original BYG full, paginated server-reported directory. MIT. No preset models.
 * No first-256 truncation. Mobile bounds/failures are explicitly PARTIAL. */
package com.shakil.byg.editor;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

public final class ModelCatalog {
    public static final int MAX_MODELS=20000,MAX_RECORDS=20000,MAX_PAGE_BYTES=2*1024*1024,MAX_TOTAL_BYTES=16*1024*1024,MAX_PAGES=100;
    public final List<String> ids;public final int skipped,total,pages;public final boolean limited,complete;public final String notice;
    final JSONObject root;private final Map<String,String> metadata;
    private ModelCatalog(Collection<String> ids,Map<String,String> metadata,int skipped,int total,int pages,boolean limited,boolean complete,String notice,JSONObject root){List<String> sorted=new ArrayList<>(ids);Collections.sort(sorted,(a,b)->{int c=a.compareToIgnoreCase(b);return c==0?a.compareTo(b):c;});this.ids=Collections.unmodifiableList(sorted);this.metadata=Collections.unmodifiableMap(new LinkedHashMap<>(metadata));this.skipped=skipped;this.total=total;this.pages=pages;this.limited=limited;this.complete=complete&&skipped==0;this.notice=notice;this.root=root;}
    public static ModelCatalog parse(String json)throws IOException{return parse(json,"openai",false);}
    public static ModelCatalog parse(String json,boolean gemini)throws IOException{return parse(json,"openai",gemini);}
    public static ModelCatalog parse(String json,String protocol,boolean canonicalGemini)throws IOException{
        if(json==null||json.getBytes(StandardCharsets.UTF_8).length>MAX_PAGE_BYTES)throw new IOException("Model directory page exceeds 2 MiB.");
        try{
            String wrapped=json.trim().startsWith("[")?"{\"data\":"+json+"}":json;JSONObject root=new JSONObject(AiProtocol.redact(wrapped,""));Object data=root.opt(protocol.equals("gemini")||protocol.equals("ollama")?"models":"data");
            if(!(data instanceof JSONArray)){String hint="";if(root.optJSONArray("models")!=null)hint=" The response uses a native models array; choose the Gemini or Ollama adapter if appropriate.";throw new IOException("This server did not return a model list compatible with the selected protocol."+hint+" Check protocol/base URL or enter an exact ID manually.");}JSONArray records=(JSONArray)data;if(records.length()>MAX_RECORDS)throw new IOException("Model directory page contains more than 20000 records; not a complete listing.");
            Set<String> found=new LinkedHashSet<>();Map<String,String> meta=new LinkedHashMap<>();int skipped=0;
            for(int i=0;i<records.length();i++){
                Object item=records.opt(i);if(!(item instanceof JSONObject)){skipped++;continue;}JSONObject o=(JSONObject)item;Object raw=o.opt(protocol.equals("gemini")?"name":protocol.equals("ollama")?(o.has("model")?"model":"name"):"id");if(!(raw instanceof String)){skipped++;continue;}String id=(String)raw;if(id.contains("[REDACTED API KEY]")){skipped++;continue;}
                try{if((protocol.equals("gemini")||canonicalGemini)&&id.startsWith("models/"))id=id.substring(7);id=AiEndpoint.model(id);}catch(IOException invalid){skipped++;continue;}found.add(id);StringBuilder details=new StringBuilder();for(String key:new String[]{"displayName","display_name","name","type","lifecycle","context_length","inputTokenLimit","outputTokenLimit","supportedGenerationMethods","architecture","details"})if(o.has(key)){String v=String.valueOf(o.opt(key));if(v.length()>300)v=v.substring(0,300)+"…";details.append(key).append(": ").append(v).append('\n');}meta.put(id,details.toString());
            }
            boolean more=root.optBoolean("has_more",false)||!root.optString("nextPageToken","").isEmpty()||!root.optString("next_cursor","").isEmpty();return new ModelCatalog(found,meta,skipped,records.length(),1,false,!more,"",root);
        }catch(JSONException e){throw new IOException("Invalid model-directory response. No models were invented; manual ID entry remains available.");}
    }
    public String details(String id){String d=metadata.get(id);return id+"\n"+(d==null?"":d)+"API metadata only. Presence is not verified chat entitlement; non-chat models remain visible but need a suitable media/embedding adapter.";}
    static final class Builder {
        final Set<String> ids=new LinkedHashSet<>();final Map<String,String> meta=new LinkedHashMap<>();int skipped,total,pages;boolean limited;
        void add(ModelCatalog page){pages++;total+=page.total;skipped+=page.skipped;for(String id:page.ids){if(!ids.contains(id)&&ids.size()>=MAX_MODELS){limited=true;break;}ids.add(id);meta.put(id,page.metadata.get(id));}}
        ModelCatalog finish(boolean end,String note){return new ModelCatalog(ids,meta,skipped,total,pages,limited,end&&!limited,note,null);}
    }
    public String describe(){String s=(complete?"API catalog reached its reported end: ":"PARTIAL / not a complete catalog: ")+ids.size()+" model ID(s), "+pages+" page(s). ";if(!notice.isEmpty())s+=notice+" ";if(skipped>0)s+=skipped+" invalid/unsupported/secret-echo record(s) skipped. ";if(ids.isEmpty())s+="No selectable IDs returned; enter an exact ID if the API supports it. ";return s+"Listed IDs are real API metadata, not a verified chat connection. Image/audio/embedding models are not hidden, but this client sends text only. Mobile bounds: 20000 IDs / 100 pages / 16 MiB; reaching a bound is explicitly partial.";}
}
