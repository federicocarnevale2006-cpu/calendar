package app.trofeo.scorciatoie;

import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/** Cifra un testo con una password (PBKDF2 + AES-GCM). Senza parti di Android: si prova sul computer. */
final class Cripta {
    private Cripta() { }

    private static SecretKeySpec chiave(String password, byte[] sale) throws Exception {
        PBEKeySpec k = new PBEKeySpec(password.toCharArray(), sale, 200_000, 256);
        return new SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(k).getEncoded(), "AES");
    }

    /** Il risultato contiene sale (16), vettore (12) e testo cifrato, in Base64. */
    static String cifra(String testo, String password) throws Exception {
        if (password.isEmpty()) throw new Exception("scrivi la password");
        byte[] sale = new byte[16], iv = new byte[12];
        SecureRandom r = new SecureRandom();
        r.nextBytes(sale); r.nextBytes(iv);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, chiave(password, sale), new GCMParameterSpec(128, iv));
        byte[] d = c.doFinal(testo.getBytes(StandardCharsets.UTF_8));
        byte[] tutto = Arrays.copyOf(sale, 28 + d.length);
        System.arraycopy(iv, 0, tutto, 16, 12);
        System.arraycopy(d, 0, tutto, 28, d.length);
        return Base64.getEncoder().encodeToString(tutto);
    }

    static String decifra(String cifrato, String password) throws Exception {
        try {
            byte[] t = Base64.getDecoder().decode(cifrato.trim());
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, chiave(password, Arrays.copyOf(t, 16)), new GCMParameterSpec(128, t, 16, 12));
            return new String(c.doFinal(t, 28, t.length - 28), StandardCharsets.UTF_8);
        } catch (Exception e) { throw new Exception("password sbagliata o testo rovinato"); }
    }
}
