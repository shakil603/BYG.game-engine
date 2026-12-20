/* Original BYG private Sketchfab credential store. MIT. No bundled token. */
package com.shakil.byg.editor;
import android.content.*;
import android.security.keystore.*;
import android.util.Base64;
import java.io.IOException;
import java.security.KeyStore;
import javax.crypto.*;

public final class SketchfabSettings {
    private static final String ALIAS="byg_sketchfab_token_v1",BINDING="https://api.sketchfab.com/v3/";
    private SketchfabSettings(){}
    private static SharedPreferences p(Context c){return c.getSharedPreferences("byg_sketchfab_v1",Context.MODE_PRIVATE);}
    private static SecretKey key(boolean create)throws Exception{KeyStore s=KeyStore.getInstance("AndroidKeyStore");s.load(null);if(s.containsAlias(ALIAS))return (SecretKey)s.getKey(ALIAS,null);if(!create)throw new IOException("Saved token key is unavailable.");KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build());return g.generateKey();}
    public static boolean saved(Context c){return !p(c).getString("cipher","").isEmpty();}
    public static void save(Context c,String token)throws IOException{AiEndpoint.key(token);if(token.trim().isEmpty())throw new IOException("Paste a regenerated private Sketchfab API token.");try{AgentCipher.Sealed x=AgentCipher.seal(token,key(true),BINDING);if(!p(c).edit().putString("cipher",Base64.encodeToString(x.data,Base64.NO_WRAP)).putString("iv",Base64.encodeToString(x.iv,Base64.NO_WRAP)).commit())throw new IOException("Could not save token.");}catch(IOException e){throw e;}catch(Exception e){throw new IOException("Secure token storage is unavailable. No token was saved.");}}
    public static String token(Context c)throws IOException{java.util.Map<String,?> data=p(c).getAll();String ciphertext=data.get("cipher") instanceof String?(String)data.get("cipher"):"";if(ciphertext.isEmpty())throw new IOException("Add your private Sketchfab token in Token settings first.");try{return AgentCipher.open(Base64.decode((String)data.get("iv"),Base64.NO_WRAP),Base64.decode(ciphertext,Base64.NO_WRAP),key(false),BINDING);}catch(Exception e){throw new IOException("Saved token cannot be unlocked. Clear it and enter a new token.");}}
    public static void clear(Context c)throws IOException{if(!p(c).edit().clear().commit())throw new IOException("Could not clear token.");}
}
