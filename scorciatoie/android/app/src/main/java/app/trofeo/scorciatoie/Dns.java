package app.trofeo.scorciatoie;

import java.util.Arrays;

/** Lettura e scrittura dei pacchetti DNS che passano nella VPN locale. */
final class Dns {
    private Dns() { }

    static boolean nomeValido(String h) {
        return h != null && h.length() <= 253
                && h.matches("(?i)([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z][a-z0-9-]{1,62}");
    }

    /** La domanda DNS dentro un pacchetto IPv4/UDP diretto alla porta 53, oppure null. */
    static byte[] domanda(byte[] p, int lung) {
        if (lung < 28 || lung > p.length || (p[0] & 0xF0) != 0x40) return null;
        int ih = (p[0] & 0x0F) * 4;
        if (ih < 20 || lung < ih + 8 || p[9] != 17) return null;
        if ((((p[6] & 0x3F) << 8) | (p[7] & 0xFF)) != 0) return null;          // niente pacchetti spezzati
        if (u16(p, ih + 2) != 53) return null;
        int ulen = u16(p, ih + 4);
        if (ulen < 8 + 12 || ih + ulen > lung) return null;
        return Arrays.copyOfRange(p, ih + 8, ih + ulen);
    }

    /** Il pacchetto di risposta: indirizzi e porte invertiti rispetto alla domanda. */
    static byte[] risposta(byte[] richiesta, byte[] dns) {
        int ih = (richiesta[0] & 0x0F) * 4, tot = 28 + dns.length;
        if (tot > 65535) return null;
        byte[] r = new byte[tot];
        r[0] = 0x45; metti(r, 2, tot); r[8] = 64; r[9] = 17;
        System.arraycopy(richiesta, 16, r, 12, 4);
        System.arraycopy(richiesta, 12, r, 16, 4);
        metti(r, 10, somma(r, 20));
        metti(r, 20, u16(richiesta, ih + 2));
        metti(r, 22, u16(richiesta, ih));
        metti(r, 24, 8 + dns.length);                                          // somma UDP a zero: ammesso in IPv4
        System.arraycopy(dns, 0, r, 28, dns.length);
        return r;
    }

    /** «Non riesco»: meglio di mandare la domanda in chiaro da un'altra parte. */
    static byte[] errore(byte[] domanda) {
        byte[] r = domanda.clone();
        r[2] = (byte) (0x80 | (domanda[2] & 0x79));
        r[3] = (byte) 0x82;
        return r;
    }

    static int somma(byte[] b, int n) {
        long s = 0;
        for (int i = 0; i + 1 < n; i += 2) s += u16(b, i);
        while ((s >> 16) != 0) s = (s & 0xFFFF) + (s >> 16);
        return (int) (~s & 0xFFFF);
    }

    static int u16(byte[] b, int i) { return ((b[i] & 0xFF) << 8) | (b[i + 1] & 0xFF); }
    private static void metti(byte[] b, int i, int v) { b[i] = (byte) (v >> 8); b[i + 1] = (byte) v; }
}
