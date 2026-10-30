package com.lost.engine;

import com.lost.model.*;
import com.lost.audio.AudioManager;
import com.lost.minigames.*;
import com.lost.save.GameState;
import com.lost.save.GameSave;
import com.lost.save.GameSaveInstance;
import com.lost.save.ItemData;
import com.lost.socket.DharmaRadioServer;
import java.util.*;

/**
 * Motore di gioco principale per Lost
 * Gestisce la storia, i capitoli e le interazioni
 */
public class GameEngine {
    private Player player;
    private Map<String, Room> allRooms;
    private Room startRoom;
    private boolean gameRunning;
    private boolean gameWon;
    private boolean playerDead;
    private boolean loadedFromSave;

    // Immagine-evento: sostituisce temporaneamente quella del capitolo
    private String eventImageKey;
    private List<String> gameLog;

    // Modalità narrativa LOST
    private boolean narrativeMode;
    private List<Level> storyChapters;
    private int currentChapter;
    private boolean currentChapterCompleted;
    /** Risposte sbagliate date al capitolo corrente: il suggerimento arriva solo dopo la prima. */
    private int wrongAnswersThisChapter;
    private boolean currentChapterStarted;

    // Audio manager
    private AudioManager audioManager;

    // Parser comandi con alias
    private final CommandParser commandParser;

    // TIMER per eventi temporizzati (stile guida Colombini)
    private int dynamiteTimer = 0;          // Dinamite attivata
    private boolean dynamiteActive = false;

    // Variabili di stato per eventi (v1...v9 dalla guida)
    private boolean blackRockExplored = false;
    /** Enigma della radio del cockpit: stato e logica dei componenti DHARMA. */
    private final RadioPuzzle radioPuzzle = new RadioPuzzle();

    // Mini giochi
    private MiniGame activeMiniGame;
    private Map<String, MiniGame> miniGames;
    private boolean miniGameIntroShown;

    /** Crea il motore di gioco con stato vuoto e mini giochi registrati. */
    public GameEngine() {
        this.allRooms = new HashMap<>();
        this.gameLog = new ArrayList<>();
        this.gameRunning = false;
        this.gameWon = false;
        this.narrativeMode = true;
        this.storyChapters = new ArrayList<>();
        this.currentChapter = 0;
        this.currentChapterCompleted = false;
        this.currentChapterStarted = false;
        this.audioManager = new AudioManager();
        this.commandParser = new CommandParser();
        this.activeMiniGame = null;
        this.miniGameIntroShown = false;
        this.miniGames = new HashMap<>();
        miniGames.put("jungle_tracking", new JungleTrackingGame());
        // Nel gioco (GUI) il blackjack consuma la Deck of Cards API; in modalita'
        // headless (test) usa il mazzo locale, cosi' i test non dipendono dalla rete.
        boolean offlineCards = java.awt.GraphicsEnvironment.isHeadless()
            || Boolean.getBoolean("lost.cards.offline");
        miniGames.put("blackjack", offlineCards
            ? new BlackjackGame(new com.lost.cards.LocalCardSource())
            : new BlackjackGame());
    }

    /**
     * Inizializza una nuova partita: crea il mondo, i capitoli
     * e posiziona il giocatore sulla spiaggia.
     * @param playerName nome del giocatore
     */
    public void initializeGame(String playerName) {
        player = new Player(playerName);
        createWorld();
        createStoryChapters();
        player.setCurrentRoom(startRoom);
        gameRunning = true;

        addLog("═══════════════════════════════════════════════════");
        addLog("   OCEANIC FLIGHT 815 - GIORNO 1");
        addLog("═══════════════════════════════════════════════════");
        addLog("");
        addLog("Sei vivo, " + playerName + ". Non tutti lo sono.");
        addLog("");
        addLog("Il mondo sa che siamo spariti.");
        addLog("L'aereo si e' spezzato sopra quest'isola.");
        addLog("Nessuno sa davvero dove cercarci.");
        addLog("");
        addLog("Devi solo resistere.");
        addLog("═══════════════════════════════════════════════════");
    }

    private void createStoryChapters() {
        storyChapters = StoryFactory.buildChapters(player.getName());
    }

    /** Conclude il capitolo corrente e passa al successivo. */
    private void advanceChapter() {
        currentChapter++;
        currentChapterCompleted = true;
        currentChapterStarted = false;
        wrongAnswersThisChapter = 0;
    }

    private void createWorld() {
        allRooms = WorldFactory.buildWorld();
        startRoom = allRooms.get("spiaggia");
    }

    /**
     * Processa un comando testuale del giocatore e restituisce
     * il testo di risposta da mostrare nella GUI.
     * Delega al mini gioco attivo se presente, altrimenti
     * parsa il comando tramite {@link CommandParser}.
     * @param command input testuale del giocatore
     * @return testo di risposta da mostrare al giocatore
     */
    public String processCommand(String command) {
        if (!gameRunning) {
            // A partita finita resta possibile caricare un salvataggio.
            CommandParser.ParsedCommand endParsed =
                commandParser.parse(command == null ? "" : command.trim().toLowerCase());
            if (endParsed.getType() == CommandType.CARICA_PARTITA) {
                String slot = endParsed.getTarget();
                return slot.isEmpty() ? listSaves() : loadGame(slot);
            }
            if (gameWon) {
                return "Hai gia' completato l'avventura su LOST.\n" +
                       "Usa 'carica [nome]' per riprendere un salvataggio.";
            }
            if (isGameOver()) {
                return "Sei morto. Inizia una nuova partita o usa 'carica [nome]'.";
            }
            return "Il gioco e' terminato!";
        }

        if (command == null) {
            command = "";
        }

        // Se c'è un mini gioco attivo, delega l'input
        if (activeMiniGame != null) {
            return finalizeTurn(processMiniGameInput(command.trim()), true);
        }

        String cmd = command.trim().toLowerCase();
        String response;
        boolean advanceTurn = false;

        // Modalità narrativa
        if (narrativeMode) {
            // Comando speciale: mostra tutti gli alias
            if (cmd.equals("alias") || cmd.equals("aliases") || cmd.equals("sinonimi")) {
                return commandParser.getAliasHelpText();
            }

            // Parsing con alias
            CommandParser.ParsedCommand parsed = commandParser.parse(cmd);
            String target = parsed.getTarget();

            switch (parsed.getType()) {
                case AVANTI:
                    response = startNextChapter();
                    advanceTurn = true;
                    break;

                case VAI:
                    response = movePlayer(target);
                    advanceTurn = true;
                    break;

                case RISPONDI:
                    if (target.isEmpty()) {
                        return "Devi scrivere una risposta!";
                    }
                    response = answerChapter(target);
                    advanceTurn = true;
                    break;

                case SCEGLI:
                    if (target.isEmpty()) {
                        return "Devi scrivere cosa scegli!";
                    }
                    response = answerChapter(target);
                    advanceTurn = true;
                    break;

                case PRENDI:
                    if (isCurrentChapter("cap14_map")) {
                        // Al capitolo della scoperta qualunque "prendi [...]" raccoglie la mappa
                        response = answerChapter("prendi");
                        advanceTurn = true;
                        break;
                    }
                    if (target.isEmpty()) {
                        return "Cosa vuoi prendere?";
                    }
                    response = takeItemFromRoom(target);
                    advanceTurn = true;
                    break;

                case LASCIA:
                    response = dropItem(target);
                    advanceTurn = true;
                    break;

                case GUARDA:
                    // Alla Roccia Nera ispezionare la cassa e' l'azione chiave:
                    // rivela la dinamite proprio come aveva avvertito Rousseau.
                    if (isCurrentChapter("cap7_blackrock") && mentionsCrate(target)) {
                        response = answerChapter("ispeziona cassa");
                        advanceTurn = true;
                        break;
                    }
                    response = lookAt(target);
                    advanceTurn = true;
                    break;

                case MANGIA:
                    response = eatOrDrink(target);
                    advanceTurn = true;
                    break;

                case ATTIVA:
                    response = activateItem(target);
                    advanceTurn = true;
                    break;

                case USA:
                    if (target.isEmpty()) {
                        return " Cosa vuoi usare?";
                    }
                    response = useItem(target);
                    advanceTurn = true;
                    break;

                case INVENTARIO:
                    return player.getInventoryString();

                case STATO:
                    return player.getStatus();

                case AIUTO:
                    return getHelpText();

                case MAPPA:
                    return "##MAPPA##";

                case SALVA:
                    return saveGame(target.isEmpty() ? "salvataggio1" : target);

                case CARICA_PARTITA:
                    if (target.isEmpty()) {
                        return listSaves();
                    }
                    return loadGame(target);

                case SCONOSCIUTO:
                default:
                    // Azioni palesemente impossibili (volare, parlare con un albero):
                    // meritano una battuta, non un "risposta sbagliata".
                    String ironic = findIronicResponse(cmd);
                    if (ironic != null) {
                        return ironic;
                    }
                    // Durante un capitolo l'input non riconosciuto vale come
                    // risposta: si gioca scrivendo la propria scelta.
                    if (currentChapter < storyChapters.size()) {
                        response = answerChapter(cmd);
                        advanceTurn = true;
                        break;
                    }
                    return getIronicResponse(cmd) +
                           "\nScrivi la tua risposta, oppure 'aiuto' per i comandi.";
            }

            return finalizeTurn(response, advanceTurn);
        }

        return "Comando non riconosciuto. Scrivi 'aiuto' per i comandi.";
    }

