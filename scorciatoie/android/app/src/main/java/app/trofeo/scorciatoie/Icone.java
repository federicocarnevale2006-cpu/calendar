package app.trofeo.scorciatoie;

import java.util.HashMap;
import java.util.Map;

/** Un simbolo diverso per ogni voce (Material Icons di Google, licenza Apache 2.0). Generato: chiave=codice del simbolo. */
final class Icone {
    private Icone() { }

    private static final String ELENCO = ""
        + "BT_ON=e1a8|BT_OFF=e1a9|CUFFIE_ON=e310|CUFFIE_OFF=e33a|WIFI_ON=e63e|"
        + "WIFI_OFF=e648|CARICA_ON=e63c|CARICA_OFF=e646|BATT_SOTTO=e19c|BATT_SOPRA=e1a3|"
        + "ORA=e8b5|SCHERMO_ON=e1ac|SCHERMO_OFF=e201|SBLOCCO=e898|AVVIO=f053|"
        + "VOL_ZERO=e04f|VOL_SU=e050|MUSICA_ON=e038|MUSICA_OFF=e035|NOTIFICA=e7f7|"
        + "TASTO_ON=e9f6|TASTO_OFF=e9f5|TESTO=e262|BATT_CALDA=e1ff|RISPARMIO_ON=efde|"
        + "RISPARMIO_OFF=e1a4|OGNI=e923|AEREO_ON=e195|AEREO_OFF=e194|DATI_ON=e202|"
        + "DATI_OFF=e1d0|DND_ON=e644|DND_OFF=e643|MODO_SUONO=e62d|TEMA_SCURO=e51c|"
        + "TEMA_CHIARO=e518|SCUOTI=e1c1|CAPOVOLTO=e882|DRITTO=e883|APP_INSTALLATA=e884|"
        + "APP_AGGIORNATA=e62a|APP_RIMOSSA=e872|APP_APERTA=e895|APP_CHIUSA=e879|CHIAMATA_ARRIVA=e0d1|"
        + "CHIAMATA_INIZIO=e0b0|CHIAMATA_FINE=e0b1|VICINO=e51e|LONTANO=e51f|BUIO=ea46|"
        + "CHIARO=e430|NOTIFICA_TOLTA=e7f5|VAR_CAMBIATA=f232|ICONA=e1fe|ZONA_ENTRA=e177|"
        + "ZONA_ESCI=ef78|WIFI_NOME_ON=e1ba|WIFI_NOME_OFF=e1da|SMS_ARRIVA=e625|CAL_INIZIO=e878|"
        + "CAL_FINE=e614|FLUTTUANTE=e074|WIDGET=e75e|CHIAMATA_PERSA=e61f|CHIAMATA_USCITA=e61c|"
        + "GPS_ON=e1b3|GPS_OFF=e1b5|VPN_ON=e62f|VPN_OFF=e641|HOTSPOT_ON=e1e2|"
        + "HOTSPOT_OFF=e0ce|NFC_ON=e1bb|NFC_OFF=f034|USB_ON=e1e0|USB_OFF=e4fa|"
        + "TASTO_VOLUME=e04d|ALBA=e1c6|TRAMONTO=ef44|AUTOMAZIONE_FINITA=e2e6|AUTOMAZIONE_ERRORE=e001|"
        + "DOCK_ON=e30e|DOCK_OFF=e8fb|SALVASCHERMO_ON=e75f|SALVASCHERMO_OFF=e8f5|ROAMING_ON=e80b|"
        + "ROAMING_OFF=f1ca|CAMERA_ON=e04b|CAMERA_OFF=e04c|MIC_ON=e029|MIC_OFF=e02b|"
        + "FOTO_SCATTATA=e412|TAG_NFC=ea71|WEBHOOK=e902|INTENT_RICEVUTO=e0b5|SMS_INVIATO=e163|"
        + "S_ORE=e8b5|S_GIORNI=e916|S_BATT=e1a5|S_CARICA=e1a3|S_BT=e1a7|"
        + "S_WIFI=e63e|S_SCHERMO=e32c|S_VOLUME=e050|S_MUSICA=e405|S_PAUSATA=e034|"
        + "S_GIORNO_MESE=e8df|S_MESE=efe7|S_TEMP=e1ff|S_RISPARMIO=efde|S_AEREO=e195|"
        + "S_RETE=e640|S_FILO=e310|S_BLOCCO=e897|S_DND=e644|S_SUONERIA=e0d1|"
        + "S_TORCIA=f00b|S_TEMA=e3a9|S_VERSO=e1c1|S_VAR=ead3|S_APP=e5c3|"
        + "S_CHIAMATA=e0b0|S_VICINO=e51e|S_LUCE=e3aa|S_LIVELLO=e01d|S_NOTIFICA=e7f4|"
        + "S_ZONA=e55f|S_WIFI_NOME=e1ba|S_CALENDARIO=e878|S_TESTO_SCHERMO=e880|S_SOLE=e430|"
        + "S_GPS=e1b3|S_VPN_ATTIVA=e62f|S_SINCRONIA=e627|S_DATI_USATI=e1af|S_ACCESO_DA=e422|"
        + "S_CAMERA=e04b|S_MIC=e029|S_MIC_MUTO=e02b|VOLUME=e050|VOLUME_PASSO=e04d|"
        + "SUONERIA=e62d|DND=e644|MUSICA=e03d|APRI_APP=e895|APRI_SITO=e894|"
        + "DNS=e9e0|NOTIFICA_MIA=e003|MESSAGGIO=e0ca|PARLA=e91f|VIBRA=e62d|"
        + "TORCIA=f00b|LUMINOSITA=e3ab|SPEGNIMENTO=e426|SALVA_TESTO=e171|APPUNTI=f08a|"
        + "CONDIVIDI=e80d|SUONO=e405|FERMA_SUONO=ef71|ORA_VOCE=e8ae|SVEGLIA=e855|"
        + "TIMER=e88b|HOME=e88a|PANNELLO=e8b8|CHIAMA=e0bc|SMS_PRONTO=e0d8|"
        + "NAVIGA=e55b|ROTAZIONE=e1c1|CANCELLA_NOTIFICHE=e0b8|AUTOMAZIONE=e8ac|ESEGUI_ALTRA=e037|"
        + "ATTENDI=ea5c|SE=e0b6|ALTRIMENTI=f184|FINE_SE=e0b3|RIPETI=e040|"
        + "FINE_RIPETI=e9d6|ESCI=e047|VAR_IMPOSTA=ead3|VAR_SOMMA=e3cd|VAR_INVERTI=e8d4|"
        + "TASTO_SISTEMA=e913|ACCENDI_SCHERMO=e1ac|VOLUME_MUTO=e04e|SCRIVI_FILE=e89c|WEB=e2c3|"
        + "REGISTRO=ef42|SMS_INVIA=f05c|RISPONDI=e61d|RIAGGANCIA=e0b1|TOCCA_TESTO=e762|"
        + "TOCCA_PUNTO=e55c|SCORRI=e9ec|SCRIVI_CAMPO=e312|CHIEDI_CONFERMA=e887|CHIEDI_TESTO=e3c9|"
        + "CHIEDI_SCELTA=e896|POSIZIONE_VAR=e567|APRI_FOTOCAMERA=e3af|AI_CHIEDI=e65f|FOTO=e412|"
        + "REGISTRA=e061|CONTINUA=e044|INTERROMPI=e5c9|TESTO_MODIFICA=e165|ELENCO=e242|"
        + "VAR_CALCOLA=ea5f|CASUALE=eb40|VAR_TOGLI=e92b|JSON_LEGGI=e86f|FINESTRA=e069|"
        + "TESTO_FLUTTUANTE=e8aa|IMPRONTA=e90d|A_VOCE=e31d|WHATSAPP=e0bf|EMAIL_PRONTA=e0be|"
        + "CHIAMA_SUBITO=e97c|REGISTRO_CHIAMATE=e889|POPUP_VOLUME=e429|TIENI_ACCESO=e0f0|SFONDO=e3f4|"
        + "CRONOMETRO=e425|SCHEDA=e2c7|SINCRONIA=e627|NOTIFICA_PREMI=f1c1|NOTIFICA_APRI=e89e|"
        + "NOTIFICA_RISPONDI=e15e|ULTIMA_FOTO=e413|VIDEO=e02c|METEO=e2bd|CRIPTA=e63f|"
        + "QR_CREA=e00a|QR_LEGGI=f206|CONTATTO=e0ba|VIVAVOCE=e0d2|MICROFONO=e02b|"
        + "JAVASCRIPT=eb8e|INTENT_INVIA=e0b2|OCR_LEGGI=e5fa|INTERRUTTORE_SHIZUKU=e9f6|CHIUDI_APP=e888|"
        + "SHELL=e1b0|SCEGLI_MACRO=e871|APP_DISABILITATA=e14b|APP_ABILITATA=e86c|ATTIVITA_APERTA=e069|"
        + "ATTIVITA_CHIUSA=e0e9|CLIC=e762|TESTO_COMPARE=e880|POPUP=e0ca|SCHERMATA=f056|"
        + "FILE_APERTO=e2c8|FILE_CONDIVISO=e9a3|LINK_CONDIVISO=e157|SHIZUKU_OFF=e16f|SHIZUKU_ON=e63c|"
        + "ICONA_LUNGA=e913|SPOTIFY_BRANO=e03d|SPOTIFY_PARTE=e038|SPOTIFY_FERMA=e035|ACCESSIBILITA_ON=e92c|"
        + "ACCESSIBILITA_OFF=e914|Applicazioni=e5c3|Batteria/Energia=e1a3|Chiamata/SMS=e0b0|Connettività=e63e|"
        + "Data/Orario=e8b5|Eventi del dispositivo=e1b1|Input utente=e913|Località=e55f|Sensori=e51e|"
        + "Specifiche di Scorciatoie=ea0b|Media=e038|Notifiche=e7f4|Schermo=e32c|Stato del dispositivo=e0de|"
        + "Telefono=e0cd|Volume=e050|Azioni del dispositivo=e037|Camera/Cartella=e412|Condizioni/Loop=e028|"
        + "File=e2c7|Impostazioni del dispositivo=e8b8|Interazioni web=e894|Lista Macro=e896|Messaggistica=e0c9|"
        + "Registro=ef42|Variabili=ead3|";

    private static final Map<String, String> MAPPA = new HashMap<>();
    static {
        for (String voce : ELENCO.split("\\|")) {
            int k = voce.indexOf('=');
            if (k > 0) MAPPA.put(voce.substring(0, k), new String(Character.toChars(Integer.parseInt(voce.substring(k + 1), 16))));
        }
    }

    /** Il simbolo di una voce o di una categoria, oppure null. */
    static String simbolo(String chiave) { return MAPPA.get(chiave); }
}
