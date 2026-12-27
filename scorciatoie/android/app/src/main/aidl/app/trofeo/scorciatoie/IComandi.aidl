package app.trofeo.scorciatoie;

interface IComandi {
    String esegui(String comando, in String[] ambiente) = 1;
    void destroy() = 16777114;
}
