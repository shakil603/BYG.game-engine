/* BYG master consent. MIT. The switch authorises bounded capabilities, not root/cloud privileges. */
package com.shakil.byg.editor;
import android.content.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class AgentMode {
    private AgentMode(){}
    private static SharedPreferences p(Context c){return c.getSharedPreferences("byg_agent_mode_v1",Context.MODE_PRIVATE);}
    public static boolean enabled(Context c){return p(c).getBoolean("enabled",false);}
    public static String fingerprint(List<AgentConfig> list) {
        List<String> values=new ArrayList<>();for(AgentConfig a:list)values.add(a.fingerprint());Collections.sort(values);
        StringBuilder text=new StringBuilder("BYG bounded agent permissions v1\n");for(String value:values)text.append(value).append('\n');return AiWorkspace.hash(text.toString().getBytes(StandardCharsets.UTF_8));
    }
    public static boolean approved(Context c,List<AgentConfig> list){return enabled(c)&&p(c).getString("grant","").equals(fingerprint(list));}
    public static void grant(Context c,List<AgentConfig> list)throws IOException {if(!p(c).edit().putBoolean("enabled",true).putString("grant",fingerprint(list)).commit())throw new IOException("Agent Mode permission could not be saved. No automatic work is authorised.");}
    public static void disable(Context c)throws IOException {if(!p(c).edit().putBoolean("enabled",false).remove("grant").commit())throw new IOException("Could not disable Agent Mode.");}
    public static void check(Context c,List<AgentConfig> approved)throws IOException {
        if(!approved(c,approved)||!fingerprint(AgentStore.list(c)).equals(fingerprint(approved)))throw new IOException("Agent Mode was disabled or model settings changed. Automatic work stopped; review permissions again.");
    }
    public static String describe(List<AgentConfig> agents,String project) {
        StringBuilder out=new StringBuilder("ONE MASTER PERMISSION\n\nInside projects you select, BYG may automatically read eligible source text, include saved memory, create new projects, and create/replace supported text files with private backups and conflict checks. Save/close editor buffers before sending a task.\n\nAll configured models participate (up to 3 requests in parallel), then the selected lead combines their real results. Goals, bounded chat/memory, selected source and peer outputs are shared with these services; normal API usage charges may apply:\n");
        if(agents.isEmpty())out.append("No models configured yet. Add a real model/API key first; changing the model roster requires renewed permission.\n");
        for(AgentConfig a:agents)out.append("• ").append(a.name).append(" / ").append(a.model).append("\n  ").append(a.base).append('\n');
        out.append("\nCurrent project: ").append(project==null?"None — the AI can propose a new BYG project in your selected workspace (default: Internal storage/BYG/Projects)":project);
        out.append("\n\nFREE ASSETS: search supported/configured asset APIs and automatically download/import at most 2 verified free CC0/CC BY 4.0 glTF/GLB assets per task, each ≤64 MiB, into new folders. Required source/licence credits are retained. Queries go to those providers; provider tokens never go to AI or unrelated media hosts.\n\nNOT GRANTED: reading credentials/private/hidden/add-on files, access outside selected projects, deleting existing files, paid purchases, account changes, public publishing, shell/editor/game/test/export execution or bypassing Android/provider permissions. Those capabilities are unavailable here or need a separate deliberate workflow. Keys, compatible APIs and downloaded voice data still need real setup.\n\nStop halts pending calls/downloads; completed text writes have private backups/undo. Imported asset folders are not deleted by text undo. Disabling restores per-request context and full-file review. No unlimited/perfect memory or automatic test-success claim.");return out.toString();
    }
}
