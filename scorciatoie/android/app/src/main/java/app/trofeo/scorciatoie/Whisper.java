package app.trofeo.scorciatoie;

/** La parte scritta in C++ (cpp/jni.cpp). */
final class Whisper {
    static { System.loadLibrary("trascrivi"); }

    static native long apri(String cartellaLibrerie, String modello);
    static native byte[] ascolta(long contesto, float[] audio, int quanti, String lingua, boolean inglese);
    static native void chiudi(long contesto);
}
