package com.lost.engine;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Costruisce l'elenco ordinato dei capitoli della storia.
 * Separata dal motore per tenere il contenuto narrativo isolato
 * dalla logica di gioco.
 */
public final class StoryFactory {

    private StoryFactory() {
    }

    /**
     * Crea i capitoli della storia di Lost.
     * @param playerName nome del giocatore, inserito in alcuni capitoli
     * @return lista ordinata dei capitoli
     */
    public static List<Level> buildChapters(String playerName) {
        List<Level> chapters = new ArrayList<>();

        // ═══════════════════════════════════════════════════════════════
        // CAPITOLI RIVISITATI - Focus su SOPRAVVIVENZA e cronologia LOST
        // ═══════════════════════════════════════════════════════════════

        // CAPITOLO 1: LA PRIMA NOTTE
        Map<String, String> cap1Choices = new HashMap<>();
        cap1Choices.put("A", "Accendere un fuoco");
        cap1Choices.put("B", "Costruire un riparo");
        cap1Choices.put("C", "Esplorare i dintorni");
        chapters.add(new Level(
            "cap1_firstnight",
            "La Prima Notte",
            "LA PRIMA NOTTE SULL'ISOLA\n\n" +
            "Il sole sta tramontando. La spiaggia si fa buia.\n" +
            "I sopravvissuti si guardano intorno, spaventati.\n" +
            "Dalla giungla arrivano suoni inquietanti...\n\n" +
            "Come vi preparate per la notte?",
            cap1Choices,
            "A",
            "Il fuoco tiene lontani i predatori e solleva il morale!"
        ));

        // CAPITOLO 2: I SOPRAVVISSUTI - Organizzare il campo
        Map<String, String> cap2Choices = new HashMap<>();
        cap2Choices.put("A", "48");
        cap2Choices.put("B", "23");
        cap2Choices.put("C", "108");
        chapters.add(new Level(
            "cap2_survivors",
            "I Sopravvissuti",
            "Sei sulla spiaggia con gli altri sopravvissuti.\n\n" +
            "Jack, il medico, sta organizzando il campo.\n" +
            playerName + " lo aiuta a contare i sopravvissuti.\n" +
            "Jack mormora: 'Quasi cinquanta... ne mancano due alla conta di ieri.'\n" +
            "Kate raccoglie provviste dai rottami.\n" +
            "Sawyer sta già litigando con qualcuno...\n\n" +
            "Qualcuno chiede: 'Quanti siamo sopravvissuti?'\n\n" +
            "Quanti passeggeri sono sopravvissuti allo schianto?",
            cap2Choices,
            "A",
            "48 sopravvissuti iniziali!"
        ));

        // CAPITOLO 3: IL MOSTRO DI FUMO - Cabina di pilotaggio + morte del pilota
        Map<String, String> cap3Choices = new HashMap<>();
        cap3Choices.put("A", "Corri via!");
        cap3Choices.put("B", "Resta immobile");
        cap3Choices.put("C", "Arrampicati su un albero");
        chapters.add(new Level(
            "cap3_smoke",
            "Il Mostro di Fumo",
            "GIORNO 2 - LA GIUNGLA\n\n" +
            "Ti avventuri nella giungla con Jack e Kate.\n" +
            "Trovate la cabina di pilotaggio schiantata tra gli alberi.\n" +
            "Il pilota e' ancora vivo!\n\n" +
            "Tenta di chiamare i soccorsi con la radio danneggiata.\n" +
            "Tra i disturbi, una voce inquietante:\n" +
            "\"...esistono altri su quest'isola...\n" +
            "ci vivono da molto prima di voi...\"\n\n" +
            "Poi il TICK... TICK... TICK... riempie la giungla.\n" +
            "Il Mostro di Fumo attacca. Il pilota viene trascinato via.\n" +
            "La radio e' distrutta. Gli Altri esistono.\n\n" +
            "Il fumo nero ora e' davanti a te. Non sembra un animale.\n" +
            "Ti osserva. Ogni movimento potrebbe attirarlo.\n\n" +
            "Cosa fai?",
            cap3Choices,
            "B",
            "Chi si muove attira il mostro. Restare immobili e' l'unica via."
        ));

        // CAPITOLO 4: LE GROTTE - Trovare acqua (NUOVO)
        Map<String, String> cap4Choices = new HashMap<>();
        cap4Choices.put("A", "Trasferirsi alle grotte");
        cap4Choices.put("B", "Restare sulla spiaggia");
        cap4Choices.put("C", "Dividere il gruppo");
        Level cap4 = new Level(
            "cap4_caves",
            "Le Grotte",
            "GIORNO 3 - EMERGENZA ACQUA\n\n" +
            "L'acqua delle bottiglie sta finendo.\n" +
            playerName + " ha trovato delle GROTTE con acqua dolce!\n\n" +
            "Ma sono nella giungla, lontano dalla spiaggia...\n" +
            "Lontano dai possibili soccorsi.\n\n" +
            "Il gruppo è diviso. Cosa proponi?\n\n" +
            "Qual è la scelta migliore per sopravvivere?",
            cap4Choices,
            "C",
            "Dividere il gruppo: alcuni alle grotte per l'acqua, altri sulla spiaggia per i soccorsi!"
        );
        // Dopo la divisione del gruppo, Jack scopre le medicine sparite:
        // una mano di blackjack con Sawyer (consuma la Deck of Cards API).
        cap4.setMiniGameKey("blackjack");
        chapters.add(cap4);

        // CAPITOLO 5: LA CACCIA - Trovare cibo + MINI GIOCO
        Map<String, String> cap5Choices = new HashMap<>();
        cap5Choices.put("A", "Cacciare i cinghiali");
        cap5Choices.put("B", "Pescare nel mare");
        cap5Choices.put("C", "Raccogliere frutta");
        Level cap5 = new Level(
            "cap5_hunt",
            "La Caccia",
            "GIORNO 5 - IL CIBO SCARSEGGIA\n\n" +
            "Le provviste dell'aereo sono quasi finite.\n" +
            "Locke ha visto dei CINGHIALI nella giungla.\n" +
            "C'e' chi sa pescare e Hurley ha trovato alberi di frutta.\n\n" +
            "Servono proteine per sopravvivere a lungo termine.\n\n" +
            "Come procurarsi il cibo?",
            cap5Choices,
            "A",
            "I cinghiali sono la fonte di proteine più affidabile sull'isola!"
        );
        cap5.setMiniGameKey("jungle_tracking");
        chapters.add(cap5);

        // CAPITOLO 6: LA BOTOLA - Scoperta (non aperta)
        Map<String, String> cap6Choices = new HashMap<>();
        cap6Choices.put("A", "Provare ad aprirla");
        cap6Choices.put("B", "Lasciare perdere");
        cap6Choices.put("C", "Cercare un altro modo");
        chapters.add(new Level(
            "cap6_hatch",
            "La Botola",
            "GIORNO 8 - LA SCOPERTA DI LOCKE\n\n" +
            "Locke ha trovato qualcosa nella giungla!\n" +
            "Una BOTOLA di metallo sepolta nel terreno.\n\n" +
            "C'è scritto 'QUARANTINE' e un simbolo: DHARMA.\n" +
            "È sigillata, impossibile aprirla a mani nude.\n\n" +
            "Locke è ossessionato. Vuole sapere cosa c'è sotto.\n\n" +
            "Cosa consigli?",
            cap6Choices,
            "C",
            "Serve qualcosa di potente per aprirla... come degli ESPLOSIVI!"
        ));

        // CAPITOLO 7: LA ROCCIA NERA - Trovare la dinamite nella stiva.
        // Scena a verbi: ispezionare/aprire la cassa rivela la dinamite.
        Level cap7 = new Level(
            "cap7_blackrock",
            "La Roccia Nera",
            "GIORNO 11 - LA NAVE NELLA GIUNGLA\n\n" +
            "Rousseau vi ha parlato della ROCCIA NERA.\n" +
            "Una nave del 1800 arenata nel mezzo dell'isola!\n\n" +
            "Nella stiva senti odore di polvere e salsedine.\n" +
            "Tra casse marce e catene arrugginite, proprio come\n" +
            "aveva avvertito Rousseau, noti una CASSA inchiodata.\n\n" +
            "Locke ti guarda: 'Quella non e' finita qui per caso.'\n\n" +
            "Cosa fai? Prova a ISPEZIONARE la cassa, o ad APRIRLA.",
            Arrays.asList(
                "ispeziona", "ispeziona cassa", "esamina", "esamina cassa",
                "guarda cassa", "apri", "apri cassa", "apri la cassa",
                "forza", "scoperchia", "schioda", "scassina", "cassa", "baule"),
            "Avvicinati alla cassa e aprila: scrivi 'apri cassa'."
        );
        chapters.add(cap7);

        // CAPITOLO 8: APRIRE LA BOTOLA (azione: serve la dinamite)
        Level cap8 = new Level(
            "cap8_openhatch",
            "Aprire la Botola",
            "GIORNO 12 - IL MOMENTO DELLA VERITÀ\n\n" +
            "Siete tornati alla botola.\n" +
            "Locke ti fissa: 'Tocca a te. Sistema la carica.'\n" +
            "Hurley impallidisce vedendo i numeri incisi sul metallo:\n" +
            "4 8 15 16 23 42.\n\n" +
            "'Non mi piacciono per niente...'\n\n" +
            "Scrivi 'usa dinamite' per piazzare la carica sulla botola.\n" +
            "(L'avete presa dalla stiva della Roccia Nera, vero?)",
            Arrays.asList("usa dinamite", "dinamite", "attiva dinamite", "a"),
            "Serve la dinamite della Roccia Nera: prendila e poi 'usa dinamite'."
        );
        cap8.setQuickAnswerLabel("USA DINAMITE");
        chapters.add(cap8);

        // CAPITOLO 9: IL CIGNO - Desmond. Scena ad azione: premere il pulsante.
        Level cap9 = new Level(
            "cap9_swan",
            "La Stazione Il Cigno",
            "DENTRO LA BOTOLA\n\n" +
            "Scendete nella stazione sotterranea.\n" +
            "Trovi un uomo, DESMOND, che vive qui da 3 anni!\n\n" +
            "'Brother! Finalmente qualcuno!'\n" +
            "'Devo premere il pulsante ogni 108 minuti!'\n" +
            "'Se non lo faccio... il mondo finisce!'\n\n" +
            "In un armadietto DHARMA noti pezzi radio, batterie e fusibili.\n" +
            "Sayid osserva la radio danneggiata recuperata nella cabina:\n" +
            "'Si puo' riparare, ma serve alimentazione, antenna e un fusibile sano.'\n\n" +
            "Un timer sta per scadere: 00:01:30\n" +
            "Il computer mostra: 4 8 15 16 23 42\n\n" +
            "Il timer lampeggia! Cosa fai? (PREMI il pulsante, o INSERISCI i numeri)",
            Arrays.asList(
                "premi", "premi pulsante", "premi il pulsante", "pulsante",
                "inserisci", "inserisci numeri", "inserisci i numeri",
                "codice", "esegui", "4 8 15 16 23 42", "numeri"),
            "Non c'e' tempo per le domande: premi il pulsante!"
        );
        chapters.add(cap9);

        // CAPITOLO 10: HENRY GALE - Il prigioniero misterioso
        Map<String, String> cap10Choices = new HashMap<>();
        cap10Choices.put("A", "Si, dice la verita'");
        cap10Choices.put("B", "No, sta mentendo");
        cap10Choices.put("C", "Non sei sicuro");
        Level cap10 = new Level(
            "cap10_henrygale",
            "Il Prigioniero",
            "SETTIMANE DOPO - UN UOMO NELLA TRAPPOLA\n\n" +
            "Trovate un uomo catturato nella trappola di Rousseau.\n" +
            "Si presenta con calma:\n\n" +
            "\"Mi chiamo Henry Gale.\n" +
            "Sono un pallonista del Minnesota.\n" +
            "Il mio pallone si e' schiantato sull'isola mesi fa.\"\n\n" +
            "La storia sembra plausibile. E' ferito, sembra spaventato.\n" +
            "Ma i suoi occhi... non corrispondono alle parole.\n\n" +
            "Ti fidi di lui?",
            cap10Choices,
            "B",
            "Henry Gale non esiste. Quest'uomo e' Ben Linus, il leader degli Altri."
        );
        cap10.addChoiceKeywords("no", "mente", "mentire", "bugia", "bugiardo");
        chapters.add(cap10);

        // CAPITOLO 11: GLI ALTRI - Cattura
        Map<String, String> cap11aChoices = new HashMap<>();
        cap11aChoices.put("A", "Collaborare");
        cap11aChoices.put("B", "Resistere");
        cap11aChoices.put("C", "Cercare di fuggire");
        chapters.add(new Level(
            "cap11_others",
            "Gli Altri",
            "CATTURATO!\n\n" +
            "Durante una spedizione, vieni catturato dagli ALTRI!\n" +
            "Ti portano in un villaggio nascosto.\n\n" +
            "Ben ti guarda con calma: e' Henry Gale, il prigioniero del bunker.\n" +
            "Non era un naufrago. Era gia' il capo degli Altri.\n\n" +
            "'Sappiamo tutto di te.'\n" +
            "'Sappiamo perche' sei su quest'isola.'\n" +
            "'La domanda e': tu lo sai?'\n\n" +
            "Come reagisci?",
            cap11aChoices,
            "C",
            "Mai fidarsi degli Altri... cerca un modo per scappare!"
        ));

        // CAPITOLO 12: LA FUGA DAGLI ALTRI
        Map<String, String> cap11Choices = new HashMap<>();
        cap11Choices.put("A", "Attraversare la giungla");
        cap11Choices.put("B", "Seguire il fiume");
        cap11Choices.put("C", "Tornare verso le case");
        chapters.add(new Level(
            "cap11_escape_others",
            "La Fuga",
            "DEVI SCAPPARE!\n\n" +
            "Riesci a liberarti dalle corde durante la notte.\n" +
            "Il villaggio degli Altri e' troppo ordinato per essere un accampamento:\n" +
            "case vere, elettricita', dossier, un molo sorvegliato.\n\n" +
            "Ben lascia che tu veda la via d'uscita, come se facesse parte del piano.\n" +
            "Un istinto ti dice di evitare il sentiero principale.\n\n" +
            "Da qui vedi tre vie di fuga possibili:\n" +
            "- La giungla: breve, ma piena di trappole\n" +
            "- Il fiume: piu' lungo, ma copre le tracce\n" +
            "- Le case: vicine, ma controllate dagli Altri\n\n" +
            "Quale strada prendi?",
            cap11Choices,
            "B",
            "Il fiume ti riporta al campo e cancella le tracce lasciate agli Altri."
        ));

        // CAPITOLO 13: IL CARGO - riparare e usare il trasmettitore (enigma radio)
        Level cap12 = new Level(
            "cap12_raft",
            "Il Cargo",
            "MESI DOPO - UNA NAVE AL LARGO\n\n" +
            "Sulla spiaggia, Sayid posa davanti a te i pezzi recuperati nel Cigno:\n" +
            "la radio del cockpit, una batteria, un cavo d'antenna e un fusibile.\n" +
            "'Da soli non captiamo niente. Rimettila in sesto e sentiamo chi c'e' la' fuori.'\n\n" +
            "Al largo, oltre la barriera dell'isola, e' fermo un CARGO.\n" +
            "Non e' un aereo di soccorso. Ben fissa l'orizzonte:\n" +
            "'Non sono qui per voi. Sono qui per me.'\n\n" +
            "La sequenza che vi perseguita dal Cigno torna tra le scariche:\n" +
            "4 8 15 16 23 42. Non sembra piu' una coincidenza.\n\n" +
            "Ripara il trasmettitore e ascolta chi comanda quel cargo.\n" +
            "(monta i pezzi: 'usa batteria', 'usa cavo', 'usa fusibile', poi 'usa radio')",
            Arrays.asList("usa radio", "usa trasmettitore", "trasmettitore",
                "radio", "ascolta", "sintonizza", "trasmetti"),
            "Monta i pezzi sulla radio: 'usa batteria', 'usa cavo', 'usa fusibile', poi 'usa radio'."
        );
        chapters.add(cap12);

        // CAPITOLO 14: L'ELICOTTERO - Raggiungere il cargo
        chapters.add(new Level(
            "cap13_helicopter",
            "L'Elicottero",
            "SULLA SPIAGGIA\n\n" +
            "Un elicottero dal cargo atterra vicino al campo.\n" +
            "Il rotore solleva sabbia, cenere e paura.\n\n" +
            "Dal cargo arrivano messaggi spezzati: mercenari, ordini militari,\n" +
            "uomini armati che non cercano naufraghi.\n\n" +
            "Jack vuole partire subito. Sayid vuole prima controllare il piano di volo.\n" +
            "Ben dice che l'isola non permettera' una fuga semplice.\n\n" +
            "L'elicottero puo' portarvi verso la nave, ma il carburante e' poco\n" +
            "e il cielo sopra l'isola cambia direzione come una bussola impazzita.\n\n" +
            "Scrivi CONTROLLA ROTTA prima di salire sull'elicottero.",
            Arrays.asList("controlla rotta", "rotta", "controlla", "verifica rotta", "a"),
            "Prima del decollo controlla la rotta: il cargo non e' un soccorso pulito."
        ));

        // CAPITOLO 15: IL CIGNO IMPLOSO - La rotta porta all'Orchidea
        Map<String, String> cap13Choices = new HashMap<>();
        cap13Choices.put("A", "La Stazione Il Cigno");
        cap13Choices.put("B", "La Stazione Orchidea");
        cap13Choices.put("C", "La spiaggia");
        chapters.add(new Level(
            "cap13_flashback",
            "Coordinate DHARMA",
            "IL CRATERE DEL CIGNO\n\n" +
            "Tornate al punto in cui la botola ha cambiato tutto.\n" +
            "Il Cigno non e' piu' un rifugio: il failsafe lo ha lasciato imploso,\n" +
            "ridotto a un cratere magnetico e a un odore di metallo bruciato.\n\n" +
            "Con la rotta dell'elicottero e le carte salvate dal bunker,\n" +
            "Sayid riconosce\n" +
            "un riferimento alla stazione che studia il tempo e l'energia dell'isola.\n\n" +
            "Ben si irrigidisce appena sente il nome.\n" +
            "'Se i mercenari trovano quel posto, l'isola e' perduta.'\n\n" +
            "Quale stazione DHARMA dovete raggiungere?",
            cap13Choices,
            "B",
            "L'Orchidea e' la stazione legata all'energia nascosta dell'isola."
        ));

        // CAPITOLO 16: LA MAPPA PER L'ORCHIDEA
        Level cap14 = new Level(
            "cap14_map",
            "La Mappa",
            "NEL VILLAGGIO DEGLI ALTRI\n\n" +
            "La fuga non basta piu'. Il cargo ha mandato uomini armati sull'isola.\n" +
            "Ben apre una stanza nascosta dietro una libreria e tira fuori una mappa DHARMA.\n\n" +
            "La linea porta a una serra abbandonata: L'ORCHIDEA.\n" +
            "Sotto quella copertura, dice Ben, c'e' qualcosa che non va aperto\n" +
            "a meno che non resti nessuna altra scelta.\n\n" +
            "Dalla radio arriva un ultimo avviso: l'elicottero puo' portare via pochi sopravvissuti.\n" +
            "Il cargo, intanto, e' una bomba in attesa.\n\n" +
            "Scrivi PRENDI per recuperare la mappa dell'Orchidea.",
            Arrays.asList("prendi", "prendi mappa", "raccogli", "ok", "si", "a"),
            "Prendi la mappa: l'Orchidea e' l'unico punto che Ben teme davvero."
        );
        cap14.setQuickAnswerLabel("PRENDI");
        chapters.add(cap14);

        // CAPITOLO 17: LA SERRA DELL'ORCHIDEA
        Map<String, String> cap15Choices = new HashMap<>();
        cap15Choices.put("A", "Entrare dalla porta principale");
        cap15Choices.put("B", "Cercare il livello sotterraneo");
        cap15Choices.put("C", "Aspettare il cargo");
        chapters.add(new Level(
            "cap15_runway",
            "L'Orchidea",
            "LA SERRA ABBANDONATA\n\n" +
            "La mappa porta a una serra piena di polvere e vasi morti.\n" +
            "Sembra un altro esperimento agricolo DHARMA, ma Ben non guarda le piante:\n" +
            "cerca un pannello nascosto nel pavimento.\n\n" +
            "Sopra di voi l'elicottero torna verso il cargo con poco carburante.\n" +
            "In lontananza, esplosioni scuotono la giungla.\n\n" +
            "La vera stazione e' sotto la serra.\n" +
            "Come procedi?",
            cap15Choices,
            "B",
            "L'Orchidea non e' la serra: il suo cuore e' nel livello sotterraneo."
        ));

        // CAPITOLO 18: LA CAMERA FREDDA - scena ad azione (scendi)
        chapters.add(new Level(
            "cap16_prep",
            "Sotto l'Orchidea",
            "IL LIVELLO NASCOSTO\n\n" +
            "L'ascensore scende sotto la serra e si apre su una camera gelida.\n" +
            "Vecchi macchinari DHARMA tremano attorno a una cavita' di pietra.\n\n" +
            "Ben sa esattamente dove andare.\n" +
            "Locke capisce troppo tardi che questo non e' un piano di fuga:\n" +
            "e' un modo per spostare l'isola prima che i mercenari la prendano.\n\n" +
            "Prima che i mercenari arrivino, devi aiutare Ben a raggiungere la camera della ruota.\n" +
            "Cosa fai? (SCENDI nella camera fredda)",
            Arrays.asList(
                "scendi", "scendi camera", "camera fredda",
                "entra", "entra camera", "ascensore",
                "vai giu", "vai giu'", "raggiungi camera"),
            "Scendi nella camera fredda: la ruota e' sotto l'Orchidea."
        ));

        // CAPITOLO 19: LA RUOTA - scena ad azione (gira)
        chapters.add(new Level(
            "cap17_escape",
            "La Ruota",
            "LA RUOTA CONGELATA\n\n" +
            "Dietro la parete di ghiaccio c'e' una ruota antica, incastrata nella pietra.\n" +
            "Ben appoggia le mani sul meccanismo.\n\n" +
            "Sopra di voi il cargo esplode.\n" +
            "L'elicottero resta sospeso sull'oceano, lontano dall'isola.\n" +
            "Il cielo diventa bianco, poi viola.\n\n" +
            "Ben sussurra: 'Chi muove l'isola non puo' tornare indietro.'\n\n" +
            "Hai solo pochi secondi. Cosa fai? (AIUTA Ben a girare la ruota)",
            Arrays.asList(
                "aiuta", "aiuta ben", "gira", "gira ruota", "ruota", "spingi",
                "muovi ruota", "attiva ruota", "aziona", "a"),
            "Aiuta Ben a girare la ruota: e' l'unico modo per proteggere l'isola."
        ));

        // CAPITOLO 20: L'ISOLA SI SPOSTA - FINALE
        Level cap18 = new Level(
            "cap18_freedom",
            "Luce Viola",
            "L'ISOLA SI SPOSTA\n\n" +
            "La ruota cede con un gemito metallico.\n" +
            "Una luce viola attraversa la giungla, la spiaggia, il villaggio degli Altri,\n" +
            "la Botola ormai implosa e la Roccia Nera nascosta tra gli alberi.\n\n" +
            "Per chi e' sull'elicottero, l'isola scompare dall'oceano in un lampo.\n" +
            "Per chi resta, il tempo si spezza e tutto ricomincia da un punto diverso.\n\n" +
            "Non e' una fuga semplice. E' la fine di un capitolo:\n" +
            "il cargo e' perduto, Ben e' fuori dall'isola, e i superstiti sono divisi.\n\n" +
            "Scrivi FINE per concludere.",
            Arrays.asList("fine", "finito", "ok", "si", "a"),
            "La quarta stagione finisce con l'isola che scompare. La storia no."
        );
        cap18.setQuickAnswerLabel("FINE");
        chapters.add(cap18);
        return chapters;
    }
}
