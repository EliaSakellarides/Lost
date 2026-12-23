package com.lost;

import com.lost.cards.LocalCardSource;
import com.lost.engine.GameEngine;
import com.lost.engine.Level;
import com.lost.graphics.PixelArtManager;
import com.lost.graphics.TextColorizer;
import com.lost.minigames.BlackjackGame;
import com.lost.minigames.MiniGameState;
import com.lost.model.Item;
import com.lost.records.GameRecord;
import com.lost.records.RecordRepository;
import com.lost.records.RecordService;
import com.lost.save.GameConverter;
import com.lost.save.GameSave;
import com.lost.save.GameState;
import com.lost.socket.DharmaRadioServer;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.Socket;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class SmokeTests {
    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) {
        run("alias carica riconosciuto", SmokeTests::testCaricaAliasWorks);
        run("immagine spiaggia", SmokeTests::testBeachImageExists);
        run("mappatura immagini capitoli", SmokeTests::testChapterImagesExist);
        run("timer dinamite", SmokeTests::testDynamiteTimerTriggersExplosion);
        run("enigma radio riparabile", SmokeTests::testRadioRepairPuzzle);
        run("scelte scritte (no A/B/C)", SmokeTests::testTypedChoiceAnswer);
        run("parole chiave delle scelte", SmokeTests::testChoiceKeywordMatching);
        run("movimento e dinamite alla botola", SmokeTests::testMovementAndDynamiteGating);
        run("minigioco a parole (esamina/direzione)", SmokeTests::testMiniGameTypedVerbs);
        run("blackjack offline si risolve", SmokeTests::testBlackjackOfflineResolves);
        run("pezzi radio consegnati davvero", SmokeTests::testRadioComponentsActuallyDelivered);
        run("dinamite esplosa non riutilizzabile", SmokeTests::testExplodedDynamiteIsConsumed);
        run("dinamite sprecata non blocca la botola", SmokeTests::testWastedDynamiteDoesNotSoftLock);
        run("partita completa a parole/verbi", SmokeTests::testFullPlaythroughTypedVerbs);
        run("salto minigioco avanza", SmokeTests::testMiniGameSkipAdvancesChapter);
        run("la scoperta accetta prendi", SmokeTests::testLaScopertaAcceptsBarePrendi);
        run("mappa ottenuta solo alla scoperta", SmokeTests::testMapAwardedOnlyAfterLaScoperta);
        run("giorno narrativo nello status", SmokeTests::testStatusDayTracksNarrativeDay);
        run("slot salvataggio sanitizzato", SmokeTests::testSaveSlotSanitization);
        run("record H2 migliori tempi", SmokeTests::testRecordServiceStoresBestTimes);
        run("save/load round-trip", SmokeTests::testSaveRoundTripPreservesState);
        run("radio DHARMA trasmette eventi", SmokeTests::testDharmaRadioBroadcast);
        run("mappa non persa con inventario pieno", SmokeTests::testMapNotLostWhenInventoryFull);
        run("caricamento normalizza save incoerente", SmokeTests::testLoadNormalizesInconsistentSave);
        run("comandi evidenziati nel testo", SmokeTests::testCommandsAreHighlighted);
        run("dinamite pulita dopo apertura botola", SmokeTests::testDynamiteStateClearedAfterHatch);

        System.out.println();
        System.out.println("Test superati: " + passed);
        System.out.println("Test falliti: " + failed);

        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void testCaricaAliasWorks() {
        GameEngine engine = new GameEngine();
        engine.getAudioManager().toggleMusic();
        engine.initializeGame("Jack");

        String response = engine.processCommand("carica");
        assertContains(response, "salvat");
    }

    private static void testBeachImageExists() {
        PixelArtManager manager = new PixelArtManager(800, 450);
        assertTrue(manager.hasImage("spiaggia"), "immagine non trovata per spiaggia");
    }

    private static void testChapterImagesExist() {
        PixelArtManager manager = new PixelArtManager(800, 450);
        String[] chapterKeys = {
            "cap1_firstnight",
            "cap2_survivors",
            "cap3_smoke",
            "cap4_caves",
            "cap5_hunt",
            "cap6_hatch",
            "cap7_blackrock",
            "cap8_openhatch",
            "cap9_swan",
            "cap10_henrygale",
            "cap11_others",
            "cap11_escape_others",
            "cap12_raft",
            "cap13_helicopter",
            "cap13_flashback",
            "cap14_map",
            "cap15_runway",
            "cap16_prep",
            "cap17_escape",
            "cap18_freedom"
        };

        for (String key : chapterKeys) {
            assertTrue(manager.hasImage(key), "immagine non trovata per " + key);
        }
    }

    private static void testDynamiteTimerTriggersExplosion() {
        GameEngine engine = new GameEngine();
        engine.getAudioManager().toggleMusic();
        engine.initializeGame("Kate");
        engine.getPlayer().addItem(new Item(
            "Dinamite",
            "ATTENZIONE: Altamente instabile!",
            true,
            Item.ItemType.STRUMENTO,
            1
        ));

        String activation = engine.processCommand("attiva dinamite");
        assertContains(activation, "HAI INNESCATO LA DINAMITE");

        for (int i = 0; i < 3; i++) {
            String interim = engine.processCommand("guarda");
            assertFalse(interim.contains("BOOM"), "la dinamite e' esplosa troppo presto");
            assertTrue(engine.isGameRunning(), "il gioco non dovrebbe essere finito ancora");
        }

        String boom = engine.processCommand("guarda");
        assertContains(boom, "BOOM");
        assertFalse(engine.isGameRunning(), "il gioco dovrebbe terminare dopo l'esplosione");
        assertTrue(engine.isGameOver(), "l'esplosione in mano deve essere game over");

        // A partita finita il comando carica deve restare disponibile
        String load = engine.processCommand("carica");
        assertFalse(load.contains("Sei morto"), "carica deve funzionare anche da morto");
        assertTrue(load.toLowerCase().contains("salvataggi"),
            "carica deve elencare i salvataggi a partita finita");
    }

    private static void testRadioRepairPuzzle() {
        GameEngine engine = new GameEngine();
        engine.getAudioManager().toggleMusic();
        engine.initializeGame("Sayid");

        engine.getPlayer().setCurrentRoom(engine.getAllRooms().get("giungla"));
        assertContains(engine.processCommand("prendi radio"), "Radio danneggiata");

        engine.getPlayer().setCurrentRoom(engine.getAllRooms().get("spiaggia"));
        assertContains(engine.processCommand("prendi cavo"), "Cavo antenna");

        engine.getPlayer().setCurrentRoom(engine.getAllRooms().get("botola"));
        assertContains(engine.processCommand("prendi batteria"), "Batteria DHARMA");
        assertContains(engine.processCommand("prendi fusibile"), "Fusibile");

        assertContains(engine.processCommand("usa batteria con radio"), "Alimentazione: OK");
        assertContains(engine.processCommand("usa cavo con radio"), "Antenna: OK");
        String repaired = engine.processCommand("usa fusibile con radio");
        assertContains(repaired, "Trasmettitore riparato");
        assertTrue(engine.isRadioRepaired(), "la radio dovrebbe risultare riparata");
        assertTrue(engine.getPlayer().hasItem("trasmettitore"), "trasmettitore mancante");

        String message = engine.processCommand("usa trasmettitore");
        assertContains(message, "Orchidea");
        assertTrue(engine.isRadioMessageReceived(), "messaggio radio non registrato");

        GameState serialized = GameConverter.fromJson(
            GameConverter.toJson(GameConverter.extractState(engine))
        );
        GameEngine restored = new GameEngine();
        restored.loadGameState(serialized);
        assertTrue(restored.isRadioRepaired(), "stato radio riparata non salvato");
        assertTrue(restored.isRadioMessageReceived(), "messaggio radio non salvato");
    }

    private static void testSaveRoundTripPreservesState() {
        GameEngine engine = new GameEngine();
        engine.getAudioManager().toggleMusic();
        engine.initializeGame("Sawyer");
        engine.forceStartFirstChapter();
        engine.processCommand("A");
        engine.getPlayer().addItem(new Item(
            "Bussola",
            "Una vecchia bussola.",
            true,
            Item.ItemType.STRUMENTO,
            -1
        ));

        GameState serialized = GameConverter.fromJson(
            GameConverter.toJson(GameConverter.extractState(engine))
        );

        GameEngine restored = new GameEngine();
        restored.loadGameState(serialized);

        assertEquals("Sawyer", restored.getPlayer().getName(), "nome giocatore");
        assertEquals(2, restored.getCurrentChapterNumber(), "numero capitolo");
        assertEquals("I Sopravvissuti", restored.getCurrentChapterTitle(), "titolo capitolo");
        assertTrue(restored.getPlayer().hasItem("Bussola"), "oggetto inventario mancante");
        assertTrue(restored.isLoadedFromSave(), "una partita caricata non deve valere per i record");
        assertFalse(engine.isLoadedFromSave(), "una partita nuova deve valere per i record");
    }

    private static void testChoiceKeywordMatching() {
        // Scelta semplice: la parola distintiva della scelta giusta viene accettata.
        Map<String, String> c1 = new LinkedHashMap<>();
        c1.put("A", "Accendere un fuoco");
        c1.put("B", "Costruire un riparo");
        c1.put("C", "Esplorare i dintorni");
        Level fuoco = new Level("t1", "T1", "?", c1, "A", "h");
        assertTrue(fuoco.checkAnswer("fuoco"), "parola chiave della scelta giusta");
        assertTrue(fuoco.checkAnswer("accendere un fuoco"), "testo completo della scelta giusta");
        assertTrue(fuoco.checkAnswer("a"), "lettera esatta come scorciatoia");
        assertFalse(fuoco.checkAnswer("riparo"), "parola di una scelta sbagliata");
        assertFalse(fuoco.checkAnswer("banana"), "parola non pertinente");

        // Caso ambiguo: "premere" e' in A e in B, quindi non basta; serve "pulsante".
        Map<String, String> c2 = new LinkedHashMap<>();
        c2.put("A", "Premere il pulsante");
        c2.put("B", "Non premere");
        c2.put("C", "Chiedere spiegazioni");
        Level pulsante = new Level("t2", "T2", "?", c2, "A", "h");
        assertTrue(pulsante.checkAnswer("pulsante"), "parola distintiva non ambigua");
        assertFalse(pulsante.checkAnswer("premere"), "parola ambigua condivisa con un'altra scelta");
        assertFalse(pulsante.checkAnswer("non premere"), "scelta sbagliata non deve passare");

        // Parole chiave extra esplicite (es. cap. Henry Gale).
        Map<String, String> c3 = new LinkedHashMap<>();
        c3.put("A", "Si, dice la verita'");
        c3.put("B", "No, sta mentendo");
        c3.put("C", "Non sei sicuro");
        Level gale = new Level("t3", "T3", "?", c3, "B", "h");
        gale.addChoiceKeywords("no", "mente", "bugia");
        assertTrue(gale.checkAnswer("no"), "parola chiave extra breve");
        assertTrue(gale.checkAnswer("mente"), "parola chiave extra");
        assertTrue(gale.checkAnswer("mentendo"), "parola distintiva della scelta giusta");
        assertFalse(gale.checkAnswer("verita"), "parola di una scelta sbagliata");
    }

    private static void testTypedChoiceAnswer() {
        GameEngine engine = new GameEngine();
        engine.getAudioManager().toggleMusic();
        engine.initializeGame("Hurley");
        String firstChapter = engine.forceStartFirstChapter();

        // Le scelte non si premono piu' con A/B/C: si scrivono.
        assertFalse(firstChapter.contains("Premi A, B o C"),
            "le scene non devono piu' chiedere di premere A, B o C");
        assertContains(firstChapter, "scrivi la tua scelta");

        // Una parola non pertinente vale come risposta sbagliata, ma il
        // suggerimento (che svelerebbe la soluzione) arriva solo dalla seconda.
        String wrong = engine.processCommand("banana");
        assertContains(wrong, "Non e' la scelta giusta");
        assertFalse(wrong.contains("Il fuoco tiene lontani"),
            "il primo errore non deve rivelare la soluzione");
        String wrongAgain = engine.processCommand("banana");
        assertContains(wrongAgain, "Il fuoco tiene lontani");
        assertEquals(1, engine.getCurrentChapterNumber(), "capitolo dopo risposta sbagliata");
        assertEquals("La Prima Notte", engine.getCurrentChapterTitle(), "titolo dopo risposta sbagliata");

        // Scrivendo una parola chiave della scelta giusta ("Accendere un fuoco") si avanza.
        String right = engine.processCommand("fuoco");
        assertContains(right, "CORRETTO");
        assertEquals(2, engine.getCurrentChapterNumber(), "capitolo dopo risposta corretta scritta");
    }

    private static void testDharmaRadioBroadcast() throws Exception {
        DharmaRadioServer.start();
        try (Socket socket = new Socket("localhost", 4815);
             BufferedReader in = new BufferedReader(
                 new InputStreamReader(socket.getInputStream()))) {

            // Le prime due righe sono il messaggio di benvenuto
            assertContains(in.readLine(), "RADIO DHARMA");
            in.readLine();

            // Diamo tempo al server di registrare il client, poi trasmettiamo
            Thread.sleep(100);
            DharmaRadioServer.broadcast("BOOM! La botola e' stata aperta con la dinamite.");

            String evento = in.readLine();
            assertContains(evento, "BOOM");
            assertContains(evento, "botola");
        }
    }

    private static void testLoadNormalizesInconsistentSave() {
        // Save "rotto": capitolo oltre la fine ma ancora in corso
        GameState rotto = new GameState();
        rotto.setPlayerName("Test");
        rotto.setCurrentChapter(999);
        rotto.setGameRunning(true);
        rotto.setGameWon(false);
        rotto.setDaysOnIsland(30);
        GameEngine engine = new GameEngine();
        engine.getAudioManager().toggleMusic();
        engine.loadGameState(rotto);
        assertFalse(engine.isGameRunning(), "stato incoerente: gameRunning va normalizzato a false");
        assertTrue(engine.isGameWon(), "stato incoerente: gameWon va normalizzato a true");
        assertEquals(engine.getTotalChapters(), engine.getCurrentChapterNumber(),
            "capitolo oltre la fine clampato all'ultimo");

        // Controprova: un save normale a meta' partita NON deve essere alterato
        GameState valido = new GameState();
        valido.setPlayerName("Mid");
        valido.setCurrentChapter(5);
        valido.setGameRunning(true);
        valido.setGameWon(false);
        valido.setDaysOnIsland(8);
        GameEngine engine2 = new GameEngine();
        engine2.getAudioManager().toggleMusic();
        engine2.loadGameState(valido);
        assertTrue(engine2.isGameRunning(), "save valido deve restare in corso");
        assertFalse(engine2.isGameWon(), "save valido non deve risultare vinto");
    }

    private static void testDynamiteStateClearedAfterHatch() {
        GameEngine engine = newStartedEngine("Locke");
        answerAndContinue(engine, "A");
        answerAndContinue(engine, "A");
        answerAndContinue(engine, "B");
        answerAndContinue(engine, "C");
        assertContains(engine.processCommand("A"), "MINI GIOCO");
        assertContains(engine.processCommand("salta"), "saltato");
        engine.processCommand("avanti");
        answerAndContinue(engine, "C");
        assertContains(engine.processCommand("apri cassa"), "DINAMITE");
        engine.processCommand("prendi dinamite");
        engine.processCommand("avanti");
        assertContains(engine.processCommand("usa dinamite"), "APERTA");
        assertFalse(engine.isDynamiteActive(), "stato dinamite azzerato dopo l'apertura");
        assertEquals(0, engine.getDynamiteTimer(), "timer dinamite azzerato");
        // Nessun BOOM fantasma nei turni successivi
        for (int i = 0; i < 6; i++) {
            assertFalse(engine.processCommand("guarda").contains("BOOM"), "nessun secondo BOOM");
        }
        assertTrue(engine.isGameRunning(), "il gioco prosegue, niente morte fantasma");
    }

    private static void testMapNotLostWhenInventoryFull() {
        GameEngine engine = newStartedEngine("Desmond");
        advanceToLaScoperta(engine);
        assertEquals("La Mappa", engine.getCurrentChapterTitle(), "capitolo prima della mappa");

        // Riempio l'inventario a 10 oggetti
        while (engine.getPlayer().getInventory().size() < 10) {
            engine.getPlayer().addItem(new Item(
                "Zavorra" + engine.getPlayer().getInventory().size(),
                "riempitivo", true, Item.ItemType.GENERICO, -1));
        }

        // Con l'inventario pieno la mappa NON va presa e il capitolo NON avanza
        String pieno = engine.processCommand("prendi");
        assertContains(pieno, "mani piene");
        assertEquals("La Mappa", engine.getCurrentChapterTitle(), "il capitolo non deve avanzare");
        assertFalse(engine.getPlayer().hasItem("Mappa dell'Orchidea"), "mappa non deve essere presa");

        // Dopo aver liberato spazio, la mappa si recupera e il capitolo avanza
        engine.processCommand("lascia Zavorra9");
        assertContains(engine.processCommand("prendi"), "recuperato la mappa");
        assertTrue(engine.getPlayer().hasItem("Mappa dell'Orchidea"), "mappa recuperata");
        assertEquals("L'Orchidea", engine.getCurrentChapterTitle(), "capitolo avanzato");
    }

    private static void testMovementAndDynamiteGating() {
        GameEngine engine = newStartedEngine("Locke");
        answerAndContinue(engine, "A");
        answerAndContinue(engine, "A");
        answerAndContinue(engine, "B");
        answerAndContinue(engine, "C");
        assertContains(engine.processCommand("A"), "MINI GIOCO");
        assertContains(engine.processCommand("salta"), "saltato");
        engine.processCommand("avanti");
        answerAndContinue(engine, "C");

        // cap7: ispezionare la cassa (verbo) rivela la dinamite ma NON la raccoglie
        assertContains(engine.processCommand("ispeziona cassa"), "DINAMITE");
        engine.processCommand("avanti");
        assertEquals("Aprire la Botola", engine.getCurrentChapterTitle(), "capitolo botola");

        // senza esplosivo la botola non si apre
        String senzaEsplosivo = engine.processCommand("usa dinamite");
        assertContains(senzaEsplosivo, "Non avete esplosivi");
        assertEquals("Aprire la Botola", engine.getCurrentChapterTitle(), "il capitolo non deve avanzare");

        // si torna alla Roccia Nera a piedi e si rimedia
        assertContains(engine.processCommand("vai ovest"), "Giungla");
        assertEquals("giungla", engine.getCurrentSceneImageKey(), "esplorando si vede la stanza");
        assertContains(engine.processCommand("ovest"), "Roccia Nera");
        assertContains(engine.processCommand("prendi dinamite"), "Dinamite");
        assertEquals("scoperta_dinamite", engine.getCurrentSceneImageKey(), "immagine evento dinamite");

        // la dinamite va usata alla botola, non altrove
        assertContains(engine.processCommand("usa dinamite"), "BOTOLA");

        assertContains(engine.processCommand("vai est"), "Giungla");
        assertContains(engine.processCommand("vai est"), "Botola");
        assertContains(engine.processCommand("usa dinamite"), "APERTA");
        engine.processCommand("avanti");
        assertEquals("La Stazione Il Cigno", engine.getCurrentChapterTitle(), "capitolo dopo la botola");
        assertFalse(engine.getPlayer().hasItem("dinamite"), "la dinamite va consumata");
    }

    private static void testFullPlaythroughTypedVerbs() {
        GameEngine engine = newStartedEngine("Jack");
        advanceToLaScoperta(engine); // cap14 "La Mappa"

        // cap14: raccogli la mappa
        assertContains(engine.processCommand("prendi"), "recuperato la mappa");
        engine.processCommand("avanti");

        // cap15: scelta scritta a elenco
        assertContains(engine.processCommand("sotterraneo"), "CORRETTO");
        engine.processCommand("avanti");

        // cap16: scena ad azione -> scendi sotto l'Orchidea
        assertContains(engine.processCommand("scendi"), "CORRETTO");
        engine.processCommand("avanti");

        // cap17: scena ad azione -> gira la ruota
        assertContains(engine.processCommand("gira ruota"), "CORRETTO");
        engine.processCommand("avanti");

        // cap18: finale -> fine
        engine.processCommand("fine");
        assertTrue(engine.isGameWon(), "la partita completata a parole deve risultare vinta");
    }

    private static void testMiniGameTypedVerbs() {
        GameEngine engine = new GameEngine();
        engine.getAudioManager().toggleMusic();
        engine.initializeGame("Jack");
        engine.forceStartFirstChapter();

        // Si avanza scrivendo le parole chiave delle scelte, non premendo A/B/C.
        answerAndContinue(engine, "fuoco");     // cap1: Accendere un fuoco
        answerAndContinue(engine, "48");        // cap2: 48
        answerAndContinue(engine, "immobile");  // cap3: Resta immobile
        answerAndContinue(engine, "dividere");  // cap4: Dividere il gruppo

        // cap5: la risposta giusta avvia il minigioco.
        String start = engine.processCommand("cacciare");
        assertContains(start, "MINI GIOCO");
        assertTrue(engine.hasMiniGameActive(), "minigioco attivo");

        // Il minigioco si gioca scrivendo i verbi (esamina/direzione), non A/B/C,
        // e dura quattro fasi: ogni indizio indica la direzione della fase.
        String clue = engine.processCommand("esamina");
        assertContains(clue, "NORD");

        String[] fasi = {"nord", "est", "sud", "ovest"};
        String esito = "";
        for (String direzione : fasi) {
            engine.processCommand("esamina");
            engine.processCommand("direzione");
            esito = engine.processCommand(direzione);
        }
        assertContains(esito, "PRESO");

        engine.processCommand("avanti");
        assertEquals(6, engine.getCurrentChapterNumber(), "capitolo dopo minigioco vinto a parole");
    }

    private static void testMiniGameSkipAdvancesChapter() {
        GameEngine engine = new GameEngine();
        engine.getAudioManager().toggleMusic();
        engine.initializeGame("Locke");
        engine.forceStartFirstChapter();

        answerAndContinue(engine, "A");
        answerAndContinue(engine, "A");
        answerAndContinue(engine, "B");
        answerAndContinue(engine, "C");

        String miniGameStart = engine.processCommand("A");
        assertContains(miniGameStart, "MINI GIOCO");
        assertTrue(engine.hasMiniGameActive(), "il minigioco dovrebbe essere attivo");

        String skipped = engine.processCommand("salta");
        assertContains(skipped, "saltato");
        assertFalse(engine.hasMiniGameActive(), "il minigioco dovrebbe essere chiuso");
        assertEquals(6, engine.getCurrentChapterNumber(), "capitolo dopo salto minigioco");
        assertEquals("La Botola", engine.getCurrentChapterTitle(), "titolo dopo salto minigioco");
    }

    private static void testLaScopertaAcceptsBarePrendi() {
        GameEngine engine = newStartedEngine("Desmond");
        advanceToLaScoperta(engine);

        assertEquals("La Mappa", engine.getCurrentChapterTitle(), "capitolo prima di prendi");

        String wrong = engine.processCommand("banana");
        assertFalse(wrong.contains("CORRETTO"),
            "una risposta senza senso non deve superare il capitolo");

        // Anche "prendi mappa" (con target) deve raccogliere, non dare "sbagliata"
        assertContains(engine.processCommand("prendi mappa"), "Hai recuperato la mappa");
        assertTrue(engine.getPlayer().hasItem("Mappa dell'Orchidea"), "mappa presa con 'prendi mappa'");
        assertEquals("L'Orchidea", engine.getCurrentChapterTitle(), "capitolo dopo La Mappa");
    }

    private static void testMapAwardedOnlyAfterLaScoperta() {
        GameEngine engine = newStartedEngine("Charlie");
        advanceToFlashback(engine);

        assertEquals("Coordinate DHARMA", engine.getCurrentChapterTitle(), "capitolo coordinate");
        assertFalse(engine.getPlayer().hasItem("Mappa dell'Orchidea"), "mappa ottenuta troppo presto");

        answerAndContinue(engine, "Orchidea");
        assertEquals("La Mappa", engine.getCurrentChapterTitle(), "capitolo mappa");
        assertFalse(engine.getPlayer().hasItem("Mappa dell'Orchidea"), "mappa ottenuta prima di prenderla");

        assertContains(engine.processCommand("prendi"), "Hai recuperato la mappa");
        assertTrue(engine.getPlayer().hasItem("Mappa dell'Orchidea"), "mappa non ottenuta alla scoperta");
    }

    private static void testStatusDayTracksNarrativeDay() {
        GameEngine engine = newStartedEngine("Sun");

        answerAndContinue(engine, "A");
        answerAndContinue(engine, "A");
        answerAndContinue(engine, "B");
        assertEquals("Le Grotte", engine.getCurrentChapterTitle(), "capitolo giorno 3");
        assertEquals(3, engine.getPlayer().getDaysOnIsland(), "giorno grotte");
        assertContains(engine.processCommand("stato"), "Giorno 3");

        answerAndContinue(engine, "C");
        assertEquals("La Caccia", engine.getCurrentChapterTitle(), "capitolo giorno 5");
        assertEquals(5, engine.getPlayer().getDaysOnIsland(), "giorno caccia");
        assertContains(engine.processCommand("stato"), "Giorno 5");

        assertContains(engine.processCommand("A"), "MINI GIOCO");
        assertContains(engine.processCommand("salta"), "saltato");
        engine.processCommand("avanti");
        assertEquals("La Botola", engine.getCurrentChapterTitle(), "capitolo giorno 8");
        assertEquals(8, engine.getPlayer().getDaysOnIsland(), "giorno botola");
        assertContains(engine.processCommand("stato"), "Giorno 8");
    }

    private static void testSaveSlotSanitization() {
        assertEquals("fake_h2", GameSave.sanitizeSlotName("../../fake h2"), "slot traversal");
        assertEquals("", GameSave.sanitizeSlotName(""), "slot vuoto");
    }

    private static void testRecordServiceStoresBestTimes() {
        String dbName = "lost_smoke_" + System.nanoTime();
        RecordService service = new RecordService(
            new RecordRepository("jdbc:h2:mem:" + dbName + ";DB_CLOSE_DELAY=-1")
        );

        service.saveCompletion("Jack", 120_000);
        service.saveCompletion("Kate", 80_000);
        service.saveCompletion("Hurley", 150_000);

        List<GameRecord> records = service.getBestRecords(2);

        assertEquals(2, records.size(), "numero record");
        assertEquals("Kate", records.get(0).getPlayerName(), "primo record");
        assertEquals("Jack", records.get(1).getPlayerName(), "secondo record");
        assertEquals("01:20", records.get(0).getFormattedTime(), "tempo formattato");
    }

    private static void answerAndContinue(GameEngine engine, String answer) {
        String response = engine.processCommand(answer);
        assertContains(response, "CORRETTO");
        // Se la risposta avvia un minigioco (es. il blackjack del cap4), lo saltiamo
        // per proseguire la storia: i singoli minigiochi hanno test dedicati.
        if (engine.hasMiniGameActive()) {
            engine.processCommand("salta");
        }
        engine.processCommand("avanti");
    }

    // Sprecare l'unica carica prima del capitolo 7 non deve rendere la botola
    // insuperabile: la stiva della Roccia Nera ne mette a disposizione un'altra.
    private static void testWastedDynamiteDoesNotSoftLock() {
        GameEngine engine = newStartedEngine("Hurley");
        engine.processCommand("vai nord");
        engine.processCommand("vai ovest");
        engine.processCommand("prendi dinamite");
        engine.processCommand("attiva dinamite");
        engine.processCommand("lascia dinamite");
        for (int turno = 0; turno < 8; turno++) {
            engine.processCommand("guarda");
        }
        assertContains(engine.processCommand("prendi dinamite"), "Non vedo");

        // Si gioca fino alla Roccia Nera: la cassa deve offrire una nuova carica.
        answerAndContinue(engine, "A");
        answerAndContinue(engine, "A");
        answerAndContinue(engine, "B");
        answerAndContinue(engine, "C");
        assertContains(engine.processCommand("A"), "MINI GIOCO");
        engine.processCommand("salta");
        engine.processCommand("avanti");
        answerAndContinue(engine, "C");
        assertContains(engine.processCommand("apri cassa"), "DINAMITE");
        assertContains(engine.processCommand("prendi dinamite"), "Dinamite");
        engine.processCommand("avanti");
        assertContains(engine.processCommand("usa dinamite"), "APERTA");
    }

    // Una carica lasciata a terra ed esplosa deve bruciare: altrimenti si
    // potrebbe raccogliere la stessa dinamite all'infinito.
    private static void testExplodedDynamiteIsConsumed() {
        GameEngine engine = newStartedEngine("Locke");
        engine.processCommand("vai nord");
        engine.processCommand("vai ovest");
        assertContains(engine.processCommand("prendi dinamite"), "Dinamite");
        assertContains(engine.processCommand("attiva dinamite"), "INNESCATO");
        assertContains(engine.processCommand("lascia dinamite"), "Dinamite");

        boolean esplosa = false;
        for (int turno = 0; turno < 8 && !esplosa; turno++) {
            esplosa = engine.processCommand("guarda").contains("BOOM");
        }
        assertTrue(esplosa, "la dinamite lasciata a terra deve esplodere");
        assertContains(engine.processCommand("prendi dinamite"), "Non vedo");
    }

    // Il Cigno deve consegnare i pezzi mancanti anche se il giocatore ha gia'
    // raccolto la radio da solo nella giungla: il testo non deve promettere
    // oggetti che non finiscono nell'inventario.
    private static void testRadioComponentsActuallyDelivered() {
        GameEngine engine = newStartedEngine("Sayid");

        // Raccolgo la radio prima che la storia me la dia.
        engine.processCommand("vai nord");
        assertContains(engine.processCommand("prendi radio"), "Radio danneggiata");
        engine.processCommand("vai sud");

        advanceToSwan(engine);
        engine.processCommand("premi pulsante");

        for (String pezzo : new String[]{"Radio danneggiata", "Batteria DHARMA", "Cavo antenna", "Fusibile"}) {
            assertTrue(engine.getPlayer().hasItem(pezzo), "pezzo radio mancante: " + pezzo);
        }
    }

    // Porta la partita fino al superamento del capitolo 9 (La Stazione Il Cigno).
    private static void advanceToSwan(GameEngine engine) {
        answerAndContinue(engine, "A");
        answerAndContinue(engine, "A");
        answerAndContinue(engine, "B");
        answerAndContinue(engine, "C");
        assertContains(engine.processCommand("A"), "MINI GIOCO");
        assertContains(engine.processCommand("salta"), "saltato");
        engine.processCommand("avanti");
        answerAndContinue(engine, "C");
        assertContains(engine.processCommand("apri cassa"), "DINAMITE");
        engine.processCommand("prendi dinamite");
        engine.processCommand("avanti");
        assertContains(engine.processCommand("usa dinamite"), "APERTA");
        engine.processCommand("avanti");
    }

    private static void testCommandsAreHighlighted() {
        String green = "<span style=\"color:#66FF66\">";
        assertContains(TextColorizer.colorize("Scrivi 'usa dinamite' qui."), green + "usa dinamite</span>");
        assertContains(TextColorizer.colorize("Cosa fai? (SCENDI nella camera)"), green + "SCENDI</span>");
        assertContains(TextColorizer.colorize("  - Accendere un fuoco"), green + "Accendere un fuoco</span>");
        assertFalse(TextColorizer.colorize("Locke: 'Quella non e' qui per caso.'").contains(green),
            "i dialoghi non sono comandi");
        assertFalse(TextColorizer.colorize("Ti sposti verso NORD...").contains(green),
            "le maiuscole fuori dalle richieste non sono comandi");
    }

    private static void testBlackjackOfflineResolves() {
        BlackjackGame game = new BlackjackGame(new LocalCardSource());
        game.reset();
        assertFalse(game.isOnline(), "in test il blackjack usa il mazzo locale");
        // Mi fermo subito: la mano deve risolversi (vinta o persa), senza errori.
        game.handleTextInput("stai");
        MiniGameState state = game.getState();
        assertTrue(state == MiniGameState.WON || state == MiniGameState.LOST,
            "la mano di blackjack deve concludersi");
    }

    private static GameEngine newStartedEngine(String playerName) {
        GameEngine engine = new GameEngine();
        engine.getAudioManager().toggleMusic();
        engine.initializeGame(playerName);
        engine.forceStartFirstChapter();
        return engine;
    }

    private static void advanceToFlashback(GameEngine engine) {
        answerAndContinue(engine, "A");
        answerAndContinue(engine, "A");
        answerAndContinue(engine, "B");
        answerAndContinue(engine, "C");

        assertContains(engine.processCommand("A"), "MINI GIOCO");
        assertContains(engine.processCommand("salta"), "saltato");
        engine.processCommand("avanti");

        answerAndContinue(engine, "C");

        // cap7: aprire la cassa rivela la dinamite, va raccolta prima di proseguire
        assertContains(engine.processCommand("apri cassa"), "DINAMITE");
        assertContains(engine.processCommand("prendi dinamite"), "Dinamite");
        engine.processCommand("avanti");

        // cap8: la botola si apre solo usando davvero la dinamite
        assertContains(engine.processCommand("usa dinamite"), "APERTA");
        engine.processCommand("avanti");

        answerAndContinue(engine, "premi pulsante"); // cap9: azione (sblocca i pezzi radio)
        answerAndContinue(engine, "B");              // cap10: il prigioniero
        answerAndContinue(engine, "C");              // cap11: gli altri
        answerAndContinue(engine, "B");              // cap11: la fuga
        repairRadioAndAdvance(engine);               // cap12: enigma radio (cargo)
        answerAndContinue(engine, "controlla rotta");// cap13: elicottero
    }

    // Capitolo del Cargo: ripara il trasmettitore con i pezzi del Cigno e ascolta.
    private static void repairRadioAndAdvance(GameEngine engine) {
        engine.processCommand("usa batteria");
        engine.processCommand("usa cavo");
        assertContains(engine.processCommand("usa fusibile"), "Trasmettitore riparato");
        assertContains(engine.processCommand("usa radio"), "AVANTI");
        engine.processCommand("avanti");
    }

    private static void advanceToLaScoperta(GameEngine engine) {
        advanceToFlashback(engine);
        answerAndContinue(engine, "Orchidea");
    }

    private static void run(String name, CheckedTest test) {
        try {
            test.run();
            passed++;
            System.out.println("[OK] " + name);
        } catch (AssertionError | RuntimeException e) {
            failed++;
            System.out.println("[FAIL] " + name + " -> " + e.getMessage());
        } catch (Exception e) {
            failed++;
            System.out.println("[FAIL] " + name + " -> " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private static void assertContains(String text, String expected) {
        if (text == null || !text.contains(expected)) {
            throw new AssertionError("atteso frammento: " + expected + " | ricevuto: " + text);
        }
    }

    private static void assertEquals(Object expected, Object actual, String label) {
        if ((expected == null && actual != null) || (expected != null && !expected.equals(actual))) {
            throw new AssertionError(label + " atteso=" + expected + " attuale=" + actual);
        }
    }

    private static void assertTrue(boolean value, String message) {
        if (!value) {
            throw new AssertionError(message);
        }
    }

    private static void assertFalse(boolean value, String message) {
        if (value) {
            throw new AssertionError(message);
        }
    }

    @FunctionalInterface
    private interface CheckedTest {
        void run() throws Exception;
    }
}
