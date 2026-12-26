package app.trofeo.note;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Note, foto e promemoria stanno nella memoria privata dell'app, cifrati (AES-256-GCM) con una chiave che vive nel
 * portachiavi di Android e non si puo' estrarre. La scrittura passa da un file a parte: un'interruzione non rovina niente.
 */
final class Archivio {
    private static final String CHIAVE = "note";
    private Archivio() { }

    private static synchronized SecretKey chiave() throws GeneralSecurityException, IOException {
        KeyStore ks = KeyStore.getInstance("AndroidKeyStore");
        ks.load(null);
        if (ks.containsAlias(CHIAVE)) return (SecretKey) ks.getKey(CHIAVE, null);
        KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(CHIAVE, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256).build());
        return g.generateKey();
    }

    static byte[] cifra(byte[] chiaro) throws GeneralSecurityException, IOException {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, chiave());
        byte[] iv = c.getIV(), dati = c.doFinal(chiaro);
        byte[] out = new byte[1 + iv.length + dati.length];
        out[0] = (byte) iv.length;
        System.arraycopy(iv, 0, out, 1, iv.length);
        System.arraycopy(dati, 0, out, 1 + iv.length, dati.length);
        return out;
    }

    static byte[] decifra(byte[] in) throws GeneralSecurityException, IOException {
        if (in.length < 29 || in[0] < 12 || in[0] > 16) throw new GeneralSecurityException("file");
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, chiave(), new GCMParameterSpec(128, in, 1, in[0]));
        return c.doFinal(in, 1 + in[0], in.length - 1 - in[0]);
    }

    private static void scrivi(File f, byte[] chiaro) throws GeneralSecurityException, IOException {
        File nuovo = new File(f.getPath() + ".nuovo");
        try (FileOutputStream out = new FileOutputStream(nuovo)) { out.write(cifra(chiaro)); out.getFD().sync(); }
        Files.move(nuovo.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    private static byte[] leggi(File f) throws GeneralSecurityException, IOException {
        try (FileInputStream in = new FileInputStream(f)) { return decifra(in.readAllBytes()); }
    }

    private static File note(Context c) { return new File(c.getFilesDir(), "note"); }

    private static File foto(Context c, String id) throws IOException {
        if (!Regole.idValido(id)) throw new IOException("nome");
        File dir = new File(c.getFilesDir(), "foto");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("cartella");
        return new File(dir, id);
    }

    /** "" se non c'e' ancora niente, "!" se il file c'e' ma non si legge (le pagine allora non scrivono sopra). */
    static synchronized String leggiNote(Context c) {
        File f = note(c);
        if (!f.exists()) return "";
        try { return new String(leggi(f), StandardCharsets.UTF_8); } catch (Exception e) { return "!"; }
    }

    static synchronized boolean scriviNote(Context c, String json) {
        try { scrivi(note(c), json.getBytes(StandardCharsets.UTF_8)); return true; } catch (Exception e) { return false; }
    }

    static synchronized byte[] leggiFoto(Context c, String id) throws GeneralSecurityException, IOException { return leggi(foto(c, id)); }

    static synchronized void scriviFoto(Context c, String id, byte[] jpeg) throws GeneralSecurityException, IOException { scrivi(foto(c, id), jpeg); }

    /** Solo quando l'utente toglie la foto o elimina la nota. */
    static synchronized void togliFoto(Context c, String id) {
        try { Files.deleteIfExists(foto(c, id).toPath()); } catch (IOException ignored) { /* resta li', cifrata */ }
    }
}