    private String freeAnswerPrompt(Level chapter) {
        String quick = chapter.getQuickAnswerLabel();
        if (quick != null) {
            return "Scrivi '" + quick.toLowerCase() + "' e premi INVIO per continuare.";
        }
        return "Scrivi la tua risposta nella casella di testo in basso e premi INVIO.";
    }

    /**
     * Forza l'avvio del primo capitolo. Usato dalla GUI dopo l'intro.
     * @return testo del primo capitolo
     */
    public String forceStartFirstChapter() {
        currentChapterStarted = false;
        currentChapterCompleted = false;
        return startNextChapter();
    }

    private String startNextChapter() {
        // Tornando alla storia si torna all'immagine del capitolo
        eventImageKey = null;

        if (currentChapterStarted && !currentChapterCompleted && currentChapter < storyChapters.size()) {
            updatePlayerDayByChapter(currentChapter);
            return formatChapterDisplay(storyChapters.get(currentChapter), true);
        }

        if (currentChapter >= storyChapters.size()) {
            // La vittoria viene gestita in answerChapter/endMiniGame
            return "Hai gia' completato l'avventura su LOST.";
        }

        Level chapter = storyChapters.get(currentChapter);
        currentChapterCompleted = false;
        currentChapterStarted = true;

        updateRoomByChapter(currentChapter);

        DharmaRadioServer.broadcast("CAP. " + (currentChapter + 1) + "/" +
            storyChapters.size() + " - " + chapter.getTitle());

        String msg = formatChapterDisplay(chapter, true);
        addLog(msg);
        return msg;
    }

    /**
     * Compone la schermata di un capitolo: intestazione opzionale,
     * testo narrativo e riga delle scelte (o istruzioni di risposta).
     * @param chapter capitolo da mostrare
     * @param withHeader true per includere "CAP. N/M: Titolo"
     * @return testo pronto per la visualizzazione
     */
    private String formatChapterDisplay(Level chapter, boolean withHeader) {
        StringBuilder msg = new StringBuilder();
        if (withHeader) {
            msg.append("CAP. ").append(currentChapter + 1).append("/")
               .append(storyChapters.size()).append(": ")
               .append(chapter.getTitle()).append("\n\n");
        }
        msg.append(chapter.getPrompt()).append("\n\n");

        if (chapter.hasChoices()) {
            Map<String, String> choices = chapter.getChoices();
            msg.append("Cosa fai? (scrivi la tua scelta)\n");
            for (String letter : new String[]{"A", "B", "C"}) {
                if (choices.containsKey(letter)) {
                    msg.append("  - ").append(choices.get(letter)).append("\n");
                }
            }
        } else {
            msg.append(freeAnswerPrompt(chapter));
        }
        return msg.toString();
    }

    private String answerChapter(String answer) {
        if (currentChapter >= storyChapters.size()) {
            return "Hai già completato il gioco!";
        }

        Level chapter = storyChapters.get(currentChapter);

        // Il Cargo e' una scena ad azione: si supera riparando e usando il
        // trasmettitore (enigma radio), non con una risposta a parole.
        if ("cap12_raft".equals(chapter.getKey())) {
            return useRadioAtCargo();
        }

        boolean correct = chapter.checkAnswer(answer);

        if (correct) {
            // L'apertura della botola e' un'azione: richiede davvero la dinamite
            if ("cap8_openhatch".equals(chapter.getKey())) {
                return useDynamiteOnHatch();
            }

            String success = "CORRETTO!\n\n";

            if ("cap3_smoke".equals(chapter.getKey())) {
                success += "Resti immobile. Il fumo nero ti gira intorno, vicinissimo.\n" +
                           "Per un attimo sembra sul punto di colpirti.\n" +
                           "Poi, senza spiegazione, si ritira tra gli alberi.\n\n";
            }

            // Se il capitolo ha un mini gioco, avvialo PRIMA di avanzare
            if (chapter.hasMiniGame()) {
                // Non avanzare il capitolo, il mini gioco lo fara' al termine
                currentChapterCompleted = false;
                String miniGameResult = startMiniGame(chapter.getMiniGameKey());
                return success + miniGameResult;
            }

            // Consegna la mappa PRIMA di avanzare: se l'inventario e' pieno
            // il capitolo resta attivo, cosi' 'lascia' e 'prendi' continuano
            // a funzionare e la mappa non puo' andare persa.
            if ("cap14_map".equals(chapter.getKey()) && !player.hasItem("Mappa dell'Orchidea")) {
                Item mappaPista = new Item("Mappa dell'Orchidea",
                    "Coordinate DHARMA per raggiungere la serra e il livello sotterraneo dell'Orchidea.",
                    true, Item.ItemType.DOCUMENTO, -1);
                if (!player.addItem(mappaPista)) {
                    return success + "Trovi la mappa dell'Orchidea, ma hai le mani piene.\n" +
                           "Lascia un oggetto ('lascia [nome]') e riprova con 'prendi'.";
                }
                success += "Hai recuperato la mappa dell'Orchidea!\n\n";
            }

            advanceChapter();

            // La cassa della Roccia Nera rivela la dinamite: sta al
            // giocatore raccoglierla prima di tornare alla botola.
            if ("cap7_blackrock".equals(chapter.getKey())) {
                blackRockExplored = true;
                eventImageKey = "black_rock_interno";
                ensureDynamiteAvailable();
                success += "Schiodi il coperchio della cassa: dentro, file ordinate\n" +
                           "di candelotti di DINAMITE, vecchi ma asciutti.\n\n" +
                           "Usa 'prendi dinamite' prima di lasciare la stiva!\n\n";
            }

            // Nel Cigno recuperi i componenti per riparare la radio del cockpit:
            // serviranno al capitolo del Cargo per ascoltare la trasmissione.
            if ("cap9_swan".equals(chapter.getKey())) {
                success += radioPuzzle.grantComponents(player);
            }

            // Immagini-evento per i momenti chiave della storia
            switch (chapter.getKey()) {
                case "cap9_swan": eventImageKey = "terminale_numero"; break;
                case "cap10_henrygale": eventImageKey = "cattura"; break;
                case "cap11_others": eventImageKey = "circondati"; break;
                case "cap11_escape_others": eventImageKey = "fuga_dal_fumo_nero"; break;
                case "cap13_helicopter": eventImageKey = "spari_e_fuoco"; break;
                default: break;
            }

            if (currentChapter >= storyChapters.size()) {
                gameWon = true;
                gameRunning = false;
                success += getEpicEnding();
            } else {
                success += "Premi AVANTI per continuare...";
            }

            return success;
        } else {
            if ("cap3_smoke".equals(chapter.getKey())) {
                return "Ti muovi troppo in fretta.\n\n" +
                       "Il Mostro di Fumo scatta verso di te e ti trascina per alcuni metri nella giungla.\n" +
                       "Jack e Kate riescono a tirarti via all'ultimo momento, illeso per miracolo.\n\n" +
                       "Il fumo torna davanti a voi.\n" +
                       "Devi scegliere con calma cosa fare.";
            }

            // Il suggerimento svelerebbe la soluzione: alla prima risposta
            // sbagliata si lascia riprovare, dalla seconda si aiuta davvero.
            wrongAnswersThisChapter++;
            if (wrongAnswersThisChapter == 1) {
                return "Non e' la scelta giusta. Pensaci e riprova.\n" +
                       "(scrivi 'aiuto' se non sai come rispondere)\n\n" +
                       formatChapterDisplay(chapter, false);
            }
            return "Ancora sbagliato. Suggerimento: " + chapter.getHint() + "\n\n" +
                   formatChapterDisplay(chapter, false);
        }
    }

