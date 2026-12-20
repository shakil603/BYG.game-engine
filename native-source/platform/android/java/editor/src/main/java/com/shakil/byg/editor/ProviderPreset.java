/* Original BYG open provider registry. MIT. Endpoints, not bundled models/SDKs.
 * Exact trusted origins only; hints never send a credential or select silently. */
package com.shakil.byg.editor;
import java.io.IOException;
import java.util.*;

public final class ProviderPreset {
    public static final String GEMINI_BASE="https://generativelanguage.googleapis.com/v1beta/openai",GEMINI_NATIVE="https://generativelanguage.googleapis.com/v1beta";
    public static final String GEMINI_LABEL="Gemini (Google AI Studio)",CUSTOM_LABEL="Custom API / gateway";
    public static final class Service {
        public final String label,base,protocol;
        Service(String label,String base,String protocol){this.label=label;this.base=base;this.protocol=protocol;}
    }
    // Indices 0/1 retain the historical Gemini/custom mapping; new installs
    // have NO selected service or model. Existing saved endpoints stay intact.
    public static final List<Service> SERVICES=Collections.unmodifiableList(Arrays.asList(
        new Service(GEMINI_LABEL,GEMINI_BASE,"openai"),new Service(CUSTOM_LABEL,"","openai"),
        new Service("OpenAI — Chat Completions","https://api.openai.com/v1","openai"),
        new Service("Anthropic / Claude","https://api.anthropic.com/v1","anthropic"),
        new Service("OpenRouter","https://openrouter.ai/api/v1","openai"),
        new Service("Groq","https://api.groq.com/openai/v1","openai"),
        new Service("Mistral AI","https://api.mistral.ai/v1","openai"),
        new Service("DeepSeek","https://api.deepseek.com/v1","openai"),
        new Service("xAI / Grok","https://api.x.ai/v1","openai"),
        new Service("Together AI","https://api.together.ai/v1","openai"),
        new Service("Fireworks AI","https://api.fireworks.ai/inference/v1","openai"),
        new Service("Cerebras","https://api.cerebras.ai/v1","openai"),
        new Service("SambaNova","https://api.sambanova.ai/v1","openai"),
        new Service("Hugging Face Inference Providers","https://router.huggingface.co/v1","openai"),
        new Service("NVIDIA NIM","https://integrate.api.nvidia.com/v1","openai"),
        new Service("DeepInfra","https://api.deepinfra.com/v1/openai","openai"),
        new Service("Gemini — native API",GEMINI_NATIVE,"gemini"),
        new Service("OpenAI — Responses","https://api.openai.com/v1","responses"),
        new Service("Ollama — local / LAN","http://127.0.0.1:11434","ollama"),
        new Service("LM Studio — local / LAN","http://127.0.0.1:1234/v1","openai"),
        new Service("Ollama — cloud","https://ollama.com","ollama")
    ));
    private ProviderPreset(){}
    private static String trim(String b){if(b==null)return "";b=b.trim();while(b.endsWith("/"))b=b.substring(0,b.length()-1);return b;}
    public static boolean isGemini(String base){String b=trim(base);return b.equals(GEMINI_BASE)||b.equals(GEMINI_NATIVE);}
    public static int choice(String existingBase){String b=trim(existingBase);for(int i=0;i<SERVICES.size();i++)if(!SERVICES.get(i).base.isEmpty()&&b.equals(SERVICES.get(i).base))return i;return 1;}
    public static int choice(String base,String protocol){for(int i=0;i<SERVICES.size();i++){Service s=SERVICES.get(i);if(!s.base.isEmpty()&&s.base.equals(trim(base))&&s.protocol.equals(protocol))return i;}return 1;}
    public static String base(int choice,String custom,boolean local)throws IOException{
        if(choice<0||choice>=SERVICES.size())throw new IOException("Choose an API service first.");String b=choice==1?custom:SERVICES.get(choice).base;return AiEndpoint.normalize(b,local);
    }
    public static String model(String base,String id)throws IOException{if(isGemini(base)&&id!=null&&id.startsWith("models/"))id=id.substring(7);return AiEndpoint.model(id);}
    public static int outputTokens(String base,boolean test){return isGemini(base)?(test?2048:8192):(test?64:2048);}
    public static String modelDisplay(String base,String model){return isGemini(base)&&model.startsWith("models/")?model.substring(7):model;}
    public static boolean lowReasoning(String base,String model){return trim(base).equals(GEMINI_BASE)&&modelDisplay(base,model).startsWith("gemini-");}
    public static String label(String base){int c=choice(base);return c==1?CUSTOM_LABEL:SERVICES.get(c).label;}
    public static String label(String base,String protocol){return SERVICES.get(choice(base,protocol)).label;}
    public static String[] labels(){String[] a=new String[SERVICES.size()];for(int i=0;i<a.length;i++)a[i]=SERVICES.get(i).label;return a;}
    public static int addressHint(String value){
        String candidate=trim(value);for(int i=0;i<SERVICES.size();i++){Service s=SERVICES.get(i);if(s.protocol.equals("responses")&&candidate.equals(s.base+"/responses"))return i;if(s.protocol.equals("ollama")&&(candidate.equals(s.base+"/api/chat")||candidate.equals(s.base+"/api/tags")))return i;}for(int i=0;i<SERVICES.size();i++){String b=SERVICES.get(i).base;if(b.isEmpty())continue;if(candidate.equals(b)||candidate.equals(b+"/models")||candidate.equals(b+"/chat/completions")||candidate.equals(b+"/messages")||candidate.equals(b+"/responses"))return i;}return -1;
    }
    public static int hint(String key){
        if(key==null)return -1;if(key.startsWith("sk-ant-"))return 3;if(key.startsWith("sk-or-"))return 4;if(key.startsWith("gsk_"))return 5;if(key.startsWith("xai-"))return 8;if(key.startsWith("hf_"))return 13;if(key.startsWith("nvapi-"))return 14;if(key.startsWith("AIza"))return 0;return -1;
    }
}
