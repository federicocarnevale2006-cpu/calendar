package app.trofeo.scorciatoie;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.Arrays;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/** La chiave dell'AI: cifrata con una chiave del telefono che non esce mai. Non finisce nei file esportati. */
final class Cassaforte {
    private Cassaforte() { }
    private static final String NOME = "scorciatoie-ai";

    private static SharedPreferences p(Context c) { return c.getSharedPreferences("ai", Context.MODE_PRIVATE); }

    private static SecretKey chiave() throws Exception {
        KeyStore k = KeyStore.getInstance("AndroidKeyStore");
        k.load(null);
        SecretKey s = (SecretKey) k.getKey(NOME, null);
        if (s != null) return s;
        KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(NOME, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build());
        return g.generateKey();
    }

    static void salva(Context c, String servizio, String segreto) throws Exception {
        if (segreto.isEmpty()) { p(c).edit().remove("k_" + servizio).apply(); return; }
        Cipher x = Cipher.getInstance("AES/GCM/NoPadding");
        x.init(Cipher.ENCRYPT_MODE, chiave());
        byte[] iv = x.getIV(), dati = x.doFinal(segreto.getBytes(StandardCharsets.UTF_8));
        byte[] tutto = Arrays.copyOf(iv, iv.length + dati.length);
        System.arraycopy(dati, 0, tutto, iv.length, dati.length);
        p(c).edit().putString("k_" + servizio, Base64.encodeToString(tutto, Base64.NO_WRAP)).apply();
    }

    static boolean ha(Context c, String servizio) { return p(c).contains("k_" + servizio); }

    static String leggi(Context c, String servizio) throws Exception {
        String s = p(c).getString("k_" + servizio, null);
        if (s == null) throw new Exception("manca la chiave AI: Impostazioni → Intelligenza artificiale");
        byte[] t = Base64.decode(s, Base64.NO_WRAP);
        Cipher x = Cipher.getInstance("AES/GCM/NoPadding");
        x.init(Cipher.DECRYPT_MODE, chiave(), new GCMParameterSpec(128, t, 0, 12));
        return new String(x.doFinal(t, 12, t.length - 12), StandardCharsets.UTF_8);
    }
}
