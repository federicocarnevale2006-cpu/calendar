package app.trofeo.scorciatoie;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Salva quello che arriva solo se è lungo giusto e ha l'impronta giusta. Nessuna parte di Android. */
final class Verifica {
    static void salva(InputStream in, File dove, long grandezza, String sha256) throws IOException {
        MessageDigest d;
        try { d = MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException e) { throw new IOException(e); }
        long letti = 0;
        try (OutputStream out = Files.newOutputStream(dove.toPath())) {
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) > 0; ) {
                letti += n;
                if (letti > grandezza) throw new IOException("file più grande del previsto");
                d.update(b, 0, n);
                out.write(b, 0, n);
            }
        }
        StringBuilder s = new StringBuilder();
        for (byte x : d.digest()) s.append(String.format("%02x", x & 0xff));
        if (letti != grandezza || !s.toString().equals(sha256)) throw new IOException("il file scaricato non è quello previsto");
    }
}
