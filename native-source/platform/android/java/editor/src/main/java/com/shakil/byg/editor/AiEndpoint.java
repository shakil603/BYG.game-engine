/* Original BYG endpoint policy. MIT. HTTPS default; explicit, keyless local HTTP only. */
package com.shakil.byg.editor;
import java.io.IOException;
import java.net.*;
import java.util.Locale;

public final class AiEndpoint {
    private AiEndpoint(){}
    public static String normalize(String value)throws IOException{return normalize(value,false);}
    public static String normalize(String value,boolean allowLocalHttp)throws IOException{
        if(value==null||value.trim().isEmpty())throw new IOException("Set the compatible API server in Connection settings. A name/model/key alone cannot identify its server.");
        try{
            URI u=new URI(value.trim());String scheme=u.getScheme()==null?"":u.getScheme().toLowerCase(Locale.ROOT);String host=u.getHost();
            if(host==null||host.isEmpty()||(!scheme.equals("https")&&!scheme.equals("http")))throw new IOException("Use an HTTPS API base URL, or explicitly enable a trusted local HTTP server.");
            if(scheme.equals("http")&&(!allowLocalHttp||!localAddress(host)))throw new IOException("HTTPS is required except for an explicitly enabled numeric private/loopback local HTTP server.");
            if(u.getUserInfo()!=null||u.getRawQuery()!=null||u.getFragment()!=null)throw new IOException("Server URL must not contain credentials, a query or a fragment.");
            if(u.getPort()==0||u.getPort()>65535||u.getPort() < -1)throw new IOException("Invalid server port.");
            String path=u.getRawPath()==null?"":u.getRawPath();if(path.contains("..")||path.toLowerCase(Locale.ROOT).contains("%2e"))throw new IOException("Invalid server base path.");
            String result=u.toASCIIString();result=scheme+result.substring(result.indexOf(':'));while(result.endsWith("/"))result=result.substring(0,result.length()-1);
            if(result.endsWith("/chat/completions"))throw new IOException("Enter the API base URL, usually ending in /v1, not /chat/completions.");
            if(result.length()>1024)throw new IOException("Server URL is too long.");return result;
        }catch(URISyntaxException e){throw new IOException("Invalid server URL.");}
    }
    public static boolean localAddress(String host){
        if(host.equals("localhost")||host.equals("[::1]")||host.equals("::1"))return true;
        String[] p=host.split("\\.",-1);if(p.length!=4)return false;int[] n=new int[4];
        for(int i=0;i<4;i++){if(!p[i].matches("0|[1-9][0-9]{0,2}"))return false;try{n[i]=Integer.parseInt(p[i]);}catch(Exception e){return false;}if(n[i]>255)return false;}
        return n[0]==127||n[0]==10||(n[0]==172&&n[1]>=16&&n[1]<=31)||(n[0]==192&&n[1]==168);
    }
    public static String model(String name)throws IOException{
        if(name==null||name.isEmpty()||name.length()>512||!name.equals(name.trim()))throw new IOException("Enter the exact model identifier exposed by your server (1 to 512 characters).");
        for(int i=0;i<name.length();i++){char c=name.charAt(i);if(Character.isISOControl(c))throw new IOException("Model identifiers cannot contain control characters.");if(Character.isHighSurrogate(c)){if(i+1>=name.length()||!Character.isLowSurrogate(name.charAt(i+1)))throw new IOException("Invalid model identifier text.");i++;}else if(Character.isLowSurrogate(c))throw new IOException("Invalid model identifier text.");}
        return name;
    }
    public static URL chat(String base)throws IOException{return new URL(normalize(base)+"/chat/completions");}
    public static URL chat(String base,boolean local)throws IOException{return new URL(normalize(base,local)+"/chat/completions");}
    public static URL models(String base,boolean local)throws IOException{return new URL(normalize(base,local)+"/models");}
    public static void key(String key)throws IOException{if(key!=null)for(int i=0;i<key.length();i++)if(Character.isISOControl(key.charAt(i)))throw new IOException("Invalid API key.");if(key==null||key.length()>4096||key.indexOf('\r')>=0||key.indexOf('\n')>=0)throw new IOException("Invalid API key.");}
}
