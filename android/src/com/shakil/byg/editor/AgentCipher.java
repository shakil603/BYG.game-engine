/* Original BYG credential cipher. MIT. Keystore supplies the key on Android. */
package com.shakil.byg.editor;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

public final class AgentCipher {
    private AgentCipher(){}
    public static final class Sealed {public final byte[] iv,data;Sealed(byte[] iv,byte[] data){this.iv=iv.clone();this.data=data.clone();}}
    public static Sealed seal(String text,SecretKey key,String binding)throws GeneralSecurityException{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.ENCRYPT_MODE,key);c.updateAAD(binding.getBytes(StandardCharsets.UTF_8));return new Sealed(c.getIV(),c.doFinal(text.getBytes(StandardCharsets.UTF_8)));
    }
    public static String open(byte[] iv,byte[] data,SecretKey key,String binding)throws GeneralSecurityException{
        Cipher c=Cipher.getInstance("AES/GCM/NoPadding");c.init(Cipher.DECRYPT_MODE,key,new GCMParameterSpec(128,iv));c.updateAAD(binding.getBytes(StandardCharsets.UTF_8));return new String(c.doFinal(data),StandardCharsets.UTF_8);
    }
}
