// Ponte fra l'app e whisper.cpp. Non scrive niente nel registro di Android: né l'audio né il testo.
#include <jni.h>
#include <string>
#include <thread>
#include <algorithm>
#include "whisper.h"
#include "ggml-backend.h"

static void zitto(enum ggml_log_level, const char *, void *) {}

static std::string testo(JNIEnv *env, jstring s) {
    const char *p = env->GetStringUTFChars(s, nullptr);
    std::string r(p ? p : "");
    if (p) env->ReleaseStringUTFChars(s, p);
    return r;
}

extern "C" JNIEXPORT jlong JNICALL
Java_app_trofeo_scorciatoie_Whisper_apri(JNIEnv *env, jclass, jstring librerie, jstring modello) {
    whisper_log_set(zitto, nullptr);
    static bool caricate = false;
    if (!caricate) { ggml_backend_load_all_from_path(testo(env, librerie).c_str()); caricate = true; }
    if (ggml_backend_reg_count() == 0) return 0;
    whisper_context_params p = whisper_context_default_params();
    p.use_gpu = false;
    return reinterpret_cast<jlong>(whisper_init_from_file_with_params(testo(env, modello).c_str(), p));
}

// il risultato torna come byte UTF-8; null se il calcolo fallisce
extern "C" JNIEXPORT jbyteArray JNICALL
Java_app_trofeo_scorciatoie_Whisper_ascolta(JNIEnv *env, jclass, jlong c, jfloatArray audio, jint quanti, jstring lingua, jboolean inglese) {
    whisper_context *ctx = reinterpret_cast<whisper_context *>(c);
    whisper_full_params p = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    std::string l = testo(env, lingua);
    p.language = l.c_str();
    p.translate = inglese;
    p.n_threads = std::max(1, std::min(4, (int) std::thread::hardware_concurrency()));
    p.no_context = true;
    p.print_progress = false;
    p.print_realtime = false;
    p.print_special = false;
    p.print_timestamps = false;
    jfloat *pcm = env->GetFloatArrayElements(audio, nullptr);
    if (!pcm) return nullptr;
    int esito = whisper_full(ctx, p, pcm, std::min(quanti, env->GetArrayLength(audio)));
    env->ReleaseFloatArrayElements(audio, pcm, JNI_ABORT);
    if (esito != 0) return nullptr;
    std::string r;
    for (int i = 0; i < whisper_full_n_segments(ctx); i++) r += whisper_full_get_segment_text(ctx, i);
    jbyteArray b = env->NewByteArray(r.size());
    if (b) env->SetByteArrayRegion(b, 0, r.size(), reinterpret_cast<const jbyte *>(r.data()));
    return b;
}

extern "C" JNIEXPORT void JNICALL
Java_app_trofeo_scorciatoie_Whisper_chiudi(JNIEnv *, jclass, jlong c) {
    whisper_free(reinterpret_cast<whisper_context *>(c));
}