    private boolean isCurrentChapter(String key) {
        return currentChapter < storyChapters.size()
            && key.equals(storyChapters.get(currentChapter).getKey());
    }

    // True se il bersaglio del comando si riferisce alla cassa della Roccia Nera.
    private boolean mentionsCrate(String target) {
        if (target == null) return false;
        String t = target.toLowerCase();
        return t.contains("cassa") || t.contains("baule") || t.contains("coperchio");
    }

    /**
     * Sposta il giocatore in una direzione usando le uscite della stanza.
     * Il movimento e' libero: all'avvio del capitolo successivo la storia
     * riporta comunque il giocatore dove serve.
     * @param direction direzione richiesta (nord/sud/est/ovest)
     * @return descrizione della nuova stanza o messaggio di errore
     */
    private String movePlayer(String direction) {
        Room current = player.getCurrentRoom();
        if (current == null) {
            return "Errore!";
        }

        String exits = String.join(", ", current.getExits().keySet());
        if (direction == null || direction.trim().isEmpty()) {
            return "Dove vuoi andare?\nUscite da qui: " + exits;
        }

        Room destination = current.getExit(direction.trim());
        if (destination == null) {
            return "Non puoi andare a " + direction.trim().toUpperCase() + " da qui.\n" +
                   "Uscite: " + exits;
        }

        player.setCurrentRoom(destination);
        destination.setVisited(true);
        // Esplorando si vede l'arte della stanza
        eventImageKey = destination.getKey();
        DharmaRadioServer.broadcast(player.getName() + " si sposta verso " + destination.getName());
        String result = "Ti sposti verso " + direction.trim().toUpperCase() + "...\n\n" +
                        destination.getFullDescription();
        if (destination.isDangerous()) {
            result += "\n\n" + destination.getDangerDescription();
        }
        return result;
    }

    private String takeItemFromRoom(String itemName) {
        Room room = player.getCurrentRoom();
        if (room == null) return "Errore!";

        Item item = room.removeItem(itemName);
        if (item == null) {
            return " Non vedo '" + itemName + "' qui.";
        }

        if (!item.isTakeable()) {
            room.addItem(item);
            return " Non puoi prendere " + item.getName() + ".";
        }

        if (player.addItem(item)) {
            if (item.getName().toLowerCase().contains("dinamite")) {
                eventImageKey = "scoperta_dinamite";
            }
            DharmaRadioServer.broadcast(player.getName() + " ha raccolto: " + item.getName());
            return " Hai preso: " + item.getName();
        } else {
            room.addItem(item);
            return " Inventario pieno!";
        }
    }

    private void updateRoomByChapter(int chapter) {
        String roomKey;
        updatePlayerDayByChapter(chapter);
        switch (chapter) {
            case 0: case 1: roomKey = "spiaggia"; break;
            case 2: roomKey = "giungla"; break;
            case 3: roomKey = "giungla"; break;
            case 4: roomKey = "giungla"; break;
            case 5: roomKey = "botola"; break;
            case 6: roomKey = "roccianera"; break;
            case 7: case 8: roomKey = "botola"; break;
            case 9: roomKey = "giungla"; break;
            case 10: roomKey = "villaggio"; break;
            case 11: roomKey = "tempio"; break;
            case 12: case 13: roomKey = "spiaggia"; break;
            case 14: roomKey = "botola"; break;
            case 15: roomKey = "villaggio"; break;
            case 16: case 17: case 18: case 19: roomKey = "pista"; break;
            default: roomKey = "spiaggia";
        }

        if (allRooms.containsKey(roomKey)) {
            player.setCurrentRoom(allRooms.get(roomKey));
        }
    }

    private void updatePlayerDayByChapter(int chapter) {
        player.setDaysOnIsland(getNarrativeDayForChapter(chapter));
    }

    // I giorni seguono le intestazioni dei capitoli in StoryFactory
    // (GIORNO 2, GIORNO 3, ... SETTIMANE DOPO, MESI DOPO): la barra di stato
    // non deve mai contraddire il testo mostrato a schermo.
    private int getNarrativeDayForChapter(int chapter) {
        if (chapter <= 1) return 1;   // cap1 prima notte, cap2 sopravvissuti
        if (chapter == 2) return 2;   // cap3  "GIORNO 2"
        if (chapter == 3) return 3;   // cap4  "GIORNO 3"
        if (chapter == 4) return 5;   // cap5  "GIORNO 5"
        if (chapter == 5) return 8;   // cap6  "GIORNO 8"
        if (chapter == 6) return 11;  // cap7  "GIORNO 11"
        if (chapter <= 8) return 12;  // cap8  "GIORNO 12", cap9 il Cigno
        if (chapter <= 11) return 45; // cap10 "SETTIMANE DOPO" e la cattura
        return 100;                   // cap13 "MESI DOPO" in poi
    }

    // ═══════════════════════════════════════════════════════════════
    // SISTEMA MINI GIOCHI
    // ═══════════════════════════════════════════════════════════════

    /**
     * Confronta l'input con l'etichetta di un'azione del mini gioco corrente.
     * Le etichette vuote (azione non prevista da quel mini gioco) non matchano mai.
     * @param input input del giocatore, gia' in minuscolo
     * @param label etichetta dichiarata dal mini gioco
     * @return true se l'input corrisponde all'azione
     */
    private boolean matchesMiniGameLabel(String input, String label) {
        return label != null && !label.isEmpty() && input.equals(label.toLowerCase());
    }

    private String processMiniGameInput(String input) {
        if (activeMiniGame == null) return "";

        String result;
        String upper = input.toUpperCase().trim();
        String low = input.toLowerCase().trim();

        // Le azioni si scrivono usando le etichette del mini gioco in corso
        // (es. "esamina" nella caccia, "carta" nel blackjack); le lettere
        // A/B/C restano valide come scorciatoia.
        if (upper.equals("A") || matchesMiniGameLabel(low, activeMiniGame.getButtonALabel())) {
            result = activeMiniGame.handleButtonInput("A");
        } else if (upper.equals("B") || matchesMiniGameLabel(low, activeMiniGame.getButtonBLabel())) {
            result = activeMiniGame.handleButtonInput("B");
        } else if (upper.equals("C") || matchesMiniGameLabel(low, activeMiniGame.getButtonCLabel())) {
            result = activeMiniGame.handleButtonInput("C");
        } else if (upper.equals("AVANTI") || upper.equals("CONTINUA")) {
            // Se il mini gioco è finito, avanti chiude il mini gioco
            MiniGameState mgState = activeMiniGame.getState();
            if (mgState == MiniGameState.WON || mgState == MiniGameState.LOST) {
                return endMiniGame();
            }
            result = activeMiniGame.getCurrentDisplay();
        } else if (upper.equals("SKIP") || upper.equals("SALTA")) {
            // A partita gia' conclusa 'salta' vale come 'avanti': altrimenti
            // si perderebbe l'esito (e la ricompensa) di una mano gia' vinta.
            MiniGameState mgState = activeMiniGame.getState();
            if (mgState == MiniGameState.WON || mgState == MiniGameState.LOST) {
                return endMiniGame();
            }
            // Skip senza penalita': si rinuncia solo alla ricompensa del minigioco.
            activeMiniGame = null;
            miniGameIntroShown = false;
            advanceChapter();
            return "Hai saltato il mini gioco.\n\n" +
                   "Premi AVANTI per continuare la storia...";
        } else {
            // Testo libero
            result = activeMiniGame.handleTextInput(input);
        }

        // Controlla se il mini gioco è terminato
        MiniGameState mgState = activeMiniGame.getState();
        if (mgState == MiniGameState.WON || mgState == MiniGameState.LOST) {
            result += "\n\nPremi AVANTI per continuare...";
        }

        return result;
    }

