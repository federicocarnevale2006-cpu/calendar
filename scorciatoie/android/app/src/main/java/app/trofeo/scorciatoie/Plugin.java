package app.trofeo.scorciatoie;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.os.Bundle;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.TimeUnit;

/** I plugin fatti per Tasker (protocollo «Locale»). Si parla solo con il plugin scelto, mai a tutti. */
final class Plugin {
    static final String CONFIGURA = "com.twofortyfouram.locale.intent.action.EDIT_SETTING";
    static final String CONFIGURA_CONDIZIONE = "com.twofortyfouram.locale.intent.action.EDIT_CONDITION";
    private static final String FAI = "com.twofortyfouram.locale.intent.action.FIRE_SETTING";
    private static final String CHIEDI = "com.twofortyfouram.locale.intent.action.QUERY_CONDITION";
    static final String PACCO = "com.twofortyfouram.locale.intent.extra.BUNDLE";
    static final String FRASE = "com.twofortyfouram.locale.intent.extra.BLURB";

    private Plugin() { }

    /** Il valore salvato: «pacchetto|dati». */
    static String salva(String pacchetto, Bundle b) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (String k : b.keySet()) m.put(k, b.get(k));
        return pacchetto + "|" + Pacco.chiudi(m);
    }

    private static Intent messaggio(Context c, String azione, String valore) throws Exception {
        int k = valore.indexOf('|');
        if (k < 1) throw new Exception("scegli il plugin");
        String pacchetto = valore.substring(0, k);
        Bundle b = new Bundle();
        for (Map.Entry<String, Object> e : Pacco.apri(valore.substring(k + 1)).entrySet()) {
            Object v = e.getValue();
            if (v instanceof Integer) b.putInt(e.getKey(), (Integer) v);
            else if (v instanceof Long) b.putLong(e.getKey(), (Long) v);
            else if (v instanceof Boolean) b.putBoolean(e.getKey(), (Boolean) v);
            else b.putString(e.getKey(), (String) v);
        }
        Intent i = new Intent(azione).setPackage(pacchetto);
        List<ResolveInfo> l = c.getPackageManager().queryBroadcastReceivers(i, 0);
        if (l.isEmpty()) throw new Exception("il plugin non è più installato");
        return i.setComponent(new ComponentName(pacchetto, l.get(0).activityInfo.name))
                .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES).putExtra(PACCO, b);
    }

    static void fai(Context c, String valore) throws Exception { c.sendBroadcast(messaggio(c, FAI, valore)); }

    /** true = il plugin dice che la condizione è vera. Da un filo di lavoro. */
    static boolean chiedi(Context c, String valore) throws Exception {
        SynchronousQueue<Integer> q = new SynchronousQueue<>();
        c.sendOrderedBroadcast(messaggio(c, CHIEDI, valore), null, new BroadcastReceiver() {
            @Override public void onReceive(Context x, Intent i) { q.offer(getResultCode()); }
        }, new android.os.Handler(android.os.Looper.getMainLooper()), 18, null, null);
        Integer r = q.poll(8, TimeUnit.SECONDS);
        if (r == null || (r != 16 && r != 17)) throw new Exception("il plugin non sa rispondere");
        return r == 16;
    }
}
