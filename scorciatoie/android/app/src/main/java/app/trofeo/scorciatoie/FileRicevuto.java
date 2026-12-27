package app.trofeo.scorciatoie;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.widget.Toast;

/**
 * Un file «aperto con» o «condiviso con» Scorciatoie. Si legge solo il nome e il tipo, mai il contenuto.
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
                Motore.manda(this, new Regole.Evento(condiviso ? "FILE_CONDIVISO" : "FILE_APERTO", "testo", nome,
                        "mime", String.valueOf(getContentResolver().getType(u))));
                Toast.makeText(this, "Ricevuto: " + nome, Toast.LENGTH_SHORT).show();
            }
        } catch (RuntimeException e) { App.nota("File non leggibile"); }
        finish();
    }
}