    /**
     * Avvia il mini gioco identificato dalla chiave (es. "jungle_tracking").
     * @param miniGameKey chiave del mini gioco registrato
     * @return testo introduttivo del mini gioco, o errore se non trovato
     */
    public String startMiniGame(String miniGameKey) {
        MiniGame game = miniGames.get(miniGameKey);
        if (game == null) return "Mini gioco non trovato: " + miniGameKey;

        game.reset();
        activeMiniGame = game;
        miniGameIntroShown = true;
        if ("jungle_tracking".equals(miniGameKey)) {
            eventImageKey = "caccia_al_cinghiale";
        } else if ("blackjack".equals(miniGameKey)) {
            eventImageKey = "blackjack_sawyer";
        }

        return getMiniGameIntroText(miniGameKey) + "\n\n" +
               game.getInstructions() + "\n\n" +
               game.getCurrentDisplay();
    }

    private String endMiniGame() {
        if (activeMiniGame == null) return "";

        MiniGameState mgState = activeMiniGame.getState();
        String miniGameKey = null;
        for (Map.Entry<String, MiniGame> entry : miniGames.entrySet()) {
            if (entry.getValue() == activeMiniGame) {
                miniGameKey = entry.getKey();
                break;
            }
        }

        String result;
        if (mgState == MiniGameState.WON) {
            result = getMiniGameVictoryText(miniGameKey);
            // Vincere a blackjack restituisce le medicine sottratte da Sawyer.
            if ("blackjack".equals(miniGameKey) && !player.hasItem("Kit Medico")) {
                player.addItem(new Item("Kit Medico",
                    "Le medicine riprese a Sawyer: bende, disinfettante, antidolorifici.",
                    true, Item.ItemType.MEDICINA, 2));
            }
            // Completa il capitolo corrente
            advanceChapter();
        } else {
            result = getMiniGameDefeatText(miniGameKey);
            // Offri retry o skip
            result += "\n\nIl gioco continua comunque.\n";
            advanceChapter();
        }

        activeMiniGame = null;
        miniGameIntroShown = false;

        if (currentChapter >= storyChapters.size()) {
            gameWon = true;
            gameRunning = false;
            result += getEpicEnding();
        } else {
            result += "\nPremi AVANTI per continuare la storia...";
        }

        return result;
    }

    private String getMiniGameIntroText(String key) {
        switch (key) {
            case "jungle_tracking":
                return "========================================\n" +
                       "  MINI GIOCO: CACCIA NELLA GIUNGLA!\n" +
                       "========================================\n\n" +
                       "Locke ha visto le tracce di un cinghiale.\n" +
                       "Segui le tracce per catturare la preda!";
            case "blackjack":
                return "========================================\n" +
                       "  LE MEDICINE SPARITE\n" +
                       "========================================\n\n" +
                       "Mentre il gruppo si divide tra le grotte e la spiaggia,\n" +
                       "Jack si accorge che il kit con le medicine non c'e' piu'.\n" +
                       "I suoi occhi si fermano su Sawyer.\n\n" +
                       "\"So che le hai prese tu. Ridammele.\"\n" +
                       "Sawyer allarga le braccia, un mazzo di carte gia' in mano:\n" +
                       "\"Calma, dottore. Se le rivuoi, te le giochi. Una mano sola.\"";
            default:
                return "MINI GIOCO!";
        }
    }

    private String getMiniGameVictoryText(String key) {
        switch (key) {
            case "jungle_tracking":
                return "Il cinghiale e' stato catturato!\n" +
                       "Stasera il campo avra' carne fresca.\n" +
                       "Locke e' impressionato dalle tue abilita'.";
            case "blackjack":
                return "21! Sawyer impreca e ti lancia il kit delle medicine.\n" +
                       "\"Fortuna del principiante, dottore.\"\n" +
                       "Hai recuperato il KIT MEDICO per il campo.";
            default:
                return "Mini gioco completato!";
        }
    }

    private String getMiniGameDefeatText(String key) {
        switch (key) {
            case "jungle_tracking":
                return "La preda e' scappata nella giungla.\n" +
                       "Oggi niente carne fresca al campo.\n" +
                       "Dovrete accontentarvi di frutta.";
            case "blackjack":
                return "Sawyer raccoglie le carte con un sorriso.\n" +
                       "\"Sara' per un'altra volta, dottore.\"\n" +
                       "Le medicine restano nel suo nascondiglio.";
            default:
                return "Mini gioco fallito.";
        }
    }

    /** {@return il mini gioco attualmente in corso, null se nessuno} */
    public MiniGame getActiveMiniGame() {
        return activeMiniGame;
    }

    /** {@return true se c'e' un mini gioco in corso} */
    public boolean hasMiniGameActive() {
        return activeMiniGame != null;
    }

    private String getHelpText() {
        return "═══════════════════════════════════════\n" +
               "   LOST - COMANDI \n" +
               "═══════════════════════════════════════\n" +
               " (scrivi)      - Rispondi scrivendo una parola della scelta\n" +
               " avanti        - Continua la storia (anche 'continua')\n" +
               " vai [dir]     - Spostati (nord/sud/est/ovest)\n" +
               " prendi [obj]  - Raccogli oggetto (p)\n" +
               " lascia [obj]  - Lascia oggetto (l)\n" +
               " guarda [obj]  - Osserva oggetto (g/x)\n" +
               " usa [obj]     - Usa un oggetto (u)\n" +
               " mangia [obj]  - Mangia/bevi\n" +
               " attiva [obj]  - Attiva oggetto\n" +
               " inventario    - Vedi oggetti (i)\n" +
               " stato         - Giorno e posizione (st)\n" +
               " salva [nome]  - Salva partita\n" +
               " carica/load [nome] - Carica partita\n" +
               " mappa         - Mappa dell'isola (m)\n" +
               " aiuto         - Questo messaggio (h)\n" +
               "═══════════════════════════════════════\n" +
               " Scrivi 'alias' per tutti i sinonimi\n" +
               "═══════════════════════════════════════";
    }

    // ═══════════════════════════════════════════════════════════════
    // NUOVI METODI ISPIRATI ALLA GUIDA COLOMBINI
    // ═══════════════════════════════════════════════════════════════

    /**
     * Lascia un oggetto nella stanza corrente
     */
    private String dropItem(String itemName) {
        if (itemName.isEmpty()) {
            return " Cosa vuoi lasciare?";
        }
        Item item = player.removeItem(itemName);
        if (item == null) {
            return " Non hai '" + itemName + "' nell'inventario.";
        }
        player.getCurrentRoom().addItem(item);
        return " Hai lasciato: " + item.getName();
    }

    /**
     * Guarda/esamina un oggetto - risposte dettagliate!
     */
    private String lookAt(String target) {
        if (target.isEmpty()) {
            // Guarda la stanza
            return player.getCurrentRoom().getFullDescription();
        }

        // Cerca nell'inventario
        Item item = player.getItem(target);
        if (item == null) {
            // Cerca nella stanza
            item = player.getCurrentRoom().getItem(target);
        }

        if (item != null) {
            return getDetailedDescription(item);
        }

        // Risposte speciali per elementi dell'ambiente
        return lookAtEnvironment(target);
    }

