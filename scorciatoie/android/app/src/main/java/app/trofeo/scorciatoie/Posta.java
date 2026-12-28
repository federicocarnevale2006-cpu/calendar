package app.trofeo.scorciatoie;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Pattern;

/** Un'email semplice via SMTP, su un collegamento già cifrato. Senza Android: si prova sul computer. */
final class Posta {
    private Posta() { }
    private static final Pattern INDIRIZZO = Pattern.compile("[^\\s<>,;:\"()@]{1,64}@[A-Za-z0-9.-]{1,190}\\.[A-Za-z]{2,24}");

    static String indirizzo(String s) throws Exception {
        s = s.trim();
        if (!INDIRIZZO.matcher(s).matches()) throw new Exception("indirizzo email non valido");
        return s;
    }

    private static String base64(String s) { return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8)); }

    static String messaggio(String da, String a, String oggetto, String testo) {
        oggetto = oggetto.replaceAll("[\\r\\n]+", " ");
        if (oggetto.length() > 150) oggetto = oggetto.substring(0, 150);
        StringBuilder titolo = new StringBuilder();
        for (int i = 0, fine; i < oggetto.length(); i = fine) {
            fine = Math.min(oggetto.length(), i + 12);
            if (fine < oggetto.length() && Character.isHighSurrogate(oggetto.charAt(fine - 1))) fine--;
            titolo.append(i > 0 ? "\r\n " : "").append("=?UTF-8?B?").append(base64(oggetto.substring(i, fine))).append("?=");
        }
        return "From: <" + da + ">\r\nTo: <" + a + ">\r\nSubject: " + titolo
                + "\r\nMIME-Version: 1.0\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Transfer-Encoding: base64\r\n\r\n"
                + Base64.getMimeEncoder().encodeToString(testo.getBytes(StandardCharsets.UTF_8)) + "\r\n";
    }

    static void invia(InputStream in, OutputStream out, String utente, String password, String a, String oggetto, String testo) throws Exception {
        utente = indirizzo(utente);
        a = indirizzo(a);
        BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.US_ASCII));
        aspetta(r, "220");
        dici(out, "EHLO scorciatoie"); aspetta(r, "250");
        dici(out, "AUTH PLAIN " + base64("\0" + utente + "\0" + password)); aspetta(r, "235");
        dici(out, "MAIL FROM:<" + utente + ">"); aspetta(r, "250");
        dici(out, "RCPT TO:<" + a + ">"); aspetta(r, "250");
        dici(out, "DATA"); aspetta(r, "354");
        // il testo è in base64: nessuna riga può cominciare con un punto
        dici(out, messaggio(utente, a, oggetto, testo) + "."); aspetta(r, "250");
        dici(out, "QUIT");
    }

    private static void dici(OutputStream o, String riga) throws IOException {
        o.write((riga + "\r\n").getBytes(StandardCharsets.US_ASCII));
        o.flush();
    }

    private static void aspetta(BufferedReader r, String codice) throws Exception {
        String riga;
        int quante = 0;
        do {
            riga = r.readLine();
            if (riga == null || ++quante > 50) throw new Exception("la posta ha chiuso il collegamento");
        } while (riga.length() > 3 && riga.charAt(3) == '-');
        if (!riga.startsWith(codice))
            throw new Exception(riga.startsWith("535") || riga.startsWith("534") ? "indirizzo o password per app sbagliati" : "la posta ha rifiutato (" + riga.substring(0, Math.min(3, riga.length())) + ")");
    }
}
