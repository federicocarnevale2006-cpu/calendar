package app.trofeo.scorciatoie;

import android.Manifest;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.graphics.ImageFormat;
import android.graphics.SurfaceTexture;
import android.hardware.camera2.CameraCaptureSession;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraDevice;
import android.hardware.camera2.CameraManager;
import android.hardware.camera2.CaptureRequest;
import android.media.Image;
import android.media.ImageReader;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.util.Size;
import android.view.Gravity;
import android.view.Surface;
import android.view.TextureView;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.text.SimpleDateFormat;
import java.util.Arrays;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.TimeUnit;

/**
 * Foto o registrazione fatta da un'automazione. Sempre con un riquadro visibile: non si può scattare né
 * registrare di nascosto. I file restano nel telefono (Immagini o Musica, cartella Scorciatoie).
 */
public final class Scatto extends Activity {
    private static final Map<String, SynchronousQueue<String>> aperti = new ConcurrentHashMap<>();
    private final Handler qui = new Handler(Looper.getMainLooper());
    private SynchronousQueue<String> esito;
    private String chiave, tipo;
    private CameraDevice camera;
    private ImageReader lettore;
    private MediaRecorder registratore;
    private ParcelFileDescriptor file;
    private Uri registrato;
    private boolean partito, finito;

    static volatile int rumore;