    /**
     * Descrizioni dettagliate oggetti (come consigliato dalla guida)
     */
    private String getDetailedDescription(Item item) {
        String name = item.getName().toLowerCase();

        if (name.contains("dinamite")) {
            return "DINAMITE INSTABILE\n" +
                   "Vecchi candelotti dalla Roccia Nera.\n" +
                   "ATTENZIONE: Potrebbero esplodere!\n" +
                   "Usa 'attiva dinamite' per innescarla.";
        }
        if (name.contains("radio danneggiata")) {
            return "RADIO DANNEGGIATA\n" +
                   "La radio del cockpit e' ridotta male: batteria assente,\n" +
                   "antenna spezzata e fusibile bruciato.\n" +
                   radioPuzzle.getRepairStatus();
        }
        if (name.contains("trasmettitore")) {
            return "TRASMETTITORE RIPARATO\n" +
                   "Sayid ha rimesso insieme radio, alimentazione e antenna.\n" +
                   "Ora puoi provare a usarlo per ascoltare una trasmissione.";
        }
        if (name.contains("batteria")) {
            return "BATTERIA DHARMA\n" +
                   "Pesante, vecchia, ma ancora carica.\n" +
                   "I contatti sembrano compatibili con la radio del cockpit.";
        }
        if (name.contains("cavo") || name.contains("antenna")) {
            return "CAVO ANTENNA\n" +
                   "Un cavo coassiale ancora integro.\n" +
                   "Potrebbe sostituire il collegamento spezzato della radio.";
        }
        if (name.contains("fusibile")) {
            return "FUSIBILE\n" +
                   "Piccolo, fragile, conservato in una scatola DHARMA.\n" +
                   "Senza un fusibile sano la radio si spegnerebbe subito.";
        }
        if (name.contains("bussola")) {
            return "UNA VECCHIA BUSSOLA\n" +
                   "L'ago punta sempre a Nord... o forse no?\n" +
                   "Sull'isola, le bussole impazziscono.\n" +
                   "C'è un'incisione: '4 8 15 16 23 42'";
        }
        if (name.contains("mappa") && name.contains("dharma")) {
            return "MAPPA DHARMA INITIATIVE\n" +
                   "Mostra le stazioni segrete dell'isola:\n" +
                   "• IL CIGNO (The Swan) - Pulsante\n" +
                   "• LA PERLA (The Pearl) - Osservazione\n" +
                   "• LA FIAMMA (The Flame) - Comunicazioni\n" +
                   "• L'ORCHIDEA (The Orchid) - Energia";
        }
        if (name.contains("cibo") && name.contains("dharma")) {
            return "SCATOLETTE DHARMA\n" +
                   "Cibo in scatola degli anni '70.\n" +
                   "Etichetta: 'DHARMA Initiative - Ranch Composite'\n" +
                   "Scadenza: 1977 (gulp!)\n" +
                   "Usa 'mangia cibo' per uno spuntino vintage.";
        }
        if (name.contains("diario")) {
            return "DIARIO DEL CAPITANO\n" +
                   "Dalla nave Roccia Nera, anno 1867.\n" +
                   "'...un'onda gigantesca ci ha portato\n" +
                   "nell'entroterra dell'isola. Questo luogo\n" +
                   "è maledetto. Ho visto il fumo nero...'";
        }
        if (name.contains("orchidea")) {
            return "MAPPA DELL'ORCHIDEA\n" +
                   "Il documento più importante dell'isola!\n" +
                   "Contiene:\n" +
                   "• Coordinate della serra DHARMA\n" +
                   "• Accesso al livello sotterraneo\n" +
                   "• Appunti sull'energia dell'isola\n" +
                   "Con questa puoi raggiungere l'Orchidea.";
        }
        if (name.contains("kit") || name.contains("medico")) {
            return "KIT DI PRONTO SOCCORSO\n" +
                   "Recuperato dai rottami dell'Oceanic 815.\n" +
                   "Contiene bende, disinfettante e antidolorifici.\n" +
                   "Usa 'usa kit' per curarti.";
        }
        if (name.contains("acqua")) {
            return "BOTTIGLIA D'ACQUA\n" +
                   "Acqua potabile dai rottami dell'aereo.\n" +
                   "Essenziale per sopravvivere sull'isola.\n" +
                   "Usa 'bevi acqua' per idratarti.";
        }

        // Descrizione generica
        return item.getName().toUpperCase() + "\n" + item.getDescription();
    }

    /**
     * Guarda elementi dell'ambiente (non oggetti)
     */
    private String lookAtEnvironment(String target) {
        target = target.toLowerCase();

        // Risposte atmosferiche per l'ambiente
        if (target.contains("cielo") || target.contains("sky")) {
            return "Il cielo è stranamente luminoso.\n" +
                   "A volte sembra che l'isola sia... fuori dal tempo.";
        }
        if (target.contains("mare") || target.contains("oceano")) {
            return "L'oceano si estende all'infinito.\n" +
                   "Nessuna nave all'orizzonte. Nessun aereo.\n" +
                   "Sei davvero solo qui.";
        }
        if (target.contains("giungla") || target.contains("alberi")) {
            return " La giungla è fitta e ostile.\n" +
                   "Senti strani rumori... ticchettii meccanici.\n" +
                   "Qualcosa di GROSSO si muove là dentro.";
        }
        if (target.contains("mostro") || target.contains("fumo")) {
            return " Non vedi nulla... ma lo SENTI.\n" +
                   "TICK... TICK... TICK...\n" +
                   "Il Mostro di Fumo è sempre in agguato.";
        }
        if (target.contains("numeri") || target.contains("4 8 15")) {
            return " I NUMERI MALEDETTI\n" +
                   "4 - 8 - 15 - 16 - 23 - 42\n" +
                   "Somma: 108\n" +
                   "Sono ovunque sull'isola...";
        }
        if (target.contains("radio") || target.contains("trasmissione")) {
            if (radioPuzzle.isRepaired()) {
                return " La radio riparata emette un fruscio basso.\n" +
                       "C'e' una frequenza debole oltre il rumore della stazione.";
            }
            return " La radio del cockpit e' recuperabile, ma non funzionera'\n" +
                   "finche' non trovi batteria, antenna e fusibile.";
        }
        if (target.contains("desmond")) {
            eventImageKey = "desmond";
            return " Desmond Hume. Tre anni qui sotto,\n" +
                   "a premere un pulsante ogni 108 minuti.\n" +
                   "'See you in another life, brother.'";
        }
        if (target.contains("birr") || target.contains("casse")) {
            eventImageKey = "birre_blackrock";
            return " Casse di birra DHARMA, ancora chiuse.\n" +
                   "Scadute da decenni. Qualcuno le berrebbe lo stesso.";
        }
        if (target.contains("jacob")) {
            return " Jacob è il protettore dell'isola.\n" +
                   "Vive al Faro e osserva i candidati.\n" +
                   "'L'isola ti ha scelto.'";
        }
        if (target.contains("altri") || target.contains("others")) {
            return " Gli Altri vivono sull'isola da anni.\n" +
                   "Guidati da Ben Linus.\n" +
                   "Non fidarti di loro.";
        }

        // Risposte ironiche per comandi strani (come suggerito dalla guida!)
        if (target.contains("me") || target.contains("stesso")) {
            return " Ti guardi: sei un sopravvissuto.\n" +
                   "Sporco, stanco, ma ancora vivo.\n" +
                   "Ce la farai!";
        }

        return " Non noti nulla di particolare riguardo a '" + target + "'.";
    }

    /**
     * Usa un oggetto, gestendo anche combinazioni narrative come la radio rotta.
     */
    private String useItem(String target) {
        String normalizedTarget = target.toLowerCase(Locale.ROOT);

        if (mentionsAny(normalizedTarget, "dinamite", "dynamite", "esplosivo")) {
            if (isCurrentChapter("cap8_openhatch")) {
                return useDynamiteOnHatch();
            }
            return "Meglio non giocare con l'esplosivo finche' non serve.\n" +
                   "Se proprio vuoi rischiare: 'attiva dinamite'.";
        }

        if (mentionsAny(normalizedTarget, "batteria", "battery")) {
            return installRadioPart("Batteria DHARMA", RadioPuzzle.RadioPart.BATTERIA);
        }
        if (mentionsAny(normalizedTarget, "cavo", "antenna", "cable")) {
            return installRadioPart("Cavo antenna", RadioPuzzle.RadioPart.ANTENNA);
        }
        if (mentionsAny(normalizedTarget, "fusibile", "fuse")) {
            return installRadioPart("Fusibile", RadioPuzzle.RadioPart.FUSIBILE);
        }
        if (mentionsAny(normalizedTarget, "radio", "trasmettitore", "transceiver")) {
            if (isCurrentChapter("cap12_raft")) {
                return useRadioAtCargo();
            }
            return useRadio();
        }

        return player.useItem(extractPrimaryUseTarget(target));
    }

