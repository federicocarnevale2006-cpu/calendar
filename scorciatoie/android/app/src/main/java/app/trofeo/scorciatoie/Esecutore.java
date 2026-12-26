package app.trofeo.scorciatoie;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.ContentResolver;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.net.VpnService;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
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
    private static volatile boolean torcia;
    Esecutore(Context c) { this.c = c.getApplicationContext(); }

    private static int canale(String s) {
        switch (s) {
            case "suoneria": return AudioManager.STREAM_RING;
            case "notifiche": return AudioManager.STREAM_NOTIFICATION;
            case "sveglia": return AudioManager.STREAM_ALARM;
            case "chiamata": return AudioManager.STREAM_VOICE_CALL;
            default: return AudioManager.STREAM_MUSIC;
        }
    }

    private void tasto(int codice) {
        AudioManager a = c.getSystemService(AudioManager.class);
        a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, codice));
        a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, codice));
    }

    private void esigi(boolean ok, String cosa) throws Exception { if (!ok) throw new Exception("manca il permesso: " + cosa); }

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
                switch (b.s("comando")) {
                    case "pausa":
                        if (audio.isMusicActive()) Motore.pausataDaNoi = true;
                        tasto(KeyEvent.KEYCODE_MEDIA_PAUSE); break;
                    case "riprendi": Motore.pausataDaNoi = false; tasto(KeyEvent.KEYCODE_MEDIA_PLAY); break;
                    case "play/pausa": tasto(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE); break;
                    case "avanti": tasto(KeyEvent.KEYCODE_MEDIA_NEXT); break;
                    case "indietro": tasto(KeyEvent.KEYCODE_MEDIA_PREVIOUS); break;
                    default: Motore.pausataDaNoi = false;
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
                        .setSmallIcon(R.drawable.ic_tasto).setContentTitle(b.s("titolo")).setContentText(b.s("testo"))
                        .setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).build());
                break;
            case "MESSAGGIO":
                new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(c, b.s("testo"), Toast.LENGTH_SHORT).show());
                break;
            case "PARLA": parla(b.s("testo")); break;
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
            case "ATTENDI": Thread.sleep(1000L * Math.max(1, Math.min(600, b.n("secondi", 2)))); break;
            default: throw new Exception("azione sconosciuta");
        }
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
