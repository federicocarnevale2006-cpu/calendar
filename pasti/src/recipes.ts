// Ricettario generico, tutto dentro l'app. Quantita' PER UNA PORZIONE. Nessun dato personale: cosa non si mangia si sceglie nell'app.
export type Proteina = "legumi" | "pesce" | "bianca" | "rossa" | "uova" | "latticini";
export type Tag = "latte" | "uova" | "pesce" | "maiale" | "manzo" | "pollo" | "legumi" | "pomodoro" | "cipolla" | "funghi" | "glutine";
export interface Ingr { n: string; q?: number; u?: string; r: Reparto }
export type Reparto = "Frutta e verdura" | "Carne e pesce" | "Banco frigo" | "Dispensa";
export interface Ricetta {
  id: string; nome: string; lavoro: boolean;   // lavoro: si porta e si scalda (o si mangia freddo)
  libero: boolean;                             // da giorno libero: piu' lunga e piu' ricca
  min: number; p: Proteina; tag: Tag[]; frigo: number; freezer: boolean; scalda: string; contorno: string;
  ing: Ingr[]; passi: string[];
}
const V = "Frutta e verdura", C = "Carne e pesce", B = "Banco frigo", D = "Dispensa";
const i = (n: string, q: number | undefined, u: string, r: Reparto): Ingr => (q === undefined ? { n, r } : { n, q, u, r });
const olio = i("Olio extravergine", undefined, "", D), sale = i("Sale", undefined, "", D);
const MW = "Microonde 3 minuti, mescola a metà: deve essere ben caldo anche al centro.";
const FREDDO = "Si mangia freddo: tienilo in frigo fino al pranzo.";
const INS = "Insalata (olio, aceto, sale)", CAR = "Carote in insalata", FIN = "Finocchi in insalata", NO = "";

type R = Omit<Ricetta, "lavoro" | "libero">;
const lav = (r: R): Ricetta => ({ ...r, lavoro: true, libero: false });
const lib = (r: R, lavoro = false): Ricetta => ({ ...r, lavoro, libero: true });