    /** Aspetta che sia finito. null = riuscito, altrimenti cosa è andato storto. */
    static String fai(Context c, String tipo, boolean davanti, int secondi) throws InterruptedException {
        String k = UUID.randomUUID().toString();
        SynchronousQueue<String> q = new SynchronousQueue<>();
        aperti.put(k, q);
        try {
            c.startActivity(new Intent(c, Scatto.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                    .putExtra("chiave", k).putExtra("tipo", tipo).putExtra("davanti", davanti).putExtra("secondi", secondi));
            String r = q.poll(secondi + 20L, TimeUnit.SECONDS);
            return r == null ? "non è partito (sblocca il telefono)" : r.isEmpty() ? null : r;
        } finally { aperti.remove(k); }
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        chiave = String.valueOf(getIntent().getStringExtra("chiave"));
        tipo = String.valueOf(getIntent().getStringExtra("tipo"));
        esito = aperti.get(chiave);
        if (esito == null) { finito = true; finish(); return; }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override protected void onResume() {
        super.onResume();
        if (finito || partito) return;
        // se nel frattempo l'automazione ha smesso di aspettare, non si fa niente
        if (!aperti.containsKey(chiave)) { finito = true; finish(); return; }
        partito = true;
        try { if (tipo.equals("audio")) registra(); else if (tipo.equals("rumore")) ascolta(); else fotografa(); }
        catch (Exception x) { chiudi("non riuscito"); }
    }

    private String nome(String coda) { return "Scorciatoie_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(new Date()) + coda; }

    private LinearLayout riquadro(Stile s, String titolo) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.setBackground(s.forma(0xFF1D1D25, 28));
        l.setPadding(s.dp(20), s.dp(18), s.dp(20), s.dp(18));
        l.addView(s.scritta(titolo, 18, Stile.TESTO, true));
        FrameLayout tutto = new FrameLayout(this);
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(s.dp(260), -2, Gravity.CENTER);
        tutto.addView(l, p);
        setContentView(tutto);
        return l;
    }

    private void fotografa() throws Exception {
        if (checkSelfPermission(Manifest.permission.CAMERA) != 0) { chiudi("manca il permesso: fotocamera"); return; }
        if (tipo.equals("video") && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != 0) { chiudi("manca il permesso: microfono"); return; }
        Stile s = new Stile(this);
        TextureView vista = new TextureView(this);
        LinearLayout l = riquadro(s, tipo.equals("video") ? "Sto filmando" : "Scatto una foto…");
        l.addView(vista, new LinearLayout.LayoutParams(s.dp(180), s.dp(240)));
        if (tipo.equals("video")) l.addView(s.pulsante("Ferma", true, 0, x -> chiudi("")));
        vista.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override public void onSurfaceTextureAvailable(SurfaceTexture t, int w, int h) {
                try { apri(t); } catch (Exception x) { chiudi("fotocamera non disponibile"); }
            }
            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture t, int w, int h) { }
            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture t) { return true; }
            @Override public void onSurfaceTextureUpdated(SurfaceTexture t) { }
        });
    }

    private void apri(SurfaceTexture anteprima) throws Exception {
        CameraManager m = getSystemService(CameraManager.class);
        int voluta = getIntent().getBooleanExtra("davanti", false) ? CameraCharacteristics.LENS_FACING_FRONT : CameraCharacteristics.LENS_FACING_BACK;
        String id = null;
        for (String x : m.getCameraIdList()) {
            Integer f = m.getCameraCharacteristics(x).get(CameraCharacteristics.LENS_FACING);
            if (f != null && f == voluta) { id = x; break; }
        }
        if (id == null) { chiudi("questa fotocamera non c'è"); return; }
        CameraCharacteristics k = m.getCameraCharacteristics(id);
        // la foto più grande entro 12 milioni di punti
        Size scelta = null;
        for (Size z : k.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP).getOutputSizes(ImageFormat.JPEG)) {
            long n = (long) z.getWidth() * z.getHeight();
            if (scelta == null || (n <= 12_500_000 && n > (long) scelta.getWidth() * scelta.getHeight())) scelta = z;
        }
        Integer giro = k.get(CameraCharacteristics.SENSOR_ORIENTATION);
        lettore = ImageReader.newInstance(scelta.getWidth(), scelta.getHeight(), ImageFormat.JPEG, 2);
        lettore.setOnImageAvailableListener(r -> salvaFoto(r), qui);
        boolean video = tipo.equals("video");
        if (video) preparaVideo(giro == null ? 90 : giro);
        Surface uscita = video ? registratore.getSurface() : lettore.getSurface();
        anteprima.setDefaultBufferSize(640, 480);
        Surface mostra = new Surface(anteprima);
        m.openCamera(id, new CameraDevice.StateCallback() {
            @SuppressWarnings("deprecation")
            @Override public void onOpened(CameraDevice d) {
                camera = d;
                if (finito) { d.close(); return; }
                try {
                    d.createCaptureSession(Arrays.asList(mostra, uscita), new CameraCaptureSession.StateCallback() {
                        @Override public void onConfigured(CameraCaptureSession sessione) {
                            try {
                                CaptureRequest.Builder p = d.createCaptureRequest(video ? CameraDevice.TEMPLATE_RECORD : CameraDevice.TEMPLATE_PREVIEW);
                                p.addTarget(mostra);
                                if (video) p.addTarget(uscita);
                                sessione.setRepeatingRequest(p.build(), null, qui);
                                if (video) {
                                    registratore.start();
                                    qui.postDelayed(() -> chiudi(""), Math.max(1, Math.min(300, getIntent().getIntExtra("secondi", 15))) * 1000L);
                                    return;
                                }
                                // un momento per luce e fuoco, poi lo scatto
                                qui.postDelayed(() -> {
                                    if (finito) return;
                                    try {
                                        CaptureRequest.Builder q = d.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
                                        q.addTarget(lettore.getSurface());
                                        q.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);
                                        q.set(CaptureRequest.JPEG_ORIENTATION, giro == null ? 90 : giro);
                                        sessione.capture(q.build(), null, qui);
                                    } catch (Exception x) { chiudi("scatto non riuscito"); }
                                }, 1500);
                            } catch (Exception x) { chiudi("scatto non riuscito"); }
                        }
                        @Override public void onConfigureFailed(CameraCaptureSession sessione) { chiudi("fotocamera non disponibile"); }
                    }, qui);
                } catch (Exception x) { chiudi("fotocamera non disponibile"); }
            }
            @Override public void onDisconnected(CameraDevice d) { chiudi("fotocamera occupata"); }
            @Override public void onError(CameraDevice d, int e) { chiudi("fotocamera non disponibile"); }
        }, qui);
    }

    private void salvaFoto(ImageReader r) {
        try (Image i = r.acquireLatestImage()) {
            if (i == null || finito) return;
            ByteBuffer b = i.getPlanes()[0].getBuffer();
            byte[] dati = new byte[b.remaining()];
            b.get(dati);
            ContentValues v = new ContentValues();
            v.put(MediaStore.MediaColumns.DISPLAY_NAME, nome(".jpg"));
            v.put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg");
            v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/Scorciatoie");
            Uri u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v);
            try (OutputStream o = getContentResolver().openOutputStream(u)) { o.write(dati); }
            chiudi("");
        } catch (Exception x) { chiudi("la foto non si è salvata"); }
    }

    @SuppressWarnings("deprecation")
    private void preparaVideo(int giro) throws Exception {
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, nome(".mp4"));
        v.put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Movies/Scorciatoie");
        registrato = getContentResolver().insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, v);
        file = getContentResolver().openFileDescriptor(registrato, "w");
        registratore = new MediaRecorder();
        registratore.setAudioSource(MediaRecorder.AudioSource.CAMCORDER);
        registratore.setVideoSource(MediaRecorder.VideoSource.SURFACE);
        registratore.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        registratore.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        registratore.setVideoEncoder(MediaRecorder.VideoEncoder.H264);
        registratore.setVideoSize(1280, 720);
        registratore.setVideoFrameRate(30);
        registratore.setVideoEncodingBitRate(6_000_000);
        registratore.setOrientationHint(giro);
        registratore.setOutputFile(file.getFileDescriptor());
        registratore.prepare();
    }

    private void registra() throws Exception {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != 0) { chiudi("manca il permesso: microfono"); return; }
        int secondi = Math.max(1, Math.min(600, getIntent().getIntExtra("secondi", 30)));
        Stile s = new Stile(this);
        LinearLayout l = riquadro(s, "Sto registrando");
        l.addView(s.scritta("Al massimo " + secondi + " secondi", 13, Stile.GRIGIO, false));
        l.addView(s.pulsante("Ferma", true, 0, x -> chiudi("")));
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, nome(".m4a"));
        v.put(MediaStore.MediaColumns.MIME_TYPE, "audio/mp4");
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Music/Scorciatoie");
        registrato = getContentResolver().insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, v);
        file = getContentResolver().openFileDescriptor(registrato, "w");
        registratore = new MediaRecorder();
        registratore.setAudioSource(MediaRecorder.AudioSource.MIC);
        registratore.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
        registratore.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        registratore.setAudioEncodingBitRate(96_000);
        registratore.setAudioSamplingRate(44_100);
        registratore.setOutputFile(file.getFileDescriptor());
        registratore.prepare();
        registratore.start();
        qui.postDelayed(() -> chiudi(""), secondi * 1000L);
    }

    /** Tre secondi di ascolto per sapere quanto rumore c'è. Non si salva niente. */
    private void ascolta() throws Exception {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != 0) { chiudi("manca il permesso: microfono"); return; }
        riquadro(new Stile(this), "Ascolto il rumore…");
        registratore = new MediaRecorder();
        registratore.setAudioSource(MediaRecorder.AudioSource.MIC);
        registratore.setOutputFormat(MediaRecorder.OutputFormat.AAC_ADTS);
        registratore.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
        registratore.setOutputFile(new java.io.File("/dev/null"));
        registratore.prepare();
        registratore.start();
        registratore.getMaxAmplitude();
        qui.postDelayed(() -> {
            int max = registratore.getMaxAmplitude();
            rumore = max <= 1 ? 0 : (int) Math.round(20 * Math.log10(max));
            chiudi("");
        }, 3000);
    }

    private void chiudi(String problema) {
        if (finito) return;
        finito = true;
        qui.removeCallbacksAndMessages(null);
        if (registratore != null) {
            try { registratore.stop(); } catch (RuntimeException x) { if (problema.isEmpty()) problema = "registrazione troppo breve"; }
            registratore.release();
        }
        if (camera != null) camera.close();
        if (lettore != null) lettore.close();
        try { if (file != null) file.close(); } catch (java.io.IOException ignorato) { }
        // un file a metà lo ha creato l'app un attimo fa: si toglie
        if (registrato != null && !problema.isEmpty()) getContentResolver().delete(registrato, null, null);
        if (esito != null) esito.offer(problema);
        finish();
    }

    /** Se esci dal riquadro si ferma tutto: niente registrazioni che continuano senza vederle. */
    @Override protected void onStop() {
        super.onStop();
        if (partito) chiudi(tipo.equals("foto") ? "interrotto" : "");
    }
}
