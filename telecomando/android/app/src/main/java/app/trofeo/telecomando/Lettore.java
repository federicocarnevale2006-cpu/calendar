package app.trofeo.telecomando;

import android.content.Context;
import android.hardware.Camera;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import java.util.function.Consumer;

/** La fotocamera dal vivo che cerca il codice QR: i fotogrammi restano in memoria, niente foto salvate. */
@SuppressWarnings("deprecation")
final class Lettore extends SurfaceView implements SurfaceHolder.Callback, Camera.PreviewCallback {
    private final Consumer<String> trovato;
    private Camera camera;
    private final QRCodeReader lettore = new QRCodeReader();

    Lettore(Context c, Consumer<String> trovato) { super(c); this.trovato = trovato; getHolder().addCallback(this); }

    @Override public void surfaceCreated(SurfaceHolder h) {
        try {
            camera = Camera.open();
            if (camera == null) return;
            Camera.Parameters p = camera.getParameters();
            if (p.getSupportedFocusModes().contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE))
                p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            camera.setParameters(p);
            camera.setDisplayOrientation(90);
            camera.setPreviewDisplay(h);
            camera.setPreviewCallback(this);
            camera.startPreview();
        } catch (Exception e) { chiudi(); }
    }

    @Override public void onPreviewFrame(byte[] dati, Camera c) {
        Camera.Size s = c.getParameters().getPreviewSize();
        try {
            String testo = lettore.decode(new BinaryBitmap(new HybridBinarizer(
                    new PlanarYUVLuminanceSource(dati, s.width, s.height, 0, 0, s.width, s.height, false)))).getText();
            trovato.accept(testo);
        } catch (Exception nienteCodice) { lettore.reset(); }
    }

    void chiudi() {
        if (camera == null) return;
        camera.setPreviewCallback(null);
        camera.release();
        camera = null;
    }

    @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int alto) { }
    @Override public void surfaceDestroyed(SurfaceHolder h) { chiudi(); }
}
