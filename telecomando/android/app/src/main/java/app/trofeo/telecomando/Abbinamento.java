package app.trofeo.telecomando;

import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Il contenuto del codice QR del PC: «tpc1|indirizzi|porta|chiave». */
final class Abbinamento {
    final List<String> indirizzi; final int porta; final byte[] chiave;

    private Abbinamento(List<String> i, int p, byte[] k) { indirizzi = i; porta = p; chiave = k; }

    /** null se il testo non e' un codice del Telecomando. Si accettano solo indirizzi di una rete di casa. */
    static Abbinamento leggi(String testo) {
        if (testo == null || testo.length() > 200) return null;
        String[] p = testo.split("\\|", -1);
        if (p.length != 4 || !p[0].equals("tpc1") || !p[2].matches("[1-9][0-9]{0,4}")) return null;
        int porta = Integer.parseInt(p[2]);
        List<String> ip = new ArrayList<>();
        for (String s : p[1].split(",")) if (diCasa(s)) ip.add(s);
        byte[] k;
        try { k = Base64.getUrlDecoder().decode(p[3]); } catch (IllegalArgumentException e) { return null; }
        return porta > 65535 || ip.isEmpty() || ip.size() > 4 || k.length != 32 ? null : new Abbinamento(ip, porta, k);
    }

    static boolean diCasa(String s) {
        Matcher m = Pattern.compile("([0-9]{1,3})\\.([0-9]{1,3})\\.([0-9]{1,3})\\.([0-9]{1,3})").matcher(s);
        if (!m.matches()) return false;
        int[] n = new int[4];
        for (int i = 0; i < 4; i++) if ((n[i] = Integer.parseInt(m.group(i + 1))) > 255) return false;
        return n[0] == 10 || (n[0] == 192 && n[1] == 168) || (n[0] == 172 && n[1] >= 16 && n[1] <= 31);
    }
}
