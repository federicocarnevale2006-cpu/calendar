package app.trofeo.scorciatoie;

/** Alba e tramonto calcolati sul telefono (formule NOAA): niente internet, la posizione non esce. */
final class Sole {
    private Sole() { }

    /**
     * Orario in millisecondi (UTC) dell'alba (alba=true) o del tramonto, per il giorno «giornoUtc»
     * (giorni dal 1970) in quel punto. -1 se quel giorno il sole non sorge o non tramonta.
     */
    static long quando(long giornoUtc, double lat, double lon, boolean alba) {
        double jd = giornoUtc + 2440588.0 - lon / 360.0;            // mezzogiorno locale approssimato
        double n = Math.round(jd - 2451545.0 + 0.0008);
        double j = n - lon / 360.0;
        double m = Math.toRadians((357.5291 + 0.98560028 * j) % 360);
        double c = 1.9148 * Math.sin(m) + 0.0200 * Math.sin(2 * m) + 0.0003 * Math.sin(3 * m);
        double l = Math.toRadians((Math.toDegrees(m) + c + 282.9372) % 360);
        double transito = 2451545.0 + j + 0.0053 * Math.sin(m) - 0.0069 * Math.sin(2 * l);
        double dec = Math.asin(Math.sin(l) * Math.sin(Math.toRadians(23.4397)));
        double f = Math.toRadians(lat);
        double cos = (Math.sin(Math.toRadians(-0.833)) - Math.sin(f) * Math.sin(dec)) / (Math.cos(f) * Math.cos(dec));
        if (cos < -1 || cos > 1) return -1;
        double mezzo = Math.toDegrees(Math.acos(cos)) / 360.0;
        double giorno = alba ? transito - mezzo : transito + mezzo;
        return Math.round((giorno - 2440587.5) * 86400_000.0);
    }

    /** È giorno in questo momento? */
    static boolean giorno(long adesso, double lat, double lon) {
        long oggi = Math.floorDiv(adesso + Math.round(lon / 360.0 * 86400_000L), 86400_000L);
        long a = quando(oggi, lat, lon, true), t = quando(oggi, lat, lon, false);
        return a >= 0 && t >= 0 && adesso >= a && adesso < t;
    }
}
