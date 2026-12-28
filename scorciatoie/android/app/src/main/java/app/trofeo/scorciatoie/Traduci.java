package app.trofeo.scorciatoie;

import android.content.Context;

import org.json.JSONObject;

import java.nio.FloatBuffer;
import java.nio.LongBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import ai.onnxruntime.OnnxTensor;
import ai.onnxruntime.OrtEnvironment;
import ai.onnxruntime.OrtSession;

/** Italiano ↔ inglese sul telefono, con i modelli OPUS-MT dell'Università di Helsinki. Una frase alla volta. */
final class Traduci {
    static synchronized String esegui(Context c, String testo, boolean versoInglese) throws Exception {
        Lingue.Modello[] f = versoInglese ? Lingue.IT_EN : Lingue.EN_IT;
        if (!Lingue.presenti(c, f)) throw new Exception("manca il file della lingua: apri il blocco, «Modifica», e scaricalo");
        Gettoni pezzi = new Gettoni(Files.readAllBytes(Lingue.posto(c, f[2]).toPath()));
        JSONObject j = new JSONObject(new String(Files.readAllBytes(Lingue.posto(c, f[3]).toPath()), StandardCharsets.UTF_8));
        Map<String, Integer> numero = new HashMap<>();
        String[] parola = new String[j.length()];
        for (Iterator<String> k = j.keys(); k.hasNext(); ) {
            String p = k.next();
            numero.put(p, j.getInt(p));
            parola[j.getInt(p)] = p;
        }
        int fine = numero.get("</s>"), ignoto = numero.get("<unk>"), inizio = numero.get("<pad>");
        OrtEnvironment env = OrtEnvironment.getEnvironment();
        try (OrtSession.SessionOptions o = new OrtSession.SessionOptions()) {
            o.setIntraOpNumThreads(Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors())));
            try (OrtSession leggi = env.createSession(Lingue.posto(c, f[0]).getPath(), o);
                 OrtSession scrivi = env.createSession(Lingue.posto(c, f[1]).getPath(), o)) {
                StringBuilder tutto = new StringBuilder();
                for (String frase : Gettoni.frasi(testo)) {
                    List<String> t = pezzi.taglia(frase);
                    if (t.isEmpty()) continue;
                    long[] ids = new long[t.size() + 1], uni = new long[t.size() + 1];
                    for (int i = 0; i < t.size(); i++) ids[i] = numero.getOrDefault(t.get(i), ignoto);
                    ids[t.size()] = fine;
                    java.util.Arrays.fill(uni, 1);
                    String r = unaFrase(env, leggi, scrivi, ids, uni, inizio, fine, parola);
                    if (tutto.length() > 0) tutto.append(' ');
                    tutto.append(r);
                }
                return tutto.toString();
            }
        }
    }

    private static String unaFrase(OrtEnvironment env, OrtSession leggi, OrtSession scrivi, long[] ids, long[] uni,
                                   int inizio, int fine, String[] parola) throws Exception {
        long[] forma = {1, ids.length};
        try (OnnxTensor x = OnnxTensor.createTensor(env, LongBuffer.wrap(ids), forma);
             OnnxTensor m = OnnxTensor.createTensor(env, LongBuffer.wrap(uni), forma)) {
            Map<String, OnnxTensor> in = new HashMap<>();
            in.put("input_ids", x);
            in.put("attention_mask", m);
            try (OrtSession.Result letto = leggi.run(in)) {
                List<Integer> fuori = new ArrayList<>();
                fuori.add(inizio);
                int massimo = Math.min(500, ids.length * 3 + 20);
                while (fuori.size() < massimo) {
                    long[] y = new long[fuori.size()];
                    for (int i = 0; i < y.length; i++) y[i] = fuori.get(i);
                    try (OnnxTensor d = OnnxTensor.createTensor(env, LongBuffer.wrap(y), new long[]{1, y.length})) {
                        Map<String, OnnxTensor> q = new HashMap<>();
                        q.put("input_ids", d);
                        q.put("encoder_attention_mask", m);
                        q.put("encoder_hidden_states", (OnnxTensor) letto.get(0));
                        try (OrtSession.Result r = scrivi.run(q, Collections.singleton("logits"))) {
                            FloatBuffer l = ((OnnxTensor) r.get(0)).getFloatBuffer();
                            int base = (y.length - 1) * parola.length, scelta = fine;
                            float alto = Float.NEGATIVE_INFINITY;
                            for (int k = 0; k < parola.length; k++) {
                                float v = l.get(base + k);
                                if (k != inizio && v > alto) { alto = v; scelta = k; }
                            }
                            if (scelta == fine) break;
                            fuori.add(scelta);
                        }
                    }
                }
                StringBuilder s = new StringBuilder();
                for (int i = 1; i < fuori.size(); i++) s.append(parola[fuori.get(i)]);
                return s.toString().replace('\u2581', ' ').trim();
            }
        }
    }
}
