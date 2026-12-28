package app.trofeo.scorciatoie;

/** Stima del sonno: schermo spento e telefono fermo da un po', nelle ore scelte. Senza Android: si prova sul computer. */
final class Sonno {
    private Sonno() { }

    /** La fascia può scavalcare la mezzanotte (22:00 → 08:00). */
    static boolean dentro(int ora, int dalle, int alle) {
        return dalle <= alle ? ora >= dalle && ora < alle : ora >= dalle || ora < alle;
    }

    /** Fra quanti minuti guardare di nuovo (0 = adesso dorme). ora e fascia in minuti del giorno. */
    static int mancano(int ora, int fermoDa, int servono, int dalle, int alle) {
        int perFermo = Math.max(0, servono - fermoDa);
        int quando = (ora + perFermo) % 1440;
        if (dentro(quando, dalle, alle)) return perFermo;
        return perFermo + (dalle - quando + 1440) % 1440;
    }
}