export const RICETTE: Ricetta[] = [
  lav({ id: "riso", nome: "Riso con pollo al curry", min: 30, p: "bianca", tag: ["pollo", "latte"], frigo: 1, freezer: true, scalda: MW, contorno: CAR,
    ing: [i("Riso", 80, "g", D), i("Petto di pollo", 130, "g", C), i("Yogurt bianco", 50, "g", B), i("Curry", undefined, "", D), olio, sale],
    passi: ["Lessa il riso e raffreddalo subito.", "Rosola il pollo a pezzetti finché è cotto dentro.", "Aggiungi curry e yogurt a fuoco basso.", "Dividi nei contenitori e metti in frigo entro 2 ore."] }),
  lav({ id: "pasta", nome: "Pasta al ragù di lenticchie", min: 30, p: "legumi", tag: ["legumi", "pomodoro", "glutine"], frigo: 2, freezer: true, scalda: MW, contorno: CAR,
    ing: [i("Pasta", 80, "g", D), i("Lenticchie rosse", 50, "g", D), i("Passata di pomodoro", 100, "g", D), olio, sale],
    passi: ["Cuoci le lenticchie nella passata con un bicchiere d'acqua per 20 minuti.", "Lessa la pasta al dente.", "Unisci, con un filo d'olio.", "Raffredda e metti in frigo."] }),
  lav({ id: "frittata", nome: "Frittata di patate e pane", min: 30, p: "uova", tag: ["uova", "glutine"], frigo: 2, freezer: false, scalda: "Buona anche tiepida: microonde 1 minuto.", contorno: INS,
    ing: [i("Uova", 2, "", B), i("Patate", 150, "g", V), i("Pane", 60, "g", D), olio, sale],
    passi: ["Taglia le patate sottili e cuocile in padella coperta.", "Sbatti le uova con il sale e versale sopra.", "Gira e cuoci finché è ben rassodata.", "Raffredda e metti in frigo."] }),
  lav({ id: "farro", nome: "Farro con ceci e carote", min: 35, p: "legumi", tag: ["legumi", "glutine"], frigo: 3, freezer: false, scalda: FREDDO, contorno: NO,
    ing: [i("Farro", 80, "g", D), i("Ceci in barattolo", 120, "g", D), i("Carote", 80, "g", V), olio, i("Aceto", undefined, "", D), sale],
    passi: ["Lessa il farro e raffreddalo sotto l'acqua.", "Sciacqua i ceci e taglia le carote a dadini.", "Condisci tutto con olio, aceto e sale."] }),
  lav({ id: "pasta-tonno", nome: "Pasta fredda tonno e mozzarella", min: 15, p: "pesce", tag: ["pesce", "latte", "glutine"], frigo: 1, freezer: false, scalda: FREDDO, contorno: CAR,
    ing: [i("Pasta corta", 80, "g", D), i("Tonno sott'olio sgocciolato", 60, "g", D), i("Mozzarella", 60, "g", B), olio, sale],
    passi: ["Lessa la pasta e raffreddala.", "Aggiungi tonno e mozzarella a cubetti.", "Condisci e metti subito in frigo."] }),
  lav({ id: "cous-pollo", nome: "Cous cous con pollo e carote", min: 20, p: "bianca", tag: ["pollo", "glutine"], frigo: 2, freezer: false, scalda: "Freddo o 2 minuti in microonde.", contorno: NO,
    ing: [i("Cous cous", 80, "g", D), i("Petto di pollo", 130, "g", C), i("Carote", 80, "g", V), i("Limone", 0.5, "", V), olio, sale],
    passi: ["Copri il cous cous con acqua bollente salata per 5 minuti.", "Cuoci il pollo a cubetti finché è cotto dentro.", "Unisci carote grattugiate, limone e olio."] }),
  lav({ id: "patate-tonno", nome: "Insalata di patate, uova e tonno", min: 25, p: "pesce", tag: ["pesce", "uova"], frigo: 2, freezer: false, scalda: FREDDO, contorno: INS,
    ing: [i("Patate", 200, "g", V), i("Uova", 1, "", B), i("Tonno sott'olio sgocciolato", 60, "g", D), olio, i("Aceto", undefined, "", D), sale],
    passi: ["Lessa le patate a cubetti.", "Fai l'uovo sodo (9 minuti).", "Unisci tonno, olio, aceto e sale quando è freddo."] }),
  lav({ id: "polpette-tacchino", nome: "Polpette di tacchino e patate", min: 40, p: "bianca", tag: ["pollo", "uova", "latte", "glutine"], frigo: 2, freezer: true, scalda: MW, contorno: FIN,
    ing: [i("Macinato di tacchino", 130, "g", C), i("Patate", 180, "g", V), i("Uova", 0.5, "", B), i("Parmigiano", 15, "g", B), i("Pangrattato", 20, "g", D), olio, sale],
    passi: ["Impasta macinato, uovo, parmigiano e pangrattato.", "Forma le polpette e taglia le patate.", "Forno 200° per 30 minuti: le polpette devono essere cotte al centro."] }),
  lav({ id: "riso-uova", nome: "Riso saltato con uova e prosciutto cotto", min: 25, p: "uova", tag: ["uova", "maiale"], frigo: 1, freezer: true, scalda: MW, contorno: CAR,
    ing: [i("Riso", 80, "g", D), i("Uova", 1, "", B), i("Prosciutto cotto a dadini", 50, "g", B), i("Carote", 50, "g", V), olio, sale],
    passi: ["Lessa il riso e raffreddalo subito.", "Strapazza l'uovo in padella.", "Aggiungi carote a dadini, prosciutto e riso e salta tutto."] }),
  lav({ id: "piadina", nome: "Piadina con pollo e insalata", min: 15, p: "bianca", tag: ["pollo", "latte", "glutine"], frigo: 1, freezer: false, scalda: "Scalda solo il pollo, poi componi.", contorno: NO,
    ing: [i("Piadina", 1, "", D), i("Petto di pollo a fette", 120, "g", C), i("Insalata", 40, "g", V), i("Formaggio spalmabile", 30, "g", B), olio, sale],
    passi: ["Cuoci bene il pollo alla piastra.", "Porta piadina, pollo e insalata separati.", "Componi al momento."] }),
  lav({ id: "gnocchi-pomodoro", nome: "Gnocchi al pomodoro e mozzarella", min: 15, p: "latticini", tag: ["latte", "pomodoro", "glutine"], frigo: 2, freezer: false, scalda: MW, contorno: INS,
    ing: [i("Gnocchi di patate", 200, "g", B), i("Passata di pomodoro", 100, "g", D), i("Mozzarella", 80, "g", B), olio, sale],
    passi: ["Scalda la passata con olio e sale.", "Lessa gli gnocchi e scolali appena salgono.", "Condisci e aggiungi la mozzarella."] }),
  lav({ id: "insalatona", nome: "Insalatona con uova, ceci e pane", min: 15, p: "uova", tag: ["uova", "legumi", "glutine"], frigo: 1, freezer: false, scalda: FREDDO, contorno: NO,
    ing: [i("Insalata", 80, "g", V), i("Uova", 2, "", B), i("Ceci in barattolo", 80, "g", D), i("Pane", 60, "g", D), olio, i("Aceto", undefined, "", D), sale],
    passi: ["Fai le uova sode (9 minuti).", "Metti insalata e ceci nel contenitore.", "Porta il condimento a parte."] }),
  lav({ id: "bresaola", nome: "Panino bresaola e formaggio", min: 5, p: "rossa", tag: ["manzo", "latte", "glutine"], frigo: 1, freezer: false, scalda: FREDDO, contorno: FIN,
    ing: [i("Pane", 120, "g", D), i("Bresaola", 70, "g", B), i("Formaggio fresco", 50, "g", B), olio],
    passi: ["Farcisci il pane.", "Tienilo in frigo fino al pranzo."] }),
  lav({ id: "orzo-pesce", nome: "Orzo con sgombro e finocchi", min: 30, p: "pesce", tag: ["pesce", "glutine"], frigo: 1, freezer: false, scalda: FREDDO, contorno: NO,
    ing: [i("Orzo perlato", 80, "g", D), i("Sgombro in scatola", 80, "g", D), i("Finocchi", 80, "g", V), i("Limone", 0.5, "", V), olio, sale],
    passi: ["Lessa l'orzo e raffreddalo.", "Taglia i finocchi sottili.", "Unisci sgombro, limone e olio."] }),

  lib({ id: "pesce", nome: "Pesce al forno con patate", min: 45, p: "pesce", tag: ["pesce"], frigo: 1, freezer: false, scalda: MW, contorno: INS,
    ing: [i("Filetto o trancio di pesce", 180, "g", C), i("Patate", 200, "g", V), i("Limone", 0.5, "", V), olio, sale],
    passi: ["Patate a fette in teglia, forno 200° per 20 minuti.", "Appoggia sopra il pesce con limone e olio.", "Altri 20 minuti: il pesce deve essere opaco fino al centro."] }, true),
  lib({ id: "pollo", nome: "Pollo arrosto con patate", min: 70, p: "bianca", tag: ["pollo"], frigo: 2, freezer: true, scalda: MW, contorno: FIN,
    ing: [i("Cosce di pollo", 250, "g", C), i("Patate", 220, "g", V), i("Rosmarino", undefined, "", V), olio, sale],
    passi: ["Massaggia il pollo con olio, sale e rosmarino.", "Metti in teglia con le patate, forno 200°.", "Cuoci circa 1 ora: il succo deve uscire chiaro, non rosa."] }, true),
  lib({ id: "lasagne", nome: "Lasagne al ragù", min: 100, p: "rossa", tag: ["manzo", "latte", "glutine", "pomodoro"], frigo: 2, freezer: true, scalda: MW, contorno: INS,
    ing: [i("Sfoglia per lasagne", 80, "g", B), i("Macinato di manzo", 100, "g", C), i("Passata di pomodoro", 150, "g", D), i("Latte", 150, "ml", B), i("Burro", 15, "g", B), i("Farina", 15, "g", D), i("Parmigiano", 25, "g", B), olio, sale],
    passi: ["Ragù: rosola la carne, aggiungi la passata e cuoci piano 45 minuti.", "Besciamella: sciogli il burro, unisci la farina, poi il latte mescolando finché addensa.", "Alterna sfoglia, ragù, besciamella e parmigiano.", "Forno 180° per 35 minuti."] }, true),
  lib({ id: "risotto-zafferano", nome: "Risotto allo zafferano", min: 35, p: "latticini", tag: ["latte", "cipolla"], frigo: 1, freezer: false, scalda: MW, contorno: CAR,
    ing: [i("Riso carnaroli", 90, "g", D), i("Zafferano", 0.5, "bustine", D), i("Brodo", 300, "ml", D), i("Cipolla", 0.25, "", V), i("Burro", 15, "g", B), i("Parmigiano", 20, "g", B)],
    passi: ["Fai appassire la cipolla tritata in metà burro.", "Tosta il riso, poi aggiungi brodo caldo un mestolo alla volta.", "A fine cottura zafferano, burro e parmigiano."] }),
  lib({ id: "gnocchi-casa", nome: "Gnocchi fatti in casa al burro e salvia", min: 80, p: "latticini", tag: ["latte", "uova", "glutine"], frigo: 1, freezer: true, scalda: MW, contorno: INS,
    ing: [i("Patate", 250, "g", V), i("Farina", 70, "g", D), i("Uova", 0.25, "", B), i("Burro", 20, "g", B), i("Salvia", undefined, "", V), i("Parmigiano", 20, "g", B), sale],
    passi: ["Lessa le patate con la buccia e schiacciale calde.", "Impasta con farina, uovo e sale senza lavorare troppo.", "Fai i filoncini e taglia gli gnocchi.", "Lessali finché salgono e condisci con burro e salvia."] }),
  lib({ id: "pizza", nome: "Pizza in teglia fatta in casa", min: 40, p: "latticini", tag: ["latte", "glutine", "pomodoro"], frigo: 2, freezer: true, scalda: "Fredda o 1 minuto in microonde.", contorno: INS,
    ing: [i("Farina", 120, "g", D), i("Lievito di birra secco", 1, "g", D), i("Passata di pomodoro", 80, "g", D), i("Mozzarella", 100, "g", B), olio, sale],
    passi: ["Impasta farina, 80 ml d'acqua a persona, lievito, olio e sale.", "Lascia lievitare 3 ore (non contate nei 40 minuti).", "Stendi in teglia con la passata, forno al massimo 12 minuti.", "Aggiungi la mozzarella e cuoci altri 6 minuti."] }, true),
  lib({ id: "carbonara", nome: "Carbonara", min: 25, p: "uova", tag: ["uova", "maiale", "latte", "glutine"], frigo: 0, freezer: false, scalda: "Da mangiare subito.", contorno: FIN,
    ing: [i("Spaghetti", 90, "g", D), i("Guanciale", 50, "g", B), i("Tuorli (uova)", 1.5, "", B), i("Pecorino", 25, "g", B), i("Pepe", undefined, "", D)],
    passi: ["Rosola il guanciale a striscioline.", "Mescola tuorli, pecorino e pepe.", "Scola la pasta nel guanciale, spegni il fuoco e aggiungi la crema con poca acqua di cottura.", "Mangia subito: le uova crude cuociono solo un poco, non conservarla."] }),
  lib({ id: "arrosto", nome: "Arista di maiale al latte", min: 90, p: "rossa", tag: ["maiale", "latte"], frigo: 2, freezer: true, scalda: MW, contorno: FIN,
    ing: [i("Arista di maiale", 180, "g", C), i("Latte", 150, "ml", B), i("Patate", 200, "g", V), olio, sale],
    passi: ["Rosola l'arista da tutti i lati.", "Copri a metà con il latte e cuoci piano con il coperchio 1 ora.", "Il centro non deve essere rosa; affetta da tiepida.", "Servi con patate al forno e la salsa di cottura."] }, true),
  lib({ id: "polpette-sugo", nome: "Polpette al sugo con purè", min: 60, p: "rossa", tag: ["manzo", "uova", "latte", "glutine", "pomodoro"], frigo: 2, freezer: true, scalda: MW, contorno: CAR,
    ing: [i("Macinato di manzo", 130, "g", C), i("Pane", 30, "g", D), i("Uova", 0.5, "", B), i("Passata di pomodoro", 150, "g", D), i("Patate", 200, "g", V), i("Latte", 80, "ml", B), i("Burro", 10, "g", B), sale],
    passi: ["Impasta carne, pane ammollato e uovo; forma le polpette.", "Cuocile nella passata per 30 minuti coperte.", "Lessa le patate, schiacciale con latte e burro."] }, true),
  lib({ id: "cotoletta", nome: "Cotolette di pollo al forno", min: 40, p: "bianca", tag: ["pollo", "uova", "glutine"], frigo: 2, freezer: true, scalda: MW, contorno: INS,
    ing: [i("Petto di pollo a fette", 160, "g", C), i("Uova", 0.5, "", B), i("Pangrattato", 40, "g", D), i("Patate", 180, "g", V), olio, sale],
    passi: ["Passa le fette nell'uovo e nel pangrattato.", "Teglia con carta forno, filo d'olio.", "Forno 200° per 20 minuti, girando a metà."] }, true),
  lib({ id: "parmigiana-patate", nome: "Gateau di patate", min: 70, p: "latticini", tag: ["latte", "uova", "maiale", "glutine"], frigo: 2, freezer: true, scalda: MW, contorno: INS,
    ing: [i("Patate", 280, "g", V), i("Uova", 0.5, "", B), i("Prosciutto cotto", 40, "g", B), i("Mozzarella", 60, "g", B), i("Parmigiano", 20, "g", B), i("Pangrattato", 15, "g", D), olio, sale],
    passi: ["Lessa e schiaccia le patate, unisci uovo e parmigiano.", "Metà impasto in teglia, poi prosciutto e mozzarella, poi il resto.", "Pangrattato e olio sopra, forno 190° per 30 minuti."] }, true),
  lib({ id: "hamburger", nome: "Hamburger fatti in casa con patate", min: 45, p: "rossa", tag: ["manzo", "latte", "glutine"], frigo: 1, freezer: false, scalda: MW, contorno: INS,
    ing: [i("Macinato di manzo", 160, "g", C), i("Panini morbidi", 1, "", D), i("Formaggio a fette", 25, "g", B), i("Insalata", 30, "g", V), i("Patate", 200, "g", V), olio, sale],
    passi: ["Patate a spicchi in forno a 200° per 35 minuti.", "Forma l'hamburger e cuocilo fino a non vedere rosa al centro.", "Monta il panino con formaggio e insalata."] }),
  lib({ id: "orata-sale", nome: "Orata al forno con finocchi crudi", min: 40, p: "pesce", tag: ["pesce"], frigo: 0, freezer: false, scalda: "Da mangiare subito.", contorno: FIN,
    ing: [i("Orata pulita", 1, "", C), i("Limone", 0.5, "", V), i("Rosmarino", undefined, "", V), olio, sale],
    passi: ["Farcisci l'orata con limone e rosmarino.", "Forno 200° per 25 minuti.", "La carne deve staccarsi bene dalla lisca."] }),
  lib({ id: "crepes", nome: "Crespelle prosciutto e formaggio", min: 60, p: "latticini", tag: ["latte", "uova", "maiale", "glutine"], frigo: 2, freezer: true, scalda: MW, contorno: CAR,
    ing: [i("Uova", 1, "", B), i("Latte", 200, "ml", B), i("Farina", 60, "g", D), i("Prosciutto cotto", 60, "g", B), i("Formaggio che fonde", 60, "g", B), i("Burro", 10, "g", B), sale],
    passi: ["Frulla uova, latte e farina; riposo 30 minuti.", "Cuoci le crespelle in padella unta.", "Farcisci, arrotola e gratina 15 minuti a 190°."] }, true),
  lib({ id: "spezzatino", nome: "Spezzatino con patate e carote", min: 120, p: "rossa", tag: ["manzo", "cipolla", "pomodoro"], frigo: 2, freezer: true, scalda: MW, contorno: INS,
    ing: [i("Manzo per spezzatino", 170, "g", C), i("Patate", 180, "g", V), i("Carote", 60, "g", V), i("Cipolla", 0.25, "", V), i("Passata di pomodoro", 60, "g", D), olio, sale],
    passi: ["Rosola la carne con la cipolla.", "Aggiungi passata e acqua, coperchio, fuoco basso 1 ora.", "Unisci patate e carote e cuoci altri 40 minuti."] }, true),
  lib({ id: "pasta-pesto", nome: "Trofie al pesto fatto in casa", min: 30, p: "latticini", tag: ["latte", "glutine"], frigo: 1, freezer: false, scalda: FREDDO, contorno: CAR,
    ing: [i("Trofie", 90, "g", D), i("Basilico", 25, "g", V), i("Pinoli", 10, "g", D), i("Parmigiano", 25, "g", B), olio, sale],
    passi: ["Frulla basilico, pinoli, parmigiano e olio.", "Lessa la pasta, tieni un po' d'acqua.", "Condisci a fuoco spento."] }, true),
];
