package app.trofeo.scorciatoie;

import android.content.Context;
import android.media.AudioFormat;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/** Da un file audio (anche un vocale) al testo, tutto sul telefono. Uno alla volta, a pezzi di cinque minuti. */
final class Trascrivi {
    static synchronized String esegui(Context c, Uri audio, Lingue.Modello m, String lingua, boolean inglese) throws Exception {
        if (!Lingue.presente(c, m)) throw new Exception("manca il file della lingua: apri il blocco, «Modifica», e scaricalo");
        long ctx = Whisper.apri(c.getApplicationInfo().nativeLibraryDir, Lingue.posto(c, m).getPath());
        if (ctx == 0) throw new Exception("il file della lingua non si apre");
        try {
            StringBuilder testo = new StringBuilder();
            leggi(c, audio, new Campioni(Campioni.USCITA * 300, (pcm, n) -> {
                byte[] r = Whisper.ascolta(ctx, pcm, n, lingua, inglese);
                if (r == null) throw new Exception("non riesco a trascrivere");
                testo.append(new String(r, StandardCharsets.UTF_8));
            }));
            return testo.toString().trim();
        } finally { Whisper.chiudi(ctx); }
    }

    private static void leggi(Context c, Uri audio, Campioni fuori) throws Exception {
        MediaExtractor x = new MediaExtractor();
        MediaCodec codec = null;
        try {
            x.setDataSource(c, audio, null);
            MediaFormat f = null;
            for (int i = 0; i < x.getTrackCount() && f == null; i++) {
                MediaFormat t = x.getTrackFormat(i);
                if (String.valueOf(t.getString(MediaFormat.KEY_MIME)).startsWith("audio/")) { f = t; x.selectTrack(i); }
            }
            if (f == null) throw new Exception("in questo file non c'è audio");
            codec = MediaCodec.createDecoderByType(f.getString(MediaFormat.KEY_MIME));
            codec.configure(f, null, null, 0);
            codec.start();
            int hz = f.getInteger(MediaFormat.KEY_SAMPLE_RATE), canali = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            boolean virgola = false, finito = false;
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            long fermo = System.currentTimeMillis();
            long letti = 0;
            while (true) {
                if (!finito) {
                    int i = codec.dequeueInputBuffer(10000);
                    if (i >= 0) {
                        int n = x.readSampleData(codec.getInputBuffer(i), 0);
                        if (n < 0) { codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); finito = true; }
                        else { codec.queueInputBuffer(i, 0, n, x.getSampleTime(), 0); x.advance(); }
                    }
                }
                int o = codec.dequeueOutputBuffer(info, 10000);
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat u = codec.getOutputFormat();
                    hz = u.getInteger(MediaFormat.KEY_SAMPLE_RATE);
                    canali = u.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    virgola = u.containsKey(MediaFormat.KEY_PCM_ENCODING) && u.getInteger(MediaFormat.KEY_PCM_ENCODING) == AudioFormat.ENCODING_PCM_FLOAT;
                } else if (o >= 0) {
                    fermo = System.currentTimeMillis();
                    ByteBuffer b = codec.getOutputBuffer(o).order(ByteOrder.nativeOrder());
                    b.position(info.offset).limit(info.offset + info.size);
                    int passo = (virgola ? 4 : 2) * canali;
                    while (passo > 0 && b.remaining() >= passo) {
                        float somma = 0;
                        for (int k = 0; k < canali; k++) somma += virgola ? b.getFloat() : b.getShort() / 32768f;
                        fuori.dai(somma / canali, hz);
                        if (++letti > (long) hz * 3600) throw new Exception("audio troppo lungo: al massimo un'ora");
                    }
                    codec.releaseOutputBuffer(o, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break;
                } else if (System.currentTimeMillis() - fermo > 20000) throw new Exception("questo audio non si legge");
            }
            fuori.fine();
        } finally {
            if (codec != null) codec.release();
            x.release();
        }
    }
}
