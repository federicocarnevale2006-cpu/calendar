package app.trofeo.telecomando;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/** Il collegamento cifrato col PC (gemello di pc/protocollo). Senza parti di Android, cosi' si prova. */
final class Collegamento implements AutoCloseable {
    private final Socket presa = new Socket();
    private DataInputStream in;
    private OutputStream out;
    private SecretKeySpec invio, ricevo;
    private long nInvio, nRicevo;

    private Collegamento() { }

    /** Prova gli indirizzi scritti nel codice. Riesce solo se dall'altra parte c'e' chi ha la stessa chiave. */
    static Collegamento apri(Abbinamento a) throws IOException, GeneralSecurityException {
        IOException ultimo = new IOException("nessun indirizzo");
        for (String ip : a.indirizzi) {
            Collegamento c = new Collegamento();
            try {
                c.presa.connect(new InetSocketAddress(ip, a.porta), 1500);
                c.presa.setSoTimeout(4000);
                c.presa.setTcpNoDelay(true);
                c.saluta(a.chiave);
                return c;
            } catch (IOException e) { c.close(); ultimo = e; }
            catch (GeneralSecurityException e) { c.close(); throw e; }
        }
        throw ultimo;
    }

    private String primaRisposta;

    String primaRisposta() { return primaRisposta; }

    private void saluta(byte[] chiave) throws IOException, GeneralSecurityException {
        in = new DataInputStream(presa.getInputStream());
        out = presa.getOutputStream();
        byte[] s = new byte[20];
        in.readFully(s);
        if (s[0] != 'T' || s[1] != 'P' || s[2] != 'C' || s[3] != '1') throw new IOException("non e' il PC");
        byte[] ns = new byte[16], nc = new byte[16];
        System.arraycopy(s, 4, ns, 0, 16);
        new SecureRandom().nextBytes(nc);
        out.write(nc);
        invio = deriva(chiave, "c2s", ns, nc);
        ricevo = deriva(chiave, "s2c", ns, nc);
        scrivi("ciao");
        primaRisposta = leggi();
    }

    private static SecretKeySpec deriva(byte[] chiave, String verso, byte[] ns, byte[] nc) throws GeneralSecurityException {
        Mac m = Mac.getInstance("HmacSHA256");
        m.init(new SecretKeySpec(chiave, "HmacSHA256"));
        m.update(verso.getBytes(StandardCharsets.US_ASCII));
        m.update(ns);
        m.update(nc);
        return new SecretKeySpec(m.doFinal(), "AES");
    }

    private static byte[] cifra(int modo, SecretKeySpec k, long n, byte[] dati) throws GeneralSecurityException {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(modo, k, new GCMParameterSpec(128, ByteBuffer.allocate(12).putInt(0).putLong(n).array()));
        return c.doFinal(dati);
    }

    void scrivi(String riga) throws IOException, GeneralSecurityException {
        byte[] p = riga.getBytes(StandardCharsets.UTF_8);
        if (p.length > 4080) throw new IOException("troppo lungo");
        byte[] c = cifra(Cipher.ENCRYPT_MODE, invio, nInvio++, p);
        out.write(ByteBuffer.allocate(2 + c.length).putShort((short) c.length).put(c).array());
        out.flush();
    }

    String leggi() throws IOException, GeneralSecurityException {
        int n = in.readUnsignedShort();
        if (n < 16 || n > 4096) throw new IOException("risposta non valida");
        byte[] c = new byte[n];
        in.readFully(c);
        return new String(cifra(Cipher.DECRYPT_MODE, ricevo, nRicevo++, c), StandardCharsets.UTF_8);
    }

    @Override public void close() {
        try { presa.close(); } catch (IOException ignorato) { }
    }
}
