package app.trofeo.telecomando;

import static org.junit.Assert.*;

import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** La schermata unica deve starci tutta anche su un telefono piccolo. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w360dp-h640dp-xhdpi")
public class SchermataTest {
    private static MainActivity apri() {
        MainActivity a = Robolectric.buildActivity(MainActivity.class).create().start().visible().get();
        a.mostraPrincipale();
        return a;
    }

    /** Dispone la schermata in un'altezza data (tolte barre di sistema o tastiera). */
    private static View disponi(MainActivity a, int altoDp) {
        float d = a.getResources().getDisplayMetrics().density;
        View r = ((ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0);
        r.setPadding((int) (18 * d), (int) (10 * d), (int) (18 * d), (int) (12 * d));
        r.measure(View.MeasureSpec.makeMeasureSpec((int) (360 * d), View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec((int) (altoDp * d), View.MeasureSpec.EXACTLY));
        r.layout(0, 0, r.getMeasuredWidth(), r.getMeasuredHeight());
        return r;
    }

    /** Controlla che tutto cio' che si vede stia dentro il proprio contenitore e non sia schiacciato. */
    private static void tuttoDentro(View v) {
        if (!(v instanceof ViewGroup)) return;
        ViewGroup g = (ViewGroup) v;
        for (int i = 0; i < g.getChildCount(); i++) {
            View f = g.getChildAt(i);
            if (f.getVisibility() != View.VISIBLE) continue;
            String chi = f.getClass().getSimpleName() + " " + (f instanceof TextView ? ((TextView) f).getText() : f.getContentDescription());
            assertTrue("esce sotto: " + chi, f.getBottom() <= g.getHeight());
            assertTrue("esce a destra: " + chi, f.getRight() <= g.getWidth());
            assertTrue("schiacciato: " + chi, f.getHeight() > 0 && f.getWidth() > 0);
            if (!(f instanceof android.widget.EditText)) tuttoDentro(f);
        }
    }

    @Test public void telecomando() {
        View r = disponi(apri(), 592);
        tuttoDentro(r);
        float d = r.getResources().getDisplayMetrics().density;
        assertTrue("trackpad troppo piccolo", r.findViewWithTag("tappeto").getHeight() >= 130 * d);
    }

    @Test public void conLaTastiera() {
        MainActivity a = apri();
        a.apriTastiera();
        View r = disponi(a, 320);
        tuttoDentro(r);
        float d = r.getResources().getDisplayMetrics().density;
        assertTrue("trackpad troppo piccolo", r.findViewWithTag("tappeto").getHeight() >= 40 * d);
    }
}
