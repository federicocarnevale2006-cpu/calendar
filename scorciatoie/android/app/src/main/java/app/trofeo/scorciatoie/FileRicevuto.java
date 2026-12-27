package app.trofeo.scorciatoie;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.widget.Toast;

/**
 * Un file «aperto con» o «condiviso con» Scorciatoie. Si legge solo il nome e il tipo; il contenuto viene copiato
 * (dentro l'app, sostituendo il precedente) solo se un'automazione deve trascriverlo.
 * Spento finché nessuna automazione lo usa.
 */
public class FileRicevuto extends Activity {
    public static final class Condividi extends FileRicevuto { }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try {
            Intent i = getIntent();
            boolean condiviso = Intent.ACTION_SEND.equals(i.getAction());
            @SuppressWarnings("deprecation") Uri u = condiviso ? (Uri) i.getParcelableExtra(Intent.EXTRA_STREAM) : i.getData();
            if (u != null && "content".equals(u.getScheme())) {
                String nome = "";
                try (Cursor q = getContentResolver().query(u, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                    if (q != null && q.moveToFirst() && q.getString(0) != null) nome = q.getString(0);
                } catch (RuntimeException senzaNome) { /* si prosegue senza */ }
                if (nome.length() > 200) nome = nome.substring(0, 200);
                if (serveCopia()) copia(u);
                Motore.manda(this, new Regole.Evento(condiviso ? "FILE_CONDIVISO" : "FILE_APERTO", "testo", nome,
                        "mime", String.valueOf(getContentResolver().getType(u))));
                Toast.makeText(this, "Ricevuto: " + nome, Toast.LENGTH_SHORT).show();
            }
        } catch (RuntimeException e) { App.nota("File non leggibile"); }
        finish();
    }

    static java.io.File copiato(android.content.Context c) { return new java.io.File(c.getCacheDir(), "ricevuto"); }

    private boolean serveCopia() {
        for (Automazione a : App.tutte(this)) if (a.attiva) for (Blocco b : a.fai)
            if (b.tipo.equals("TRASCRIVI") || b.s("c_tipo").equals("TRASCRIVI")) return true;
        return false;
    }

    // il permesso di leggere il file dura quanto questa schermata: la copia si fa subito
    private void copia(Uri u) {
        java.io.File meta = new java.io.File(getCacheDir(), "ricevuto.parte");
        try (java.io.InputStream in = getContentResolver().openInputStream(u);
             java.io.OutputStream out = java.nio.file.Files.newOutputStream(meta.toPath())) {
            byte[] b = new byte[65536];
            long quanti = 0;
            for (int n; (n = in.read(b)) > 0; ) {
                if ((quanti += n) > 100_000_000) throw new java.io.IOException("troppo grande");
                out.write(b, 0, n);
            }
        } catch (java.io.IOException | RuntimeException e) { App.nota("File troppo grande o non leggibile"); copiato(this).delete(); return; }
        meta.renameTo(copiato(this));
    }
}
