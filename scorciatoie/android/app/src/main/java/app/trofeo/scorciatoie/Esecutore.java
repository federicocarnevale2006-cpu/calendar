package app.trofeo.scorciatoie;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.os.BatteryManager;
import android.os.Build;
import android.provider.AlarmClock;
import android.database.Cursor;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.net.VpnService;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.MediaStore;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.view.KeyEvent;
import android.widget.Toast;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Fa davvero le azioni. */
final class Esecutore {
    private final Context c;
    private static TextToSpeech voce;
    static volatile boolean torcia;
    private static Ringtone suono;
    Esecutore(Context c) { this.c = c.getApplicationContext(); }

    static int canale(String s) {
        switch (s) {
            case "suoneria": return AudioManager.STREAM_RING;
            case "notifiche": return AudioManager.STREAM_NOTIFICATION;
            case "sveglia": return AudioManager.STREAM_ALARM;
            case "chiamata": return AudioManager.STREAM_VOICE_CALL;
            default: return AudioManager.STREAM_MUSIC;
        }
    }

    private static final java.util.ArrayDeque<Long> sms = new java.util.ArrayDeque<>();
    /** Al massimo 5 SMS l'ora: un errore in un'automazione non deve costare soldi. */
    private static synchronized boolean frenoSms() {
        long ora = android.os.SystemClock.elapsedRealtime();
        while (!sms.isEmpty() && ora - sms.peekFirst() > 3600_000L) sms.pollFirst();
        if (sms.size() >= 5) return false;
        sms.addLast(ora);
        return true;
    }

    private static final java.util.ArrayDeque<Long> email = new java.util.ArrayDeque<>();
    private static synchronized boolean frenoEmail() {
        long ora = android.os.SystemClock.elapsedRealtime();
        while (!email.isEmpty() && ora - email.peekFirst() > 3600_000L) email.pollFirst();
        if (email.size() >= 10) return false;
        email.addLast(ora);
        return true;
    }

    private static final java.util.ArrayDeque<Long> chiamate = new java.util.ArrayDeque<>();
    private static synchronized boolean frenoChiamate() {
        long ora = android.os.SystemClock.elapsedRealtime();
        while (!chiamate.isEmpty() && ora - chiamate.peekFirst() > 3600_000L) chiamate.pollFirst();
        if (chiamate.size() >= 5) return false;
        chiamate.addLast(ora);
        return true;
    }

    /** «dati.0.nome» dentro un oggetto o un elenco JSON. */
    private static String json(String testo, String percorso) throws Exception {
        try {
            Object o = new org.json.JSONTokener(testo).nextValue();
            for (String k : percorso.split("\\.")) {
                if (k.isEmpty()) continue;
                if (o instanceof org.json.JSONObject) o = ((org.json.JSONObject) o).get(k);
                else if (o instanceof org.json.JSONArray) o = ((org.json.JSONArray) o).get(Integer.parseInt(k));
                else throw new Exception();
            }
            return String.valueOf(o);
        } catch (Exception x) { throw new Exception("nel JSON non trovo «" + percorso + "»"); }
    }

    private void fluttua(String testo, int secondi) {
        new Handler(Looper.getMainLooper()).post(() -> {
            Stile s = new Stile(c);
            android.view.WindowManager w = c.getSystemService(android.view.WindowManager.class);
            android.widget.TextView t = s.scritta(testo, 15, Stile.TESTO, true);
            t.setBackground(s.forma(0xF01D1D25, 18));
            t.setPadding(s.dp(16), s.dp(10), s.dp(16), s.dp(10));
            android.view.WindowManager.LayoutParams p = new android.view.WindowManager.LayoutParams(-2, -2,
                    android.view.WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    android.graphics.PixelFormat.TRANSLUCENT);
            p.gravity = android.view.Gravity.TOP | android.view.Gravity.CENTER_HORIZONTAL;
            p.y = s.dp(48);
            Runnable via = () -> { if (t.isAttachedToWindow()) w.removeView(t); };
            t.setOnClickListener(v -> { via.run(); Motore.manda(c, new Regole.Evento("TESTO_TOCCATO", "testo", testo)); });      // un tocco lo chiude
            try { w.addView(t, p); } catch (RuntimeException x) { App.nota("Non riesco a mostrare il testo"); return; }
            new Handler(Looper.getMainLooper()).postDelayed(via, secondi * 1000L);
        });
    }

    private static android.os.PowerManager.WakeLock acceso;
    @SuppressWarnings("deprecation")
    private synchronized void tieniAcceso(int minuti) {
        if (acceso != null && acceso.isHeld()) acceso.release();
        acceso = null;
        if (minuti == 0) return;
        acceso = c.getSystemService(android.os.PowerManager.class)
                .newWakeLock(android.os.PowerManager.SCREEN_DIM_WAKE_LOCK | android.os.PowerManager.ACQUIRE_CAUSES_WAKEUP, "scorciatoie:acceso");
        acceso.acquire(minuti * 60_000L);
    }

    private void sfondo(String foto, String dove) throws Exception {
        Uri u = Uri.parse(foto);
        if (!"content".equals(u.getScheme())) throw new Exception("scegli l'immagine");
        android.app.WallpaperManager w = android.app.WallpaperManager.getInstance(c);
        int quali = "solo home".equals(dove) ? android.app.WallpaperManager.FLAG_SYSTEM : "solo blocco".equals(dove) ? android.app.WallpaperManager.FLAG_LOCK
                : android.app.WallpaperManager.FLAG_SYSTEM | android.app.WallpaperManager.FLAG_LOCK;
        try (java.io.InputStream in = c.getContentResolver().openInputStream(u)) { w.setStream(in, null, true, quali); }
        catch (SecurityException | java.io.IOException x) { throw new Exception("non riesco a leggere l'immagine: sceglila di nuovo"); }
    }

    private Uri ultimaFoto() throws Exception {
        try (android.database.Cursor q = c.getContentResolver().query(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                new String[]{android.provider.MediaStore.Images.Media._ID}, null, null, android.provider.MediaStore.Images.Media.DATE_ADDED + " DESC")) {
            if (q != null && q.moveToFirst())
                return android.content.ContentUris.withAppendedId(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, q.getLong(0));
        } catch (SecurityException x) { throw new Exception("manca il permesso: foto"); }
        throw new Exception("non trovo foto");
    }

    private android.graphics.Bitmap immagine(Uri foto, int massimo) throws Exception {
        android.graphics.ImageDecoder.Source s = android.graphics.ImageDecoder.createSource(c.getContentResolver(), foto);
        return android.graphics.ImageDecoder.decodeBitmap(s, (d, info, src) -> {
            d.setAllocator(android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE);
            int grande = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
            if (grande > massimo) d.setTargetSampleSize((grande + massimo - 1) / massimo);
        });
    }

    private String leggiQr(Uri foto) throws Exception {
        android.graphics.Bitmap bm = immagine(foto, 1600);
        int[] p = new int[bm.getWidth() * bm.getHeight()];
        bm.getPixels(p, 0, bm.getWidth(), 0, 0, bm.getWidth(), bm.getHeight());
        return Qr.leggi(p, bm.getWidth(), bm.getHeight());
    }

