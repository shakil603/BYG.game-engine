/* BYG device-only service credentials. MIT. Never part of chat/context/export. */
package com.shakil.byg.editor;
import android.security.keystore.*;
import android.util.Base64;
import java.io.IOException;
import java.security.KeyStore;
import javax.crypto.*;
import org.json.*;

public final class BygSecrets {
    private static final String ALIAS="byg_service_keys_v1";
    private BygSecrets(){}
    private static SecretKey key(boolean create)throws Exception {
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
        if(store.containsAlias(ALIAS))return (SecretKey)store.getKey(ALIAS,null);
        if(!create)throw new IOException("Device credential key is unavailable.");
        KeyGenerator generator=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setRandomizedEncryptionRequired(true).build());
        return generator.generateKey();
    }
    public static JSONObject seal(String value,String binding)throws IOException {
        AiEndpoint.key(value);
        try {
            JSONObject out=new JSONObject();
            if(value.isEmpty())return out;
            AgentCipher.Sealed sealed=AgentCipher.seal(value,key(true),binding);
            return out.put("cipher",Base64.encodeToString(sealed.data,Base64.NO_WRAP)).put("iv",Base64.encodeToString(sealed.iv,Base64.NO_WRAP));
        }catch(Exception e){throw new IOException("Secure device storage failed. No credential was saved.");}
    }
    public static String open(JSONObject data,String binding)throws IOException {
        if(data.optString("cipher").isEmpty())return "";
        try{return AgentCipher.open(Base64.decode(data.getString("iv"),Base64.NO_WRAP),Base64.decode(data.getString("cipher"),Base64.NO_WRAP),key(false),binding);}
        catch(Exception e){throw new IOException("Saved service credential cannot be unlocked. Enter it again.");}
    }
}