    // Monta un pezzo sulla radio; l'immagine di scena cambia solo a riparazione
    // completata, quindi la decide l'engine guardando l'esito dell'enigma.
    private String installRadioPart(String itemName, RadioPuzzle.RadioPart part) {
        boolean eraRiparata = radioPuzzle.isRepaired();
        String esito = radioPuzzle.installPart(player, itemName, part);
        if (!eraRiparata && radioPuzzle.isRepaired()) {
            eventImageKey = "item_enigmi_radio";
        }
        return esito;
    }

    private String useRadio() {
        boolean eraAscoltato = radioPuzzle.isMessageReceived();
        String esito = radioPuzzle.useTransmitter(player);
        if (!eraAscoltato && radioPuzzle.isMessageReceived()) {
            eventImageKey = "item_enigmi_radio";
        }
        return esito;
    }

    private String extractPrimaryUseTarget(String target) {
        String[] parts = target.split("\\b(con|su|sul|sulla|nel|nella|alla|allo)\\b", 2);
        return parts.length == 0 ? target : parts[0].trim();
    }

    private boolean mentionsAny(String text, String... words) {
        for (String word : words) {
            if (text.contains(word)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Mangia o bevi qualcosa
     */
    private String eatOrDrink(String target) {
        if (target.isEmpty()) {
            return getIronicResponse("mangia");
        }
        Item item = player.getItem(target);
        if (item == null) {
            return " Non hai '" + target + "' nell'inventario.";
        }
        // Le medicine si applicano, non si ingeriscono.
        if (item.getType() == Item.ItemType.MEDICINA) {
            return "Il " + item.getName() + " non si mangia.\n" +
                   "Per medicarti scrivi 'usa " + target + "'.";
        }
        if (item.getType() != Item.ItemType.CIBO) {
            return getIronicResponse("mangia " + target);
        }
        return player.useItem(target);
    }

    /**
     * Attiva un oggetto (es. dinamite)
     */
    private String activateItem(String target) {
        if (target.isEmpty()) {
            return " Cosa vuoi attivare?";
        }

        if (target.toLowerCase().contains("dinamite")) {
            if (isCurrentChapter("cap8_openhatch")) {
                return useDynamiteOnHatch();
            }
            if (!player.hasItem("dinamite")) {
                return " Non hai dinamite!";
            }
            if (dynamiteActive) {
                return " La dinamite è già innescata!\n" +
                       "TICK... TICK... TICK...\n" +
                       "Lasciala da qualche parte, VELOCE!";
            }
            dynamiteActive = true;
            dynamiteTimer = 5; // 5 turni prima dell'esplosione
            return " HAI INNESCATO LA DINAMITE!\n" +
                   "TICK... TICK... TICK...\n" +
                   "Hai 5 turni per metterti al sicuro!\n" +
                   " Lasciala con 'lascia dinamite' e SCAPPA!";
        }

        return " Non puoi attivare '" + target + "'.";
    }

    /**
     * Apre la botola con la dinamite (capitolo 8).
     * Richiede di avere davvero la dinamite nell'inventario e di trovarsi
     * alla botola: altrimenti il gioco indica come tornare a prenderla.
     * @return esito dell'azione (esplosione, oppure indicazioni)
     */
    private String useDynamiteOnHatch() {
        if (!player.hasItem("dinamite")) {
            // Le indicazioni mandano alla Roccia Nera: assicuriamoci che
            // la carica sia davvero li', anche se la prima e' stata sprecata.
            ensureDynamiteAvailable();
            return "Non avete esplosivi!\n\n" +
                   "La dinamite e' rimasta nella stiva della ROCCIA NERA.\n" +
                   "COME TORNARE A PRENDERLA (un comando alla volta):\n" +
                   "  1) vai ovest      (arrivi nella giungla)\n" +
                   "  2) vai ovest      (raggiungi la nave Roccia Nera)\n" +
                   "  3) prendi dinamite\n" +
                   "  4) vai est        (torni nella giungla)\n" +
                   "  5) vai est        (torni alla botola)\n" +
                   "Poi 'usa dinamite' per aprire il portello.";
        }

        if (!"botola".equals(getCurrentRoomKey())) {
            return "Qui non c'e' nulla da far esplodere.\n" +
                   "La carica va piazzata alla BOTOLA: torna li' con 'vai'.";
        }

        player.removeItem("dinamite");
        dynamiteActive = false;
        dynamiteTimer = 0;
        advanceChapter();
        eventImageKey = "botola_aperta";
        DharmaRadioServer.broadcast("BOOM! La botola e' stata aperta con la dinamite.");

        return "Sistemi i candelotti sul portello e accendi la miccia.\n" +
               "'AL RIPARO!'\n" +
               "Vi lanciate dietro i tronchi mentre la miccia sfrigola...\n\n" +
               "BOOM!\n\n" +
               "Il fumo si dirada lentamente.\n" +
               "Il portello e' divelto: la botola e' APERTA.\n\n" +
               "Premi AVANTI per continuare...";
    }

    /**
     * Capitolo del Cargo: si avanza riparando il trasmettitore e usandolo.
     * Se la radio non e' ancora pronta, guida il giocatore sul da farsi
     * senza far avanzare il capitolo.
     * @return esito dell'azione (trasmissione e avanzamento, oppure indicazioni)
     */
    private String useRadioAtCargo() {
        if (!radioPuzzle.isRepaired()) {
            return "Il trasmettitore non e' ancora pronto.\n" +
                   radioPuzzle.getRepairStatus() +
                   "Monta i pezzi: 'usa batteria', 'usa cavo', 'usa fusibile'.";
        }

        radioPuzzle.markMessageReceived();
        eventImageKey = "cap12_raft";
        advanceChapter();
        DharmaRadioServer.broadcast(player.getName() + " capta la trasmissione del cargo.");

        return " ACCENDI IL TRASMETTITORE\n\n" +
               "KRRR... KRRR...\n" +
               "Tra scariche e fischi, una voce emerge dal cargo:\n\n" +
               "\"...l'Orchidea non deve cadere in mano al cargo...\n" +
               "...non fidatevi degli Altri...\"\n\n" +
               "Poi solo rumore bianco.\n" +
               "Quel cargo non e' venuto a salvarvi.\n\n" +
               "Premi AVANTI per continuare...";
    }

    /**
     * Risposte ironiche per comandi impossibili (come suggerisce la guida!)
     * @param command comando digitato dal giocatore
     * @return la risposta ironica, o un messaggio generico se il comando
     *         non corrisponde a nessun caso previsto
     */
    private String getIronicResponse(String command) {
        String ironic = findIronicResponse(command);
        return ironic != null ? ironic : " Non capisco cosa vuoi fare.";
    }

    /**
     * Cerca una risposta ironica per un'azione impossibile.
     * Viene consultata anche durante i capitoli, cosi' chi prova a volare
     * o a parlare con un albero riceve una battuta invece di un secco
     * "risposta sbagliata".
     * @param command comando digitato dal giocatore
     * @return la risposta ironica, oppure null se il comando non e' previsto
     */
    private String findIronicResponse(String command) {
        if (command == null) {
            return null;
        }
        command = command.toLowerCase();

        if (command.contains("mangia") && command.contains("roccia")) {
            return " Hmm, no. Non sei COSÌ affamato... ancora.";
        }
        if (command.contains("mangia") && command.contains("sabbia")) {
            return " La sabbia non è nel menu oggi.";
        }
        if (command.contains("mangia") && command.contains("dinamite")) {
            return " Pessima idea. PESSIMA.";
        }
        if (command.contains("vola") || command.contains("volare")) {
            return " Sei un sopravvissuto, non un uccello.\n" +
                   "L'unico volo possibile e' l'elicottero, se riesce a lasciare l'isola.";
        }
        if (command.contains("nuota") && command.contains("via")) {
            return " L'oceano è infinito.\n" +
                   "Moriresti prima di vedere terra.";
        }
        if (command.contains("uccidi") && command.contains("mostro")) {
            return " Non puoi uccidere il Mostro di Fumo.\n" +
                   "Puoi solo SCAPPARE.";
        }
        if (command.contains("parla") && command.contains("albero")) {
            return " L'albero non risponde.\n" +
                   "(Forse la sanità mentale sta calando...)";
        }
        if (command.contains("mangia")) {
            return " Non puoi mangiare quello.\n" +
                   "Prova con il cibo DHARMA!";
        }
        return null;
    }

    /**
     * Processa i timer ad ogni turno (come nella guida Colombini)
     */
    private String processTimers() {
        StringBuilder events = new StringBuilder();

        // Timer dinamite
        if (dynamiteTimer > 0) {
            dynamiteTimer--;
            if (dynamiteTimer == 0 && dynamiteActive) {
                appendEvent(events, explodeDynamite());
            }
        }

        return events.toString();
    }

    /**
     * Esplosione dinamite
     */
    private String explodeDynamite() {
        // Trova dove è la dinamite
        Item dinamite = player.getItem("dinamite");
        if (dinamite != null) {
            // Se ce l'hai in mano... BOOM!
            playerDead = true;
            String message = "BOOM!\n" +
                             "La dinamite e' esplosa TRA LE TUE MANI!\n" +
                             "Non avresti dovuto tenerla...\n\n" +
                             "SEI MORTO";
            addLog(message);
            dynamiteActive = false;
            gameRunning = false;
            return message;
        } else {
            // Esplode nella stanza dove l'hai lasciata: i candelotti bruciano
            // con la deflagrazione, altrimenti resterebbero riutilizzabili.
            consumeDynamiteFromRooms();
            String message = "BOOM!\n" +
                             "Senti un'esplosione in lontananza.\n" +
                             "Qualcosa e' stato distrutto...";
            addLog(message);
            dynamiteActive = false;
            return message;
        }
    }

    /**
     * Garantisce che una carica di dinamite sia recuperabile. La stiva della
     * Roccia Nera e' piena di candelotti: se il giocatore ha sprecato l'unica
     * carica facendola esplodere altrove, ne resta comunque una nella cassa,
     * altrimenti il capitolo della botola diventerebbe insuperabile.
     */
    private void ensureDynamiteAvailable() {
        if (player.hasItem("dinamite")) {
            return;
        }
        for (Room room : allRooms.values()) {
            for (Item item : room.getItems()) {
                if (item.getName().toLowerCase().contains("dinamite")) {
                    return;
                }
            }
        }
        Room blackRock = allRooms.get("roccianera");
        if (blackRock != null) {
            blackRock.addItem(new Item("Dinamite",
                "ATTENZIONE: Altamente instabile!", true, Item.ItemType.STRUMENTO, 1));
        }
    }

    // Toglie la dinamite dalla stanza in cui e' stata lasciata: dopo
    // l'esplosione non deve poter essere raccolta di nuovo.
    private void consumeDynamiteFromRooms() {
        for (Room room : allRooms.values()) {
            if (room.removeItem("dinamite") != null) {
                return;
            }
        }
    }

    private void addLog(String message) {
        gameLog.add(message);
    }

    /**
     * FINALE EPICO - Come suggerisce la guida Colombini:
     * "Dopo che uno ha speso sangue, sudore e lacrime per risolvere
     * l'avventura, ha diritto ad aspettarsi qualcosa di più gratificante"
     */
    private String getEpicEnding() {
        DharmaRadioServer.broadcast(player.getName() + " ha visto l'isola scomparire. FINE.");
        StringBuilder ending = new StringBuilder();

        ending.append("\n");
        ending.append("═══════════════════════════════════════════════════════\n");
        ending.append("      L U C E   V I O L A \n");
        ending.append("═══════════════════════════════════════════════════════\n\n");

        ending.append("La ruota si muove nel ghiaccio.\n");
        ending.append("Per un istante l'isola intera vibra come il Cigno prima del failsafe.\n");
        ending.append("La spiaggia, la Roccia Nera, il villaggio degli Altri e l'Orchidea\n");
        ending.append("vengono attraversati da una luce impossibile.\n\n");

        ending.append("Chi e' sull'elicottero vede solo oceano vuoto.\n");
        ending.append("Chi resta sull'isola sente il tempo spezzarsi sotto i piedi.\n");
        ending.append("Non e' una fuga. E' il momento in cui l'isola sparisce.\n\n");

        ending.append("═══════════════════════════════════════════════════════\n");
           ending.append("           HAI COMPLETATO LOST!\n");
        ending.append("═══════════════════════════════════════════════════════\n\n");

        // Statistiche finali
        ending.append("LE TUE STATISTICHE:\n");
        ending.append("   Giorni sull'isola: ").append(player.getDaysOnIsland()).append("\n");
        ending.append("   Oggetti raccolti: ").append(player.getInventory().size()).append("\n\n");

        ending.append("═══════════════════════════════════════════════════════\n");
        ending.append("   \"L'isola non ha finito con te, ").append(player.getName()).append(".\"\n");
        ending.append("                           - Jacob\n");
        ending.append("═══════════════════════════════════════════════════════\n\n");

        ending.append("               GRAZIE PER AVER GIOCATO!\n\n");

        ending.append("        Ispirato alla Guida Colombini\n");
        ending.append("        'Avventure - Guida pratica alla creazione\n");
        ending.append("         di giochi di avventura' (Jackson, 1985)\n");

        return ending.toString();
    }

    /** {@return l'ultima riga aggiunta al log di gioco, stringa vuota se nessuna} */
    public String getLastLog() {
        return gameLog.isEmpty() ? "" : gameLog.get(gameLog.size() - 1);
    }

    /** {@return la chiave della stanza corrente del giocatore, "spiaggia" come default} */
    public String getCurrentRoomKey() {
        if (player != null && player.getCurrentRoom() != null) {
            return player.getCurrentRoom().getKey();
        }
        return "spiaggia";
    }

    /**
     * Restituisce la chiave dell'immagine da mostrare per il capitolo corrente.
     * Usato dalla GUI per caricare l'immagine corretta.
     * @return chiave dell'immagine del capitolo corrente
     */
    public String getCurrentChapterImageKey() {
        if (currentChapter >= storyChapters.size()) {
            return "cap18_freedom";
        }
        Level chapter = storyChapters.get(currentChapter);
        return chapter.getKey();
    }

    /**
     * Chiave dell'immagine di scena da mostrare adesso: quella di un
     * evento appena accaduto (esplorazione, scoperte, esplosioni) se
     * presente, altrimenti quella del capitolo corrente.
     * @return chiave dell'immagine per la GUI
     */
    public String getCurrentSceneImageKey() {
        return eventImageKey != null ? eventImageKey : getCurrentChapterImageKey();
    }

    /**
     * Restituisce il numero del capitolo corrente (1-based per display)
     * @return numero del capitolo corrente, 0 se non ci sono capitoli
     */
    public int getCurrentChapterNumber() {
        if (storyChapters.isEmpty()) {
            return 0;
        }
        return Math.min(currentChapter + 1, storyChapters.size());
    }

    /** {@return il titolo del capitolo corrente, "Completato" a partita vinta} */
    public String getCurrentChapterTitle() {
        if (gameWon) {
            return "Completato";
        }
        if (storyChapters.isEmpty()) {
            return "N/D";
        }
        int safeIndex = Math.max(0, Math.min(currentChapter, storyChapters.size() - 1));
        return storyChapters.get(safeIndex).getTitle();
    }

    /**
     * Restituisce il totale dei capitoli
     * @return numero totale di capitoli della storia
     */
    public int getTotalChapters() {
        return storyChapters.size();
    }

    /** {@return il giocatore corrente} */
    public Player getPlayer() { return player; }
    /** {@return true se il gioco e' in modalita' narrativa a capitoli} */
    public boolean isNarrativeMode() { return narrativeMode; }
    /** {@return true se la partita e' stata vinta} */
    public boolean isGameWon() { return gameWon; }
    /** {@return true se la partita e' in corso} */
    public boolean isGameRunning() { return gameRunning; }
    /** {@return true se la partita corrente proviene da un salvataggio} */
    public boolean isLoadedFromSave() { return loadedFromSave; }
    /** {@return il gestore audio del gioco} */
    public AudioManager getAudioManager() { return audioManager; }

    // ═══════════════════════════════════════════════════════════════
    // COMANDI SALVA / CARICA
    // ═══════════════════════════════════════════════════════════════

    private String saveGame(String slotName) {
        String safeSlotName = GameSave.sanitizeSlotName(slotName);
        if (safeSlotName.isEmpty()) {
            return "Nome salvataggio non valido.";
        }

        boolean ok = GameSave.save(this, safeSlotName);
        if (ok) {
            return "Partita salvata nello slot '" + safeSlotName + "'!\n" +
                   "Usa 'carica " + safeSlotName + "' per ricaricarla.";
        }
        return "Errore durante il salvataggio!";
    }

    private String loadGame(String slotName) {
        String safeSlotName = GameSave.sanitizeSlotName(slotName);
        if (safeSlotName.isEmpty()) {
            return "Nome salvataggio non valido.";
        }

        GameState state = GameSave.load(safeSlotName);
        if (state == null) {
            return "Nessun salvataggio trovato con nome '" + safeSlotName + "'.\n" +
                   "Usa 'carica' per vedere i salvataggi disponibili.";
        }
        loadGameState(state);
        return "Partita caricata dallo slot '" + safeSlotName + "'!\n" +
               player.getName() + " | Cap. " + getCurrentChapterNumber() +
               "/" + getTotalChapters() + " | Giorno " + player.getDaysOnIsland() + "\n\n" +
               "I record valgono solo per le partite giocate dall'inizio.\n\n" +
               "Premi AVANTI per continuare...";
    }

    private String listSaves() {
        List<GameSaveInstance> saves = GameSave.listSaves();
        if (saves.isEmpty()) {
            return "Nessun salvataggio trovato.\n" +
                   "Usa 'salva [nome]' per salvare la partita.";
        }
        StringBuilder sb = new StringBuilder("SALVATAGGI DISPONIBILI:\n\n");
        for (GameSaveInstance save : saves) {
            sb.append("   ").append(save.getDisplayText()).append("\n");
        }
        sb.append("\nUsa 'carica [nome]' per caricare un salvataggio.");
        return sb.toString();
    }

    // Getter per il sistema di salvataggio
    /** {@return l'indice del capitolo corrente (0-based)} */
    public int getCurrentChapter() { return currentChapter; }
    /** {@return true se il capitolo corrente e' stato completato} */
    public boolean isCurrentChapterCompleted() { return currentChapterCompleted; }
    /** {@return true se il capitolo corrente e' stato avviato} */
    public boolean isCurrentChapterStarted() { return currentChapterStarted; }
    /** {@return true se la Black Rock e' stata esplorata} */
    public boolean isBlackRockExplored() { return blackRockExplored; }
    /** {@return true se la batteria e' stata installata nella radio} */
    public boolean isRadioBatteryInstalled() { return radioPuzzle.isBatteryInstalled(); }
    /** {@return true se l'antenna e' stata installata nella radio} */
    public boolean isRadioAntennaInstalled() { return radioPuzzle.isAntennaInstalled(); }
    /** {@return true se il fusibile e' stato installato nella radio} */
    public boolean isRadioFuseInstalled() { return radioPuzzle.isFuseInstalled(); }
    /** {@return true se la radio e' stata riparata} */
    public boolean isRadioRepaired() { return radioPuzzle.isRepaired(); }
    /** {@return true se il messaggio radio e' stato ricevuto} */
    public boolean isRadioMessageReceived() { return radioPuzzle.isMessageReceived(); }
    /** {@return true se la dinamite e' innescata} */
    public boolean isDynamiteActive() { return dynamiteActive; }
    /** {@return i turni rimanenti prima dell'esplosione della dinamite} */
    public int getDynamiteTimer() { return dynamiteTimer; }
    /** {@return la mappa di tutte le stanze del mondo di gioco, indicizzate per chiave} */
    public Map<String, Room> getAllRooms() { return allRooms; }

    /**
     * Ripristina lo stato del gioco da un GameState caricato
     * @param state stato salvato da cui ripristinare la partita
     */
    public void loadGameState(GameState state) {
        // Ricrea il mondo e i capitoli
        player = new Player(state.getPlayerName());
        createWorld();
        createStoryChapters();

        player.setDaysOnIsland(state.getDaysOnIsland());

        // Stanza corrente
        Room room = allRooms.get(state.getCurrentRoomKey());
        if (room != null) {
            player.setCurrentRoom(room);
        } else {
            // Chiave di stanza non valida: ripieghiamo sulla spiaggia iniziale
            player.setCurrentRoom(startRoom);
        }

        // Inventario
        player.getInventory().clear();
        if (state.getInventory() != null) {
            for (ItemData itemData : state.getInventory()) {
                player.addItem(itemData.toItem());
            }
        }

        // Oggetti nelle stanze: prima svuota, poi ripristina
        for (Room r : allRooms.values()) {
            r.getItems().clear();
        }
        if (state.getRoomItems() != null) {
            for (Map.Entry<String, List<ItemData>> entry : state.getRoomItems().entrySet()) {
                Room r = allRooms.get(entry.getKey());
                if (r != null) {
                    for (ItemData itemData : entry.getValue()) {
                        r.addItem(itemData.toItem());
                    }
                }
            }
        }

        // Stato narrativa (capitolo limitato ai valori validi:
        // protegge da salvataggi di versioni con piu' capitoli)
        this.currentChapter = Math.max(0,
            Math.min(state.getCurrentChapter(), storyChapters.size()));
        this.currentChapterCompleted = state.isCurrentChapterCompleted();
        this.currentChapterStarted = state.isCurrentChapterStarted();
        this.gameRunning = state.isGameRunning();
        this.gameWon = state.isGameWon();
        // Un salvataggio non in corso e non vinto e' una partita finita male
        this.playerDead = !state.isGameRunning() && !state.isGameWon();
        // Un capitolo oltre la fine indica una partita gia' conclusa: normalizza lo stato.
        if (currentChapter >= storyChapters.size() && gameRunning) {
            gameRunning = false;
            gameWon = true;
            playerDead = false;
            currentChapterCompleted = true;
        }
        this.narrativeMode = true;

        // Flag eventi
        this.blackRockExplored = state.isBlackRockExplored();
        this.radioPuzzle.restore(
            state.isRadioBatteryInstalled(),
            state.isRadioAntennaInstalled(),
            state.isRadioFuseInstalled(),
            state.isRadioRepaired(),
            state.isRadioMessageReceived());
        this.dynamiteActive = state.isDynamiteActive();
        this.dynamiteTimer = state.getDynamiteTimer();

        // Una partita caricata non concorre ai record
        this.loadedFromSave = true;

        // Mini gioco resettato
        this.activeMiniGame = null;
        this.miniGameIntroShown = false;
    }

    private String finalizeTurn(String response, boolean advanceTurn) {
        if (!advanceTurn || !gameRunning) {
            return response;
        }

        String timerEvents = processTimers();
        if (!timerEvents.isEmpty()) {
            response = (response == null || response.isBlank())
                ? timerEvents
                : response + "\n\n" + timerEvents;
        }

        return response;
    }

    /** {@return true se la partita e' finita per morte del giocatore} */
    public boolean isGameOver() {
        return !gameRunning && !gameWon && playerDead;
    }

    private void appendEvent(StringBuilder events, String message) {
        if (message == null || message.isBlank()) {
            return;
        }
        if (!events.isEmpty()) {
            events.append("\n\n");
        }
        events.append(message);
    }
}