    private void salvaEMostraQr(String testo) throws Exception {
        android.graphics.Bitmap bm = android.graphics.Bitmap.createBitmap(Qr.disegna(testo, 800), 800, 800, android.graphics.Bitmap.Config.ARGB_8888);
        android.content.ContentValues v = new android.content.ContentValues();
        v.put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, "QR_" + System.currentTimeMillis() + ".png");
        v.put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "image/png");
        v.put(android.provider.MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/Scorciatoie");
        Uri u = c.getContentResolver().insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
        try (java.io.OutputStream o = c.getContentResolver().openOutputStream(u)) { bm.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, o); }
        mostra(new Intent(Intent.ACTION_VIEW).setDataAndType(u, "image/png").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
    }

    private String contatto(boolean cercoNumero, String chi) throws Exception {
        if (chi.isEmpty()) throw new Exception("scrivi chi cercare");
        Uri u = cercoNumero
                ? Uri.withAppendedPath(android.provider.ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI, Uri.encode(chi))
                : Uri.withAppendedPath(android.provider.ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(chi));
        String colonna = cercoNumero ? android.provider.ContactsContract.CommonDataKinds.Phone.NUMBER : android.provider.ContactsContract.PhoneLookup.DISPLAY_NAME;
        try (android.database.Cursor q = c.getContentResolver().query(u, new String[]{colonna}, null, null, null)) {
            if (q != null && q.moveToFirst() && q.getString(0) != null) return q.getString(0);
        }
        throw new Exception("in rubrica non trovo «" + chi + "»");
    }

    /** Comando a un'altra app scelta per nome. Mai verso se stessa, mai chiamate (quelle hanno il loro blocco e il loro limite). */
    private void comando(Blocco b, Regole.Evento e) throws Exception {
        String azione = b.s("azione").trim(), app = b.s("app").trim(), dati = riempi(b.s("dati"), e).trim();
        if (azione.isEmpty()) throw new Exception("scrivi l'azione");
        if (app.equals(c.getPackageName())) throw new Exception("non verso Scorciatoie stessa");
        if (azione.contains("CALL")) throw new Exception("per chiamare usa il blocco «Chiama»");
        if (dati.startsWith("file:")) throw new Exception("indirizzo non permesso");
        Intent i = new Intent(azione);
        if (!dati.isEmpty()) i.setData(Uri.parse(dati));
        if (!app.isEmpty()) i.setPackage(app);
        // prima si divide, poi si riempie: un testo arrivato da fuori non può aggiungere altri extra
        for (String coppia : b.s("extra").split(";")) {
            int k = coppia.indexOf('=');
            if (k > 0) i.putExtra(coppia.substring(0, k).trim(), riempi(coppia.substring(k + 1), e));
        }
        if ("apri schermata".equals(b.s("tipo"))) mostra(i);
        else {
            if (app.isEmpty()) throw new Exception("scrivi il pacchetto dell'app");
            c.sendBroadcast(i);
        }
    }

    /** Comanda solo i lettori di musica: YouTube, browser e altri video restano come sono. */
    private void soloMusica(String comando) throws Exception {
        android.content.ComponentName noi = new android.content.ComponentName(c, Notifiche.class);
        esigi(c.getSystemService(NotificationManager.class).isNotificationListenerAccessGranted(noi),
                "accesso alle notifiche (serve per comandare solo le app di musica)");
        java.util.List<android.media.session.MediaController> tutti =
                c.getSystemService(android.media.session.MediaSessionManager.class).getActiveSessions(noi), musica = new java.util.ArrayList<>();
        boolean altroSuona = false;
        for (android.media.session.MediaController m : tutti) {
            boolean audio = false;
            try {
                audio = c.getPackageManager().getApplicationInfo(m.getPackageName(), 0).category == android.content.pm.ApplicationInfo.CATEGORY_AUDIO;
            } catch (android.content.pm.PackageManager.NameNotFoundException ignorato) { }
            if (Musica.diMusica(m.getPackageName(), audio)) musica.add(m);
            else if (suona(m)) altroSuona = true;
        }
        switch (comando) {
            case "pausa":
                for (android.media.session.MediaController m : musica) if (suona(m)) {
                    m.getTransportControls().pause();
                    Motore.pausate.add(m.getPackageName());
                    Motore.pausataDaNoi = true;
                }
                break;
            case "riprendi": {
                boolean avevamo = !Motore.pausate.isEmpty();
                // se intanto stai guardando un video, la musica non ci parte sopra
                if (!altroSuona)
                    for (android.media.session.MediaController m : musica)
                        if (!avevamo || Motore.pausate.contains(m.getPackageName())) { m.getTransportControls().play(); break; }
                // nessun lettore aperto (es. cuffie appena collegate): come il tasto play
                if (!avevamo && tutti.isEmpty()) tasto(KeyEvent.KEYCODE_MEDIA_PLAY);
                Motore.pausataDaNoi = false;
                Motore.pausate.clear();
                break;
            }
            default: {
                android.media.session.MediaController scelto = null;
                for (android.media.session.MediaController m : musica) if (scelto == null || suona(m) && !suona(scelto)) scelto = m;
                int k = comando.equals("avanti") ? KeyEvent.KEYCODE_MEDIA_NEXT : comando.equals("indietro") ? KeyEvent.KEYCODE_MEDIA_PREVIOUS
                        : KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE;
                if (scelto != null) {
                    android.media.session.MediaController.TransportControls t = scelto.getTransportControls();
                    if (comando.equals("avanti")) t.skipToNext();
                    else if (comando.equals("indietro")) t.skipToPrevious();
                    else if (suona(scelto)) t.pause();
                    else t.play();
                } else if (tutti.isEmpty()) tasto(k);
            }
        }
    }

    private static boolean suona(android.media.session.MediaController m) {
        android.media.session.PlaybackState s = m.getPlaybackState();
        return s != null && (s.getState() == android.media.session.PlaybackState.STATE_PLAYING
                || s.getState() == android.media.session.PlaybackState.STATE_BUFFERING);
    }

    private void tasto(int codice) {
        AudioManager a = c.getSystemService(AudioManager.class);
        a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, codice));
        a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, codice));
    }

    private void esigi(boolean ok, String cosa) throws Exception { if (!ok) throw new Exception("manca il permesso: " + cosa); }

    String riempi(String t, Regole.Evento e) {
        Date d = new Date();
        return Regole.riempi(t, new SimpleDateFormat("HH:mm", Locale.ITALY).format(d), new SimpleDateFormat("d MMMM", Locale.ITALY).format(d),
                c.getSystemService(BatteryManager.class).getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY), e.s("testo"),
                n -> Variabili.leggi(c, n));
    }

    private void mostra(Intent i) throws Exception {
        esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
        try { c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (android.content.ActivityNotFoundException x) { throw new Exception("sul telefono non c'e' un'app per farlo"); }
    }

    private static String numeroTelefono(String s) throws Exception {
        String n = s.replaceAll("[ ().-]", "");
        if (!n.matches("\\+?[0-9*#]{2,20}")) throw new Exception("numero non valido");
        return n;
    }

    private static String pannello(String quale) {
        switch (quale) {
            case "internet": return "android.settings.panel.action.INTERNET_CONNECTIVITY";
            case "Wi-Fi": return "android.settings.panel.action.WIFI";
            case "Bluetooth": return Settings.ACTION_BLUETOOTH_SETTINGS;
            case "volume": return "android.settings.panel.action.VOLUME";
            case "NFC": return "android.settings.panel.action.NFC";
            case "posizione": return Settings.ACTION_LOCATION_SOURCE_SETTINGS;
            case "accessibilità": return Settings.ACTION_ACCESSIBILITY_SETTINGS;
            case "blocco schermo": return Settings.ACTION_SECURITY_SETTINGS;
            case "aereo": return Settings.ACTION_AIRPLANE_MODE_SETTINGS;
            case "batteria": return Settings.ACTION_BATTERY_SAVER_SETTINGS;
            default: return Settings.ACTION_DISPLAY_SETTINGS;
        }
    }

    private static synchronized void ferma() { if (suono != null) { suono.stop(); suono = null; } }

    private synchronized void suona(String quale) throws Exception {
        ferma();
        int tipo = "sveglia".equals(quale) ? RingtoneManager.TYPE_ALARM : "suoneria".equals(quale) ? RingtoneManager.TYPE_RINGTONE : RingtoneManager.TYPE_NOTIFICATION;
        Ringtone r = RingtoneManager.getRingtone(c, RingtoneManager.getDefaultUri(tipo));
        if (r == null) throw new Exception("nessun suono impostato sul telefono");
        synchronized (Esecutore.class) { suono = r; }
        r.play();
        new Handler(Looper.getMainLooper()).postDelayed(r::stop, 30_000);   // mai all'infinito
    }

    void fai(Blocco b, Regole.Evento e) throws Exception {
        AudioManager audio = c.getSystemService(AudioManager.class);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        switch (b.tipo) {
            case "VOLUME": {
                int s = canale(b.s("canale")), max = audio.getStreamMaxVolume(s), min = audio.getStreamMinVolume(s);
                audio.setStreamVolume(s, Math.max(min, Math.round(max * Math.max(0, Math.min(100, b.n("percento", 50))) / 100f)), 0);
                break;
            }
            case "VOLUME_PASSO":
                audio.adjustStreamVolume(canale(b.s("canale")), "su".equals(b.s("verso")) ? AudioManager.ADJUST_RAISE : AudioManager.ADJUST_LOWER, 0);
                break;
            case "SUONERIA":
                esigi(nm.isNotificationPolicyAccessGranted(), "Non disturbare");
                audio.setRingerMode("silenzioso".equals(b.s("modo")) ? AudioManager.RINGER_MODE_SILENT
                        : "vibrazione".equals(b.s("modo")) ? AudioManager.RINGER_MODE_VIBRATE : AudioManager.RINGER_MODE_NORMAL);
                break;
            case "DND":
                esigi(nm.isNotificationPolicyAccessGranted(), "Non disturbare");
                nm.setInterruptionFilter("acceso".equals(b.s("stato")) ? NotificationManager.INTERRUPTION_FILTER_PRIORITY
                        : NotificationManager.INTERRUPTION_FILTER_ALL);
                break;
            case "MUSICA":
                // le automazioni fatte prima non hanno la scelta: valgono «solo app di musica»
                if (!"anche video e siti".equals(b.s("dove")) && !"non riprendere più".equals(b.s("comando"))) { soloMusica(b.s("comando")); break; }
                switch (b.s("comando")) {
                    case "pausa":
                        if (audio.isMusicActive()) Motore.pausataDaNoi = true;
                        tasto(KeyEvent.KEYCODE_MEDIA_PAUSE); break;
                    case "riprendi": Motore.pausataDaNoi = false; tasto(KeyEvent.KEYCODE_MEDIA_PLAY); break;
                    case "play/pausa": tasto(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE); break;
                    case "avanti": tasto(KeyEvent.KEYCODE_MEDIA_NEXT); break;
                    case "indietro": tasto(KeyEvent.KEYCODE_MEDIA_PREVIOUS); break;
                    default: Motore.pausataDaNoi = false; Motore.pausate.clear();
                }
                break;
            case "APRI_APP": {
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                Intent i = c.getPackageManager().getLaunchIntentForPackage(b.s("app"));
                if (i == null) throw new Exception("app non scelta o non installata");
                c.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                break;
            }
            case "APRI_SITO": {
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                Uri u = Uri.parse(b.s("url").trim());
                if (!"https".equals(u.getScheme()) || u.getHost() == null || u.getHost().isEmpty()) throw new Exception("serve un indirizzo https");
                c.startActivity(new Intent(Intent.ACTION_VIEW, u).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                break;
            }
            case "DNS": {
                boolean acceso = "accendi".equals(b.s("stato")) || "inverti".equals(b.s("stato")) && !DnsVpn.acceso();
                Intent i = new Intent(c, DnsVpn.class).putExtra("server", b.s("server").trim());
                if (acceso) {
                    esigi(VpnService.prepare(c) == null, "VPN locale");
                    if (!Dns.nomeValido(b.s("server").trim())) throw new Exception("indirizzo DNS non valido");
                    c.startForegroundService(i);
                } else if (DnsVpn.acceso()) c.startService(i.setAction(DnsVpn.SPEGNI));
                break;
            }
            case "NOTIFICA_MIA":
                nm.notify((int) (System.nanoTime() & 0x7fffffff), new Notification.Builder(c, App.CANALE_AVVISI)
                        .setSmallIcon(R.drawable.ic_tasto).setContentTitle(riempi(b.s("titolo"), e)).setContentText(riempi(b.s("testo"), e))
                        .setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).build());
                break;
            case "MESSAGGIO":
                {
                String t = riempi(b.s("testo"), e);
                new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(c, t, Toast.LENGTH_SHORT).show());
            }
                break;
            case "PARLA": parla(riempi(b.s("testo"), e)); break;
            case "VIBRA":
                c.getSystemService(Vibrator.class).vibrate(VibrationEffect.createOneShot(Math.max(1, Math.min(5000, b.n("ms", 400))), VibrationEffect.DEFAULT_AMPLITUDE));
                break;
            case "TORCIA": {
                CameraManager cm = c.getSystemService(CameraManager.class);
                boolean su = "accendi".equals(b.s("stato")) || "inverti".equals(b.s("stato")) && !torcia;
                for (String id : cm.getCameraIdList())
                    if (Boolean.TRUE.equals(cm.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) {
                        cm.setTorchMode(id, su); torcia = su; break;
                    }
                break;
            }
            case "LUMINOSITA":
                esigi(Settings.System.canWrite(c), "Modifica impostazioni");
                Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL);
                Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, Math.max(1, Math.min(255, b.n("percento", 50) * 255 / 100)));
                break;
            case "SPEGNIMENTO":
                esigi(Settings.System.canWrite(c), "Modifica impostazioni");
                Settings.System.putInt(c.getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT, Math.max(15, Math.min(1800, b.n("secondi", 60))) * 1000);
                break;
            case "SALVA_TESTO": salva(b.s("file"), e.s("testo")); break;
            case "APPUNTI": {
                String t = riempi(b.s("testo"), e);
                new Handler(Looper.getMainLooper()).post(() -> c.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Scorciatoie", t)));
                break;
            }
            case "CONDIVIDI":
                mostra(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, riempi(b.s("testo"), e)), "Condividi"));
                break;
            case "SUONO": suona(b.s("quale")); break;
            case "FERMA_SUONO": ferma(); break;
            case "ORA_VOCE": parla("Sono le " + new SimpleDateFormat("H 'e' m", Locale.ITALY).format(new Date())); break;
            case "SVEGLIA": {
                int m = Regole.minutiDi(b.s("ora"));
                if (m < 0) throw new Exception("orario non valido");
                mostra(new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, m / 60).putExtra(AlarmClock.EXTRA_MINUTES, m % 60)
                        .putExtra(AlarmClock.EXTRA_MESSAGE, b.s("nome")).putExtra(AlarmClock.EXTRA_SKIP_UI, true));
                break;
            }
            case "TIMER":
                mostra(new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, Math.max(1, Math.min(1440, b.n("minuti", 10))) * 60)
                        .putExtra(AlarmClock.EXTRA_MESSAGE, b.s("nome")).putExtra(AlarmClock.EXTRA_SKIP_UI, true));
                break;
            case "HOME": mostra(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)); break;
            case "PANNELLO": mostra(new Intent(pannello(b.s("quale")))); break;
            case "CHIAMA": mostra(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", numeroTelefono(b.s("numero")), null))); break;
            case "SMS_PRONTO":
                mostra(new Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", numeroTelefono(b.s("numero")), null)).putExtra("sms_body", riempi(b.s("testo"), e)));
                break;
            case "NAVIGA":
                if (b.s("posto").isEmpty()) throw new Exception("scrivi il posto");
                mostra(new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(b.s("posto")))));
                break;
            case "ROTAZIONE": {
                esigi(Settings.System.canWrite(c), "Modifica impostazioni");
                boolean ora = Settings.System.getInt(c.getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, 0) == 1;
                boolean su = "accendi".equals(b.s("stato")) || "inverti".equals(b.s("stato")) && !ora;
                Settings.System.putInt(c.getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, su ? 1 : 0);
                break;
            }
            case "CANCELLA_NOTIFICHE":
                if (b.s("app").isEmpty()) throw new Exception("scegli l'app");
                esigi(Notifiche.togli(b.s("app")), "Accesso alle notifiche");
                break;
            case "AUTOMAZIONE": {
                Automazione a = App.trova(c, b.s("quale"), b.s("quale_nome"));
                if (a == null) throw new Exception("automazione non trovata");
                a.attiva = "accendi".equals(b.s("stato")) || "inverti".equals(b.s("stato")) && !a.attiva;
                App.salva(c, a);
                Motore.programma(c);
                Tasti.aggiorna(c);
                Motore.avvia(c, null);
                break;
            }
            case "ESEGUI_ALTRA":
                Motore.avvia(c, new Intent(c, Motore.class).setAction(Motore.ESEGUI).putExtra("id", b.s("quale"))
                        .putExtra("nome", b.s("quale_nome")).putExtra("auto", true));
                break;
            case "ATTENDI": Thread.sleep(1000L * Math.max(1, Math.min(600, b.n("secondi", 2)))); break;
            case "VAR_IMPOSTA": Variabili.scrivi(c, b.s("nome"), riempi(b.s("valore"), e)); break;
            case "VAR_SOMMA": Variabili.scrivi(c, b.s("nome"), Regole.somma(Variabili.leggi(c, b.s("nome").trim()), riempi(b.s("quanto"), e))); break;
            case "VAR_INVERTI": Variabili.scrivi(c, b.s("nome"), "vero".equalsIgnoreCase(Variabili.leggi(c, b.s("nome").trim())) ? "falso" : "vero"); break;
            case "TASTO_SISTEMA": esigi(Accesso.premi(b.s("quale")), "Accessibilità"); break;
            case "ACCENDI_SCHERMO": {
                @SuppressWarnings("deprecation")
                PowerManager.WakeLock w = c.getSystemService(PowerManager.class)
                        .newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP, "scorciatoie:schermo");
                w.acquire(3000);
                break;
            }
            case "VOLUME_MUTO":
                audio.adjustStreamVolume(canale(b.s("canale")), "attiva".equals(b.s("stato")) ? AudioManager.ADJUST_MUTE
                        : "togli".equals(b.s("stato")) ? AudioManager.ADJUST_UNMUTE : AudioManager.ADJUST_TOGGLE_MUTE, 0);
                break;
            case "SCRIVI_FILE": salva(b.s("file"), riempi(b.s("testo"), e)); break;
            case "WEB": {
                String risposta = Web.chiama(riempi(b.s("url"), e), "invia".equals(b.s("metodo")), riempi(b.s("corpo"), e));
                if (!b.s("nome").trim().isEmpty()) Variabili.scrivi(c, b.s("nome"), risposta);
                break;
            }
            case "SMS_INVIA": {
                esigi(c.checkSelfPermission(android.Manifest.permission.SEND_SMS) == 0, "SMS");
                String numero = numeroTelefono(b.s("numero")), t = riempi(b.s("testo"), e);
                if (t.isEmpty()) throw new Exception("scrivi il testo");
                if (!frenoSms()) throw new Exception("troppi SMS: al massimo 5 in un'ora");
                android.telephony.SmsManager sm = Build.VERSION.SDK_INT >= 31 ? c.getSystemService(android.telephony.SmsManager.class)
                        : android.telephony.SmsManager.getDefault();
                sm.sendMultipartTextMessage(numero, null, sm.divideMessage(t.length() > 450 ? t.substring(0, 450) : t), null, null);
                break;
            }
            case "RISPONDI": case "RIAGGANCIA": {
                esigi(c.checkSelfPermission(android.Manifest.permission.ANSWER_PHONE_CALLS) == 0, "Telefono");
                android.telecom.TelecomManager tm = c.getSystemService(android.telecom.TelecomManager.class);
                if (b.tipo.equals("RISPONDI")) tm.acceptRingingCall(); else tm.endCall();
                break;
            }
            case "TOCCA_TESTO": Accesso.toccaTesto(riempi(b.s("testo"), e)); break;
            case "TOCCA_PUNTO": Accesso.toccaPunto(b.n("x", 50), b.n("y", 50)); break;
            case "SCORRI": Accesso.scorri(b.s("verso")); break;
            case "SCRIVI_CAMPO": Accesso.scrivi(riempi(b.s("testo"), e)); break;
            case "APRI_FOTOCAMERA": mostra(new Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)); break;
            case "AI_CHIEDI": {
                if (b.s("nome").trim().isEmpty()) throw new Exception("scegli la variabile per la risposta");
                Variabili.scrivi(c, b.s("nome"), Ai.chiedi(c, b.s("servizio"), riempi(b.s("testo"), e)));
                break;
            }
            case "FOTO": case "REGISTRA": {
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                String problema = Scatto.fai(c, b.tipo.equals("REGISTRA") ? "audio" : "foto", "davanti".equals(b.s("lato")), b.n("secondi", 30));
                if (problema != null) throw new Exception(problema);
                break;
            }
            case "TESTO_MODIFICA": Variabili.scrivi(c, b.s("nome"), Testi.modifica(b.s("cosa"), riempi(b.s("testo"), e), b.s("con"), b.s("al"))); break;
            case "ELENCO": {
                String cosa = b.s("cosa"), da = b.s("da").trim();
                String r = Testi.elenco(cosa, Variabili.leggi(c, da), riempi(b.s("valore"), e), new java.util.Random().nextInt());
                // aggiungi e togli cambiano l'elenco stesso, se non scegli un'altra variabile
                String in = b.s("nome").trim().isEmpty() && (cosa.equals("aggiungi") || cosa.equals("togli")) ? da : b.s("nome");
                Variabili.scrivi(c, in, r);
                break;
            }
            case "VAR_CALCOLA": Variabili.scrivi(c, b.s("nome"), Testi.calcola(riempi(b.s("a"), e), b.s("op"), riempi(b.s("b"), e))); break;
            case "CASUALE": {
                int min = b.n("min", 1), max = Math.max(min, b.n("max", 6));
                Variabili.scrivi(c, b.s("nome"), String.valueOf(min + new java.util.Random().nextInt(max - min + 1)));
                break;
            }
            case "VAR_TOGLI": Variabili.togli(c, b.s("nome").trim()); break;
            case "JSON_LEGGI": Variabili.scrivi(c, b.s("nome"), json(Variabili.leggi(c, b.s("da").trim()), b.s("percorso"))); break;
            case "FINESTRA": {
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                Domanda.chiedi(c, riempi(b.s("testo"), e), new String[]{"Ok"}, "");
                break;
            }
            case "TESTO_FLUTTUANTE": {
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                fluttua(riempi(b.s("testo"), e), Math.max(1, Math.min(600, b.n("secondi", 10))));
                break;
            }
            case "IMPRONTA": {
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                // senza impronta riconosciuta l'automazione si ferma qui
                if (Domanda.chiedi(c, riempi(b.s("testo"), e), null, "impronta") == null) throw new InterruptedException();
                break;
            }
            case "A_VOCE": {
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                String r = Domanda.chiedi(c, "", null, "voce");
                if (r == null) throw new InterruptedException();
                Variabili.scrivi(c, b.s("nome"), r);
                break;
            }
            case "WHATSAPP": {
                String numero = Testi.internazionale(b.s("numero")), t = riempi(b.s("testo"), e);
                if (t.isEmpty()) throw new Exception("scrivi il testo");
                boolean solo = "invia da solo".equals(b.s("invio"));
                if (solo && !frenoSms()) throw new Exception("troppi messaggi: al massimo 5 in un'ora");
                mostra(new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/" + numero + "?text=" + Uri.encode(t))).setPackage("com.whatsapp"));
                if (solo) Accesso.inviaWhatsapp();
                break;
            }
            case "EMAIL_PRONTA": mostra(new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Uri.encode(b.s("a").trim(), "@,.")
                    + "?subject=" + Uri.encode(riempi(b.s("oggetto"), e)) + "&body=" + Uri.encode(riempi(b.s("testo"), e))))); break;
            case "CHIAMA_SUBITO": {
                esigi(c.checkSelfPermission(android.Manifest.permission.CALL_PHONE) == 0, "Telefono");
                String numero = numeroTelefono(b.s("numero"));
                // i codici con * e # cambiano impostazioni della linea: non partono da soli
                if (numero.contains("*") || numero.contains("#")) throw new Exception("i codici con * o # componili tu");
                if (!frenoChiamate()) throw new Exception("troppe chiamate: al massimo 5 in un'ora");
                mostra(new Intent(Intent.ACTION_CALL, Uri.fromParts("tel", numero, null)));
                break;
            }
            case "REGISTRO_CHIAMATE": mostra(new Intent(Intent.ACTION_VIEW).setType(android.provider.CallLog.Calls.CONTENT_TYPE)); break;
            case "POPUP_VOLUME": c.getSystemService(AudioManager.class).adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_SAME, AudioManager.FLAG_SHOW_UI); break;
            case "TIENI_ACCESO": tieniAcceso("acceso".equals(b.s("stato")) ? Math.max(1, Math.min(240, b.n("minuti", 30))) : 0); break;
            case "SFONDO": sfondo(b.s("foto"), b.s("dove")); break;
            case "CRONOMETRO": {
                android.content.SharedPreferences p = c.getSharedPreferences("cronometri", Context.MODE_PRIVATE);
                String k = b.s("crono").trim(), cosa = b.s("cosa");
                long ora = android.os.SystemClock.elapsedRealtime(), da = p.getLong(k, -1);
                if (cosa.equals("avvia")) { p.edit().putLong(k, ora).apply(); break; }
                if (cosa.equals("azzera")) { p.edit().remove(k).apply(); break; }
                if (da < 0 || da > ora) throw new Exception("il cronometro non è partito");
                if (!b.s("nome").trim().isEmpty()) Variabili.scrivi(c, b.s("nome"), String.valueOf((ora - da) / 1000));
                if (cosa.equals("ferma")) p.edit().remove(k).apply();
                break;
            }
            case "SCHEDA": {
                String nome = b.s("scheda").trim(), cosa = b.s("stato");
                Schede.Scheda scelta = null;
                for (Schede.Scheda s : Schede.raggruppa(App.tutte(c))) if (s.titolo.equalsIgnoreCase(nome)) scelta = s;
                if (scelta == null) throw new Exception("non c'è la scheda «" + nome + "»");
                boolean tutte = true;
                for (Automazione a : scelta.casi) tutte &= a.attiva;
                boolean accendi = cosa.equals("accendi") || cosa.equals("inverti") && !tutte;
                for (Automazione a : scelta.casi) { a.attiva = accendi; App.salva(c, a); }
                Motore.programma(c);
                Tasti.aggiorna(c);
                Motore.avvia(c, null);
                break;
            }
            case "SINCRONIA": {
                boolean ora = android.content.ContentResolver.getMasterSyncAutomatically();
                android.content.ContentResolver.setMasterSyncAutomatically("accendi".equals(b.s("stato")) || "inverti".equals(b.s("stato")) && !ora);
                break;
            }
            case "NOTIFICA_APRI": Notifiche.apri(b.s("app")); break;
            case "NOTIFICA_PREMI": Notifiche.premi(b.s("app"), b.s("pulsante")); break;
            case "NOTIFICA_RISPONDI": {
                String t = riempi(b.s("testo"), e);
                if (t.isEmpty()) throw new Exception("scrivi la risposta");
                if (!frenoSms()) throw new Exception("troppi messaggi: al massimo 5 in un'ora");
                Notifiche.rispondi(c, b.s("app"), t);
                break;
            }
            case "ULTIMA_FOTO": {
                Uri foto = null;
                try (android.database.Cursor q = c.getContentResolver().query(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                        new String[]{android.provider.MediaStore.Images.Media._ID}, null, null, android.provider.MediaStore.Images.Media.DATE_ADDED + " DESC")) {
                    if (q != null && q.moveToFirst()) foto = android.content.ContentUris.withAppendedId(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, q.getLong(0));
                } catch (SecurityException x) { throw new Exception("manca il permesso: foto"); }
                if (foto == null) throw new Exception("non trovo foto");
                if ("condividila".equals(b.s("cosa"))) mostra(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("image/*")
                        .putExtra(Intent.EXTRA_STREAM, foto).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null));
                else mostra(new Intent(Intent.ACTION_VIEW).setDataAndType(foto, "image/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                break;
            }
            case "VIDEO": {
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                String problema = Scatto.fai(c, "video", "davanti".equals(b.s("lato")), b.n("secondi", 15));
                if (problema != null) throw new Exception(problema);
                break;
            }
            case "METEO": Variabili.scrivi(c, b.s("nome"), Meteo.chiedi(b.s("zona"), b.s("cosa"))); break;
            case "CRIPTA": {
                String t = riempi(b.s("testo"), e);
                String r = "cifra".equals(b.s("cosa")) ? Cripta.cifra(t, b.s("password")) : Cripta.decifra(t, b.s("password"));
                if (r.length() > 500) throw new Exception("testo troppo lungo per una variabile");
                Variabili.scrivi(c, b.s("nome"), r);
                break;
            }
            case "QR_CREA": {
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                String t = riempi(b.s("testo"), e);
                salvaEMostraQr(t);
                break;
            }
            case "QR_LEGGI": {
                if ("scatta una foto ora".equals(b.s("da"))) {
                    esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                    String problema = Scatto.fai(c, "foto", false, 30);
                    if (problema != null) throw new Exception(problema);
                }
                String letto = leggiQr(ultimaFoto());
                if (letto == null) throw new Exception("nella foto non vedo codici");
                Variabili.scrivi(c, b.s("nome"), letto);
                break;
            }
            case "OCR_LEGGI": {
                if ("scatta una foto ora".equals(b.s("da"))) {
                    esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                    String problema = Scatto.fai(c, "foto", false, 30);
                    if (problema != null) throw new Exception(problema);
                }
                String letto = Tess.leggi(c, immagine(ultimaFoto(), 2400), "inglese".equals(b.s("lingua")) ? "eng" : "ita");
                if (letto.isEmpty()) throw new Exception("nell'immagine non vedo testo");
                Variabili.scrivi(c, b.s("nome"), letto.length() > 500 ? letto.substring(0, 500) : letto);
                break;
            }
            case "INTERRUTTORE_SHIZUKU":
                Shz.esegui(c, Comandi.interruttore(b.s("cosa"), "acceso".equals(b.s("stato"))), new String[0]);
                break;
            case "CHIUDI_APP": {
                String app = b.s("app");
                if (!app.matches("[A-Za-z0-9_.]+")) throw new Exception("scegli l'app");
                if (app.equals(c.getPackageName()) || app.equals("moe.shizuku.privileged.api")) throw new Exception("questa app non si chiude così");
                Shz.esegui(c, "am force-stop " + app, new String[0]);
                break;
            }
            case "SHELL": {
                if (b.s("comando").trim().isEmpty()) throw new Exception("scrivi il comando");
                // niente riempi() qui: i testi da fuori arrivano solo come variabili, vedi Comandi.ambiente
                String r = Shz.esegui(c, b.s("comando"), Comandi.ambiente(e.s("testo"), Variabili.tutte(c)));
                if (!b.s("nome").trim().isEmpty()) Variabili.scrivi(c, b.s("nome"), r.length() > 500 ? r.substring(0, 500) : r);
                break;
            }
            case "CONTATTO": {
                esigi(c.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) == 0, "Contatti");
                Variabili.scrivi(c, b.s("nome"), contatto(b.s("cosa").startsWith("il numero"), riempi(b.s("chi"), e).trim()));
                break;
            }
            case "VIVAVOCE": {
                int modo = c.getSystemService(AudioManager.class).getMode();
                if (modo != AudioManager.MODE_IN_CALL && modo != AudioManager.MODE_IN_COMMUNICATION) throw new Exception("non sei in chiamata");
                Accesso.toccaTesto("Vivavoce");
                break;
            }
            case "MICROFONO": {
                AudioManager a = c.getSystemService(AudioManager.class);
                boolean muto = "muto".equals(b.s("stato")) || "inverti".equals(b.s("stato")) && !a.isMicrophoneMute();
                a.setMicrophoneMute(muto);
                if (a.isMicrophoneMute() != muto) throw new Exception("il telefono non lo permette");
                break;
            }
            case "JAVASCRIPT": {
                String r = Js.esegui(c, b.s("codice"), e.s("testo"), Variabili.tutte(c));
                if (!b.s("nome").trim().isEmpty()) Variabili.scrivi(c, b.s("nome"), r.length() > 500 ? r.substring(0, 500) : r);
                break;
            }
            case "INTENT_INVIA": comando(b, e); break;
            case "SCEGLI_MACRO": {
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                String[] nomi = java.util.Arrays.stream(b.s("nomi").split(";")).map(String::trim).filter(x -> !x.isEmpty()).limit(20).toArray(String[]::new);
                if (nomi.length == 0) throw new Exception("scrivi i nomi delle automazioni");
                String scelta = Domanda.chiedi(c, b.s("titolo"), nomi, "");
                if (scelta != null) Motore.avvia(c, new Intent(c, Motore.class).setAction(Motore.ESEGUI).putExtra("nome", scelta).putExtra("auto", true));
                break;
            }
            case "CHIEDI_CONFERMA": {
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                if (Domanda.chiedi(c, riempi(b.s("testo"), e), new String[]{"Sì"}, "") == null) throw new InterruptedException();
                break;
            }
            case "CHIEDI_TESTO": case "CHIEDI_SCELTA": {
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                String[] scelte = null;
                if (b.tipo.equals("CHIEDI_SCELTA")) scelte = java.util.Arrays.stream(b.s("scelte").split(";")).map(String::trim)
                        .filter(x -> !x.isEmpty()).limit(20).toArray(String[]::new);
                if (scelte != null && scelte.length == 0) throw new Exception("scrivi le scelte");
                String r = Domanda.chiedi(c, riempi(b.s("testo"), e), scelte, "");
                if (r == null) throw new InterruptedException();   // annullato: l'automazione si ferma
                Variabili.scrivi(c, b.s("nome"), r);
                break;
            }
            case "POSIZIONE_VAR": Variabili.scrivi(c, b.s("nome"), Posto.adesso(c)); break;
            case "FILE_LEGGI": Variabili.scrivi(c, b.s("nome"), leggiFile(scelto(b.s("file"), "il file"))); break;
            case "FILE_APRI": {
                Uri u = scelto(b.s("file"), "il file");
                mostra(new Intent(Intent.ACTION_VIEW).setDataAndType(u, c.getContentResolver().getType(u)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                break;
            }
            case "FILE_COPIA": copiaFile(scelto(b.s("file"), "il file"), scelto(b.s("cartella"), "la cartella"), b.s("file_nome"), false); break;
            case "FILE_SPOSTA": copiaFile(scelto(b.s("file"), "il file"), scelto(b.s("cartella"), "la cartella"), b.s("file_nome"), true); break;
            case "FILE_NUOVO_METTI": {
                if (!"FILE_NUOVO".equals(e.tipo)) throw new Exception("funziona solo dopo «File nuovo in una cartella»");
                Uri cartella = scelto(b.s("cartella"), "la cartella");
                // nella stessa cartella partirebbe di nuovo, all'infinito
                if (cartella.toString().equals(e.s("cartella"))) throw new Exception("scegli una cartella diversa da quella controllata");
                copiaFile(Uri.parse(e.s("documento")), cartella, e.s("testo"), "spostalo".equals(b.s("cosa")));
                break;
            }
            case "TRASCRIVI": {
                Uri voce;
                if (b.s("da").startsWith("l'ultima")) voce = ultimaRegistrazione();
                else if (b.s("da").equals("il file scelto")) voce = scelto(b.s("file"), "il file");
                else {
                    if (!FileRicevuto.copiato(c).exists()) throw new Exception("prima condividi un audio con Scorciatoie");
                    voce = Uri.fromFile(FileRicevuto.copiato(c));
                }
                String lingua = "inglese".equals(b.s("lingua")) ? "en" : b.s("lingua").startsWith("riconosci") ? "auto" : "it";
                String testo = Trascrivi.esegui(c, voce, Lingue.di(b.s("modello")), lingua, "tradotto in inglese".equals(b.s("uscita")));
                if (testo.isEmpty()) throw new Exception("non ho sentito parole");
                Variabili.scrivi(c, b.s("nome").trim().isEmpty() ? "trascrizione" : b.s("nome"), testo);   // la variabile tiene l'inizio
                if (b.s("anche").startsWith("copialo"))
                    new Handler(Looper.getMainLooper()).post(() -> c.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Trascrizione", testo)));
                else if (b.s("anche").startsWith("salvalo")) salva("trascrizione.txt", testo);
                break;
            }
            case "APP_ATTIVA": Shz.esegui(c, Comandi.app(b.s("app"), "riattiva".equals(b.s("stato")), c.getPackageName()), new String[0]); break;
            case "RIAVVIA": Shz.esegui(c, "spegni".equals(b.s("cosa")) ? "svc power shutdown" : "svc power reboot", new String[0]); break;
            case "DENSITA": Shz.esegui(c, Comandi.densita(b.s("cosa"), b.n("dpi", 420)), new String[0]); break;
            case "CARATTERE": Shz.esegui(c, Comandi.carattere(b.s("quanto")), new String[0]); break;
            case "PING": {
                String host = riempi(b.s("host"), e).trim();
                if (!host.matches("[A-Za-z0-9][A-Za-z0-9.-]{0,252}")) throw new Exception("indirizzo non valido");
                Process p = new ProcessBuilder("/system/bin/ping", "-c", "1", "-W", "3", host).redirectErrorStream(true)
                        .redirectOutput(new java.io.File("/dev/null")).start();
                boolean si = p.waitFor(8, java.util.concurrent.TimeUnit.SECONDS) && p.exitValue() == 0;
                p.destroy();
                Variabili.scrivi(c, b.s("nome").trim().isEmpty() ? "risponde" : b.s("nome"), si ? "sì" : "no");
                break;
            }
            case "UDP": {
                byte[] dati = riempi(b.s("testo"), e).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if (b.s("host").trim().isEmpty() || dati.length == 0 || dati.length > 1400) throw new Exception("servono indirizzo e testo (breve)");
                try (java.net.DatagramSocket s = new java.net.DatagramSocket()) {
                    s.setBroadcast(true);
                    s.send(new java.net.DatagramPacket(dati, dati.length, java.net.InetAddress.getByName(b.s("host").trim()), Math.max(1, Math.min(65535, b.n("porta", 9000)))));
                }
                break;
            }
            case "ESPORTA_DIARIO": salva("Diario Scorciatoie", String.join("\n", App.diario())); break;
            case "NOTIFICA_PULSANTI": {
                int nid = (int) (System.nanoTime() & 0x7fffffff);
                boolean alto = b.s("come").startsWith("scende");
                if (alto) nm.createNotificationChannel(new android.app.NotificationChannel("alto", "Avvisi che scendono dall'alto", NotificationManager.IMPORTANCE_HIGH));
                Notification.Builder n = new Notification.Builder(c, alto ? "alto" : App.CANALE_AVVISI).setSmallIcon(R.drawable.ic_tasto)
                        .setContentTitle(riempi(b.s("titolo"), e)).setContentText(riempi(b.s("testo"), e)).setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true);
                for (int k = 1; k <= 3; k++) {
                    String scritta = b.s("p" + k).trim();
                    if (scritta.isEmpty()) continue;
                    Intent x = new Intent(c, Motore.class).setAction(Motore.EVENTO).setData(Uri.parse("pulsante://" + nid + "/" + k))
                            .putExtra("tipo", "NOTIFICA_PULSANTE").putExtra("d_testo", scritta).putExtra("notifica", nid);
                    n.addAction(new Notification.Action.Builder(null, scritta,
                            android.app.PendingIntent.getForegroundService(c, 0, x, android.app.PendingIntent.FLAG_IMMUTABLE)).build());
                }
                nm.notify(nid, n.build());
                break;
            }
            case "LUCE_BORDO":
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                Schermi.bordo(c, b.s("colore"), Math.max(1, Math.min(60, b.n("secondi", 5))));
                break;
            case "OSCURA":
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                Schermi.oscura(c, "togli".equals(b.s("cosa")) ? 0 : Math.max(10, b.n("percento", 50)));
                break;
            case "BLOCCA_TOCCHI":
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                Schermi.blocca(c, Math.max(5, Math.min(600, b.n("secondi", 30))));
                break;
            case "ROTAZIONE_BLOCCA": {
                esigi(Settings.System.canWrite(c), "Modifica impostazioni");
                boolean libera = "libera".equals(b.s("verso"));
                if (!libera) Settings.System.putInt(c.getContentResolver(), Settings.System.USER_ROTATION, "orizzontale".equals(b.s("verso")) ? 1 : 0);
                Settings.System.putInt(c.getContentResolver(), Settings.System.ACCELEROMETER_ROTATION, libera ? 1 : 0);
                break;
            }
            case "SUONERIA_IMPOSTA": {
                esigi(Settings.System.canWrite(c), "Modifica impostazioni");
                int tipo = "notifiche".equals(b.s("tipo")) ? android.media.RingtoneManager.TYPE_NOTIFICATION
                        : "sveglia".equals(b.s("tipo")) ? android.media.RingtoneManager.TYPE_ALARM : android.media.RingtoneManager.TYPE_RINGTONE;
                Uri suono = Uri.parse(b.s("suono"));
                if (!"content".equals(suono.getScheme())) throw new Exception("scegli il suono");
                android.media.RingtoneManager.setActualDefaultRingtoneUri(c, tipo, suono);
                break;
            }
            case "NOTIFICHE_POSTICIPA": Notifiche.posticipa(b.s("app"), Math.max(1, Math.min(1440, b.n("minuti", 30)))); break;
            case "ASSISTENTE_VOCALE": mostra(new Intent(Intent.ACTION_VOICE_COMMAND)); break;
            case "SCANSIONE_WIFI": {
                esigi(c.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) == 0, "Posizione");
                java.util.TreeSet<String> reti = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                for (android.net.wifi.ScanResult x : c.getSystemService(android.net.wifi.WifiManager.class).getScanResults())
                    if (x.SSID != null && !x.SSID.isEmpty()) reti.add(x.SSID);
                Variabili.scrivi(c, b.s("nome").trim().isEmpty() ? "reti" : b.s("nome"), reti.isEmpty() ? "nessuna" : String.join(", ", reti));
                break;
            }
            case "IMPOSTAZIONE": Shz.esegui(c, Comandi.impostazione(b.s("tabella"), b.s("nome").trim(), riempi(b.s("valore"), e).trim()), new String[0]); break;
            case "MODO_AUTO": Shz.esegui(c, "cmd uimode car " + ("spegni".equals(b.s("stato")) ? "no" : "yes"), new String[0]); break;
            case "CANCELLA_AUTOMAZIONE": {
                Automazione x = App.trova(c, b.s("quale"), b.s("quale_nome"));
                if (x == null) throw new Exception("scegli l'automazione");
                conferma("Cancello l'automazione «" + x.nome + "»? Non si può annullare.");
                App.togli(c, x.id);
                break;
            }
            case "CANCELLA_DATI_APP": {
                String comando = Comandi.cancellaDati(b.s("app"), c.getPackageName());
                conferma("Cancello TUTTI i dati dell'app «" + b.s("app_nome") + "»? Non si può annullare.");
                Shz.esegui(c, comando, new String[0]);
                break;
            }
            case "CANCELLA_CHIAMATE": {
                esigi(c.checkSelfPermission(android.Manifest.permission.WRITE_CALL_LOG) == 0, "Registro chiamate");
                String dove = null;
                String[] con = null;
                if ("le perse".equals(b.s("cosa"))) dove = android.provider.CallLog.Calls.TYPE + "=" + android.provider.CallLog.Calls.MISSED_TYPE;
                else if ("di un numero".equals(b.s("cosa"))) {
                    dove = android.provider.CallLog.Calls.NUMBER + "=?";
                    con = new String[]{numeroTelefono(b.s("numero"))};
                } else if (!"tutto".equals(b.s("cosa"))) throw new Exception("scegli cosa cancellare");
                conferma("Cancello dal registro chiamate: " + b.s("cosa") + (con == null ? "" : " " + con[0]) + "? Non si può annullare.");
                c.getContentResolver().delete(android.provider.CallLog.Calls.CONTENT_URI, dove, con);
                break;
            }
            case "TASTIERA_SCEGLI": Shz.esegui(c, Comandi.tastiera(b.s("tastiera")), new String[0]); break;
            case "ASSISTENTE_SCEGLI": {
                Comandi.app(b.s("app"), true, c.getPackageName());
                Shz.esegui(c, "cmd role add-role-holder android.app.role.ASSISTANT " + b.s("app"), new String[0]);
                break;
            }
            case "DEMO": Shz.esegui(c, "spegni".equals(b.s("stato")) ? "am broadcast -a com.android.systemui.demo -e command exit"
                    : "settings put global sysui_demo_allowed 1; am broadcast -a com.android.systemui.demo -e command clock -e hhmm 1200", new String[0]); break;
            case "ANIMAZIONI": {
                String v = "spente".equals(b.s("quanto")) ? "0" : "veloci".equals(b.s("quanto")) ? "0.5" : "1";
                Shz.esegui(c, "settings put global window_animation_scale " + v + "; settings put global transition_animation_scale " + v
                        + "; settings put global animator_duration_scale " + v, new String[0]);
                break;
            }
            case "COLORE_PUNTO": {
                android.graphics.Bitmap f = Accesso.scatta();
                int px = f.getPixel(Math.min(f.getWidth() - 1, b.n("x", 50) * f.getWidth() / 100), Math.min(f.getHeight() - 1, b.n("y", 50) * f.getHeight() / 100));
                Variabili.scrivi(c, b.s("nome").trim().isEmpty() ? "colore" : b.s("nome"), String.format(Locale.ROOT, "#%06X", px & 0xFFFFFF));
                break;
            }
            case "CERCA_IMMAGINE": {
                if (b.s("immagine").isEmpty()) throw new Exception("scegli l'immagine da cercare");
                android.graphics.Bitmap ritaglio = immagine(Uri.parse(b.s("immagine")), 4000);
                if (ritaglio.getWidth() * ritaglio.getHeight() > 600_000) throw new Exception("il ritaglio è troppo grande: ritaglia solo il pulsante o l'icona");
                int[] p = Strumenti.cerca(Accesso.scatta(), ritaglio);
                String nome = b.s("nome").trim().isEmpty() ? "trovata" : b.s("nome").trim();
                Variabili.scrivi(c, nome, p == null ? "no" : "sì");
                if (p != null) { Variabili.scrivi(c, nome + "_x", String.valueOf(p[0])); Variabili.scrivi(c, nome + "_y", String.valueOf(p[1])); }
                break;
            }
            case "LEGGI_SCHERMATA": {
                String letto = Tess.leggi(c, Accesso.scatta(), "inglese".equals(b.s("lingua")) ? "eng" : "ita");
                Variabili.scrivi(c, b.s("nome").trim().isEmpty() ? "schermata" : b.s("nome"), letto.length() > 500 ? letto.substring(0, 500) : letto);
                break;
            }
            case "COORDINATE_TOCCO": {
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                int[] p = Strumenti.punto(c);
                if (p == null) throw new Exception("nessun tocco");
                String nome = b.s("nome").trim().isEmpty() ? "punto" : b.s("nome").trim();
                Variabili.scrivi(c, nome + "_x", String.valueOf(p[0]));
                Variabili.scrivi(c, nome + "_y", String.valueOf(p[1]));
                break;
            }
            case "RUMORE": {
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                String problema = Scatto.fai(c, "rumore", false, 3);
                if (problema != null) throw new Exception(problema);
                Variabili.scrivi(c, b.s("nome").trim().isEmpty() ? "rumore" : b.s("nome"), String.valueOf(Scatto.rumore));
                break;
            }
            case "CONTATTA": {
                if (b.s("app").isEmpty()) throw new Exception("scegli l'app");
                mostra(new Intent(Intent.ACTION_SEND).setType("text/plain").setPackage(b.s("app")).putExtra(Intent.EXTRA_TEXT, riempi(b.s("testo"), e)));
                break;
            }
            case "GRAFICO": {
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                double[] v = Cerca.numeri(riempi(b.s("numeri"), e));
                if (v.length == 0) throw new Exception("non ci sono numeri da disegnare");
                Strumenti.grafico(c, riempi(b.s("titolo"), e), v);
                break;
            }
            case "WIDGET_TESTO": {
                Automazione x = App.trova(c, b.s("quale"), b.s("quale_nome"));
                if (x == null) throw new Exception("scegli l'automazione");
                Riquadro.scritta(c, x.id, riempi(b.s("testo"), e));
                break;
            }
            case "SMS_DATI_INVIA": {
                esigi(c.checkSelfPermission(android.Manifest.permission.SEND_SMS) == 0, "SMS");
                byte[] dati = riempi(b.s("testo"), e).getBytes(java.nio.charset.StandardCharsets.UTF_8);
                if (dati.length == 0 || dati.length > 130) throw new Exception("serve un testo breve");
                String numero = numeroTelefono(b.s("numero"));
                if (!frenoSms()) throw new Exception("troppi SMS: al massimo 5 in un'ora");
                android.telephony.SmsManager sm = Build.VERSION.SDK_INT >= 31 ? c.getSystemService(android.telephony.SmsManager.class)
                        : android.telephony.SmsManager.getDefault();
                sm.sendDataMessage(numero, null, (short) Math.max(1, Math.min(65535, b.n("porta", 6000))), dati, null, null);
                break;
            }
            case "BOLLA": {
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                Strumenti.bolla(c, b.s("nome").trim(), riempi(b.s("testo"), e));
                break;
            }
            case "BOLLA_TOGLI": Strumenti.togliBolla(c, b.s("nome").trim()); break;
            case "APPUNTI_LEGGI": {
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                String letto = Domanda.chiedi(c, "", null, "appunti");
                if (letto == null) throw new Exception("gli appunti sono vuoti");
                Variabili.scrivi(c, b.s("nome").trim().isEmpty() ? "appunti" : b.s("nome"), letto);
                break;
            }
            case "RISPOSTA_WEB": {
                Automazione x = App.trova(c, b.s("quale"), b.s("quale_nome"));
                String codice = null;
                if (x != null) for (Blocco k : x.quando) if (k.tipo.equals("WEBHOOK")) codice = k.s("codice");
                if (codice == null) throw new Exception("scegli un'automazione con il comando di rete");
                String t = riempi(b.s("testo"), e);
                c.getSharedPreferences("risposte", android.content.Context.MODE_PRIVATE).edit()
                        .putString(codice, t.length() > 4000 ? t.substring(0, 4000) : t).apply();
                break;
            }
            case "SCENA_MOSTRA": {
                esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
                if (Scene.trova(c, b.s("scena")) == null) throw new Exception("scegli la schermata");
                mostra(new Intent(c, Scena.class).putExtra("id", b.s("scena")));
                break;
            }
            case "PLUGIN": Plugin.fai(c, b.s("plugin")); break;
            case "PLUGIN_CHIEDI": Variabili.scrivi(c, b.s("nome"), Plugin.chiedi(c, b.s("plugin")) ? "sì" : "no"); break;
            case "JAVA": {
                String r = Codice.esegui(c, b.s("codice"));
                if (!b.s("nome").trim().isEmpty()) Variabili.scrivi(c, b.s("nome"), r.length() > 500 ? r.substring(0, 500) : r);
                break;
            }
            case "EMAIL_INVIA": {
                String da = c.getSharedPreferences("posta", android.content.Context.MODE_PRIVATE).getString("indirizzo", "");
                if (da.isEmpty() || !Cassaforte.ha(c, "posta")) throw new Exception("manca la posta: Impostazioni → Email automatica");
                String a = Posta.indirizzo(b.s("a"));
                if (!frenoEmail()) throw new Exception("troppe email: al massimo 10 in un'ora");
                javax.net.ssl.SSLSocket s = (javax.net.ssl.SSLSocket) javax.net.ssl.SSLSocketFactory.getDefault().createSocket();
                try {
                    s.connect(new java.net.InetSocketAddress(java.net.InetAddress.getByName("smtp.gmail.com"), 465), 15000);
                    s.setSoTimeout(20000);
                    javax.net.ssl.SSLParameters p = s.getSSLParameters();
                    p.setEndpointIdentificationAlgorithm("HTTPS");          // il certificato deve essere di smtp.gmail.com
                    s.setSSLParameters(p);
                    s.startHandshake();
                    javax.net.ssl.SSLSession sessione = s.getSession();
                    if (!javax.net.ssl.HttpsURLConnection.getDefaultHostnameVerifier().verify("smtp.gmail.com", sessione))
                        throw new Exception("il certificato della posta non torna");
                    Posta.invia(s.getInputStream(), s.getOutputStream(), da, Cassaforte.leggi(c, "posta"), a,
                            riempi(b.s("oggetto"), e), riempi(b.s("testo"), e));
                } finally { s.close(); }
                break;
            }
            case "TRADUCI": {
                String da = riempi(b.s("testo"), e).trim();
                if (da.isEmpty()) throw new Exception("non c'è niente da tradurre");
                if (da.length() > 5000) da = da.substring(0, 5000);
                String tradotto = Traduci.esegui(c, da, b.s("verso").startsWith("italiano"));
                Variabili.scrivi(c, b.s("nome").trim().isEmpty() ? "traduzione" : b.s("nome"), tradotto);
                if (b.s("anche").startsWith("copialo"))
                    new Handler(Looper.getMainLooper()).post(() -> c.getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Traduzione", tradotto)));
                else if (b.s("anche").startsWith("leggilo")) parla(tradotto);
                break;
            }
            case "SCORCIATOIA_APRI": mostra(scorciatoia(b.s("scorciatoia"))); break;
            case "HOTSPOT_SHIZUKU":
                Shz.esegui(c, Comandi.hotspot("accendi".equals(b.s("stato")), b.s("nome"), b.s("password")), new String[0]);
                break;
            case "CALENDARIO_PREPARA": {
                long inizio = System.currentTimeMillis() + b.n("ore", 1) * 3600_000L;
                mostra(new Intent(Intent.ACTION_INSERT, android.provider.CalendarContract.Events.CONTENT_URI)
                        .putExtra(android.provider.CalendarContract.Events.TITLE, riempi(b.s("titolo"), e))
                        .putExtra(android.provider.CalendarContract.EXTRA_EVENT_BEGIN_TIME, inizio)
                        .putExtra(android.provider.CalendarContract.EXTRA_EVENT_END_TIME, inizio + 3600_000L));
                break;
            }
            case "CALENDARIO_PROSSIMO": {
                esigi(c.checkSelfPermission(android.Manifest.permission.READ_CALENDAR) == 0, "Calendario");
                long ora = System.currentTimeMillis();
                String r = "Nessun impegno nei prossimi 7 giorni";
                for (Extra.Impegno i : Extra.impegni(c, ora, ora + 7 * 86400_000L)) if (i.fine > ora) {
                    r = new SimpleDateFormat("EEEE d MMMM, HH:mm", Locale.ITALY).format(new Date(i.inizio)) + " · " + i.titolo;
                    break;
                }
                Variabili.scrivi(c, b.s("nome"), r.length() > 500 ? r.substring(0, 500) : r);
                break;
            }
            case "SCHERMO_LEGGI": Variabili.scrivi(c, b.s("nome"), Accesso.leggiSchermo()); break;
            case "NOTIFICHE_ELENCO": Variabili.scrivi(c, b.s("nome"), Notifiche.elenco()); break;
            case "APP_ELENCO": {
                java.util.TreeSet<String> nomi = new java.util.TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                for (android.content.pm.ResolveInfo x : c.getPackageManager().queryIntentActivities(
                        new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0))
                    nomi.add(x.loadLabel(c.getPackageManager()).toString());
                String r = String.join(", ", nomi);
                Variabili.scrivi(c, b.s("nome"), r.length() > 500 ? r.substring(0, 500) : r);
                break;
            }
            case "REGISTRO": App.nota("✎ " + riempi(b.s("testo"), e)); break;
            default: throw new Exception("azione sconosciuta");
        }
    }

    /** La scorciatoia scelta. Niente chiamate dirette, niente Scorciatoie stessa, nessun accesso ai nostri file. */
    private Intent scorciatoia(String salvata) throws Exception {
        if (salvata.isEmpty()) throw new Exception("scegli la scorciatoia");
        Intent i = Intent.parseUri(salvata, Intent.URI_INTENT_SCHEME);
        i.setSelector(null);
        i.setFlags((i.getFlags() & ~(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION | Intent.FLAG_GRANT_PREFIX_URI_PERMISSION)) | Intent.FLAG_ACTIVITY_NEW_TASK);
        String azione = String.valueOf(i.getAction());
        if (azione.contains("CALL") || c.getPackageName().equals(i.getPackage())
                || i.getComponent() != null && c.getPackageName().equals(i.getComponent().getPackageName()))
            throw new Exception("questa scorciatoia non si può avviare");
        return i;
    }

    /** L'ultimo audio registrato da un'automazione (Android ci fa vedere solo i nostri, senza permessi). */
    private Uri ultimaRegistrazione() throws Exception {
        Uri tutti = android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        try (android.database.Cursor q = c.getContentResolver().query(tutti, new String[]{"_id"},
                "relative_path LIKE ?", new String[]{"Music/Scorciatoie%"}, "date_added DESC, _id DESC")) {
            if (q != null && q.moveToFirst()) return android.content.ContentUris.withAppendedId(tutti, q.getLong(0));
        }
        throw new Exception("non c'è ancora nessuna registrazione");
    }

    /** Le azioni che cancellano chiedono ogni volta: senza il «sì» sullo schermo non succede niente. */
    private void conferma(String domanda) throws Exception {
        esigi(Settings.canDrawOverlays(c), "Mostra sopra le altre app");
        if (Domanda.chiedi(c, domanda, new String[]{"Sì, cancella"}, "") == null) throw new InterruptedException();
    }

    private static Uri scelto(String u, String cosa) throws Exception {
        if (!u.startsWith("content://")) throw new Exception("scegli " + cosa);
        return Uri.parse(u);
    }

    /** I primi 500 caratteri di un file di testo. */
    private String leggiFile(Uri u) throws Exception {
        try (java.io.Reader in = new java.io.InputStreamReader(c.getContentResolver().openInputStream(u), StandardCharsets.UTF_8)) {
            char[] buf = new char[500];
            int n = 0, k;
            while (n < buf.length && (k = in.read(buf, n, buf.length - n)) > 0) n += k;
            return new String(buf, 0, n);
        } catch (SecurityException | java.io.FileNotFoundException x) { throw new Exception("il file non c'è più: sceglilo di nuovo"); }
    }

    /** Copia senza mai sovrascrivere: se il nome c'è già, Android ne dà uno nuovo. */
    private void copiaFile(Uri file, Uri cartella, String nome, boolean sposta) throws Exception {
        ContentResolver r = c.getContentResolver();
        try (java.io.InputStream in = r.openInputStream(file)) {
            Uri dentro = android.provider.DocumentsContract.buildDocumentUriUsingTree(cartella, android.provider.DocumentsContract.getTreeDocumentId(cartella));
            String tipo = r.getType(file);
            Uri nuovo = android.provider.DocumentsContract.createDocument(r, dentro, tipo == null ? "application/octet-stream" : tipo,
                    nome.isEmpty() ? "copia" : nome);
            if (nuovo == null) throw new Exception("in quella cartella non riesco a scrivere");
            java.security.MessageDigest letto = java.security.MessageDigest.getInstance("SHA-256");
            try (OutputStream out = r.openOutputStream(nuovo, "w")) {
                byte[] buf = new byte[65536];
                for (int n; (n = in.read(buf)) > 0; ) { out.write(buf, 0, n); letto.update(buf, 0, n); }
            }
            if (!sposta) return;
            // l'originale si toglie solo dopo aver riletto la copia e visto che è identica
            java.security.MessageDigest copia = java.security.MessageDigest.getInstance("SHA-256");
            try (java.io.InputStream c2 = r.openInputStream(nuovo)) {
                byte[] buf = new byte[65536];
                for (int n; (n = c2.read(buf)) > 0; ) copia.update(buf, 0, n);
            }
            if (!java.security.MessageDigest.isEqual(letto.digest(), copia.digest()))
                throw new Exception("la copia non è identica: l'originale resta dov'è");
            boolean tolto;
            try { tolto = android.provider.DocumentsContract.deleteDocument(r, file); }
            catch (Exception x) { tolto = false; }
            if (!tolto) throw new Exception("copiato, ma l'originale non si lascia togliere");
        } catch (SecurityException | java.io.FileNotFoundException x) { throw new Exception("file o cartella non più disponibili: sceglili di nuovo"); }
    }

    private synchronized void parla(String testo) {
        if (voce != null) { voce.speak(testo, TextToSpeech.QUEUE_ADD, null, "s"); return; }
        new Handler(Looper.getMainLooper()).post(() -> voce = new TextToSpeech(c, stato -> {
            if (stato != TextToSpeech.SUCCESS) { voce = null; App.nota("La voce del telefono non parte"); return; }
            voce.setLanguage(Locale.ITALY);
            voce.speak(testo, TextToSpeech.QUEUE_ADD, null, "s");
        }));
    }

    /** Aggiunge in fondo a un file in Download (solo file creati da quest'app). */
    private synchronized void salva(String nome, String testo) throws Exception {
        if (testo.isEmpty()) throw new Exception("non c'e' nessun testo: usa «Condividi o seleziona un testo»");
        nome = nome.replaceAll("[^\\p{L}\\p{N} _-]", "").trim();
        if (nome.isEmpty()) nome = "Testi salvati";
        String file = nome + ".txt";
        ContentResolver r = c.getContentResolver();
        Uri base = MediaStore.Downloads.EXTERNAL_CONTENT_URI, u = null;
        try (Cursor q = r.query(base, new String[]{MediaStore.MediaColumns._ID}, MediaStore.MediaColumns.DISPLAY_NAME + "=?", new String[]{file}, null)) {
            if (q != null && q.moveToFirst()) u = ContentUris.withAppendedId(base, q.getLong(0));
        }
        if (u == null) {
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, file);
            v.put(MediaStore.MediaColumns.MIME_TYPE, "text/plain");
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
            u = r.insert(base, v);
        }
        if (u == null) throw new Exception("non riesco a creare il file");
        try (OutputStream out = r.openOutputStream(u, "wa")) {
            out.write(("――― " + new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ITALY).format(new Date()) + "\n" + testo + "\n\n")
                    .getBytes(StandardCharsets.UTF_8));
        }
    }
}
