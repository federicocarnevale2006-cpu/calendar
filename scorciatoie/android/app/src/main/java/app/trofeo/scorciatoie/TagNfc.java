package app.trofeo.scorciatoie;

import android.app.Activity;
import android.content.Intent;
import android.nfc.NdefMessage;
import android.nfc.NdefRecord;
import android.nfc.NfcAdapter;
import android.nfc.Tag;
import android.nfc.tech.Ndef;
import android.nfc.tech.NdefFormatable;
import android.os.Bundle;
import android.os.Parcelable;
import android.widget.Toast;

import java.nio.charset.StandardCharsets;

/**
 * Legge i tag NFC preparati da Scorciatoie. Dentro c'è solo un codice a caso: chi non lo conosce
 * non può far partire niente, e quel codice vale solo per le automazioni che lo aspettano.
 */
public final class TagNfc extends Activity {
    static final String TIPO = "application/vnd.app.trofeo.scorciatoie";

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        String codice = codice(getIntent());
        if (codice != null) Motore.manda(this, new Regole.Evento("TAG_NFC", "tag", codice));
        finish();
    }

    private static String codice(Intent i) {
        if (i == null || !NfcAdapter.ACTION_NDEF_DISCOVERED.equals(i.getAction())) return null;
        Parcelable[] m = i.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES);
        if (m == null || m.length == 0) return null;
        for (NdefRecord r : ((NdefMessage) m[0]).getRecords())
            if (TIPO.equals(r.toMimeType())) {
                String s = new String(r.getPayload(), StandardCharsets.US_ASCII);
                return s.matches("[0-9a-f-]{36}") ? s : null;
            }
        return null;
    }

    /** Scrive il codice sul tag (cancella quello che c'era scritto). */
    static void scrivi(Tag tag, String codice) throws Exception {
        NdefMessage m = new NdefMessage(NdefRecord.createMime(TIPO, codice.getBytes(StandardCharsets.US_ASCII)));
        Ndef n = Ndef.get(tag);
        if (n != null) {
            try (Ndef x = n) {
                x.connect();
                if (!x.isWritable()) throw new Exception("il tag è protetto");
                if (x.getMaxSize() < m.getByteArrayLength()) throw new Exception("il tag è troppo piccolo");
                x.writeNdefMessage(m);
            }
            return;
        }
        NdefFormatable f = NdefFormatable.get(tag);
        if (f == null) throw new Exception("questo tag non si può scrivere");
        try (NdefFormatable x = f) { x.connect(); x.format(m); }
    }
}
