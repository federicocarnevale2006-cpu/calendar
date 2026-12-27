package app.trofeo.scorciatoie;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.EncodeHintType;
import com.google.zxing.MultiFormatReader;
import com.google.zxing.MultiFormatWriter;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;

import java.util.EnumMap;
import java.util.Map;

/** Codici QR e a barre, tutto sul telefono (libreria ZXing). Senza parti di Android: si prova sul computer. */
final class Qr {
    private Qr() { }

    /** I punti (ARGB) di un QR quadrato di lato «lato». */
    static int[] disegna(String testo, int lato) throws Exception {
        if (testo.isEmpty()) throw new Exception("scrivi il testo del QR");
        Map<EncodeHintType, Object> h = new EnumMap<>(EncodeHintType.class);
        h.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        h.put(EncodeHintType.MARGIN, 3);
        BitMatrix m = new MultiFormatWriter().encode(testo, BarcodeFormat.QR_CODE, lato, lato, h);
        int[] p = new int[lato * lato];
        for (int y = 0; y < lato; y++) for (int x = 0; x < lato; x++) p[y * lato + x] = m.get(x, y) ? 0xFF000000 : 0xFFFFFFFF;
        return p;
    }

    /** Il contenuto del primo codice trovato nell'immagine, oppure null. */
    static String leggi(int[] punti, int larghezza, int altezza) {
        Map<DecodeHintType, Object> h = new EnumMap<>(DecodeHintType.class);
        h.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        try {
            return new MultiFormatReader().decode(new BinaryBitmap(new HybridBinarizer(new RGBLuminanceSource(larghezza, altezza, punti))), h).getText();
        } catch (com.google.zxing.NotFoundException e) { return null; }
    }
}
