package app.trofeo.icone;

/** Le tinte tra cui scegliere. «tinta» 0 = icone originali. */
final class Colore {
    final String nome;
    final int tinta, fondo, sfondo;

    private Colore(String nome, int tinta, int fondo, int sfondo) {
        this.nome = nome;
        this.tinta = tinta;
        this.fondo = fondo;
        this.sfondo = sfondo;
    }

    static final Colore[] TUTTI = {
        new Colore("Blu notte", 0xFFA9BCFF, 0xFF1C2240, 0xFF0B0D1A),
        new Colore("Verde bosco", 0xFFA6DDB4, 0xFF14291E, 0xFF07100B),
        new Colore("Oro", 0xFFF2CE7A, 0xFF2B2313, 0xFF0F0C06),
        new Colore("Rosa", 0xFFFFB3C7, 0xFF331C26, 0xFF12090D),
        new Colore("Grigio", 0xFFE4E6EA, 0xFF25272C, 0xFF0D0E10),
        new Colore("Originali", 0, 0, 0xFF0B0D1A),
    };
}
