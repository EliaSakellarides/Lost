package com.lost.engine;

import com.lost.model.Item;
import com.lost.model.Player;
import com.lost.model.Room;

import java.util.ArrayList;
import java.util.List;

/**
 * Enigma della radio del cockpit: il giocatore recupera i componenti nella
 * stazione Il Cigno e li monta (batteria, antenna, fusibile) per ottenere un
 * trasmettitore funzionante, necessario a captare il cargo.
 *
 * <p>La classe incapsula lo stato dell'enigma e la sua logica; gli effetti
 * di presentazione (immagine di scena, avanzamento del capitolo, trasmissione
 * sulla radio DHARMA) restano a carico di {@link GameEngine}.
 */
final class RadioPuzzle {

    /** Componenti consegnati nel Cigno: nome e descrizione. */
    private static final String[][] COMPONENTS = {
        {"Radio danneggiata", "Radio del cockpit: mancano alimentazione, antenna e fusibile."},
        {"Batteria DHARMA", "Batteria recuperata dall'armadietto del Cigno."},
        {"Cavo antenna", "Cavo coassiale per l'antenna della radio."},
        {"Fusibile", "Fusibile DHARMA di ricambio."}
    };

    private boolean batteryInstalled;
    private boolean antennaInstalled;
    private boolean fuseInstalled;
    private boolean repaired;
    private boolean messageReceived;

    /** {@return true se la batteria e' stata installata} */
    boolean isBatteryInstalled() {
        return batteryInstalled;
    }

    /** {@return true se l'antenna e' stata installata} */
    boolean isAntennaInstalled() {
        return antennaInstalled;
    }

    /** {@return true se il fusibile e' stato installato} */
    boolean isFuseInstalled() {
        return fuseInstalled;
    }

    /** {@return true se la radio e' stata riparata} */
    boolean isRepaired() {
        return repaired;
    }

    /** {@return true se il messaggio radio e' gia' stato ascoltato} */
    boolean isMessageReceived() {
        return messageReceived;
    }

    /** Segna il messaggio radio come ascoltato. */
    void markMessageReceived() {
        messageReceived = true;
    }

    /**
     * Ripristina lo stato dell'enigma da un salvataggio.
     * @param battery batteria installata
     * @param antenna antenna installata
     * @param fuse fusibile installato
     * @param isRepaired radio riparata
     * @param isMessageReceived messaggio gia' ascoltato
     */
    void restore(boolean battery, boolean antenna, boolean fuse,
                 boolean isRepaired, boolean isMessageReceived) {
        this.batteryInstalled = battery;
        this.antennaInstalled = antenna;
        this.fuseInstalled = fuse;
        this.repaired = isRepaired;
        this.messageReceived = isMessageReceived;
    }

    /**
     * Consegna i componenti mancanti al giocatore. Salta i pezzi gia' raccolti
     * per conto suo e deposita nella stanza quelli che non entrano in un
     * inventario pieno, cosi' il racconto non promette oggetti mai consegnati.
     * @param player il giocatore
     * @return il testo da mostrare, coerente con cio' che e' stato consegnato
     */
    String grantComponents(Player player) {
        if (repaired || player.hasItem("trasmettitore")) {
            return "";
        }

        List<String> consegnati = new ArrayList<>();
        List<String> nonEntrati = new ArrayList<>();
        for (String[] component : COMPONENTS) {
            String nome = component[0];
            if (player.hasItem(nome)) {
                continue; // gia' recuperato dal giocatore: niente doppioni
            }
            Item pezzo = new Item(nome, component[1], true, Item.ItemType.STRUMENTO, -1);
            if (player.addItem(pezzo)) {
                consegnati.add(nome);
            } else {
                // Inventario pieno: il pezzo resta nella stanza, recuperabile
                // con 'prendi' dopo aver liberato spazio.
                Room stanza = player.getCurrentRoom();
                if (stanza != null) {
                    stanza.addItem(pezzo);
                }
                nonEntrati.add(nome);
            }
        }

        StringBuilder testo = new StringBuilder();
        if (!consegnati.isEmpty()) {
            testo.append("Frughi nell'armadietto DHARMA e recuperi: ")
                 .append(String.join(", ", consegnati)).append(".\n")
                 .append("Sayid annuisce: 'Con questi rimettiamo in piedi il trasmettitore.'\n\n");
        } else if (nonEntrati.isEmpty()) {
            testo.append("Nell'armadietto DHARMA non c'e' nulla che tu non abbia gia'.\n\n");
        }
        if (!nonEntrati.isEmpty()) {
            testo.append("Hai le mani troppo piene per prendere: ")
                 .append(String.join(", ", nonEntrati)).append(".\n")
                 .append("Libera spazio con 'lascia [oggetto]': i pezzi restano nel Cigno.\n\n");
        }
        return testo.toString();
    }

    /**
     * Monta un componente sulla radio, consumandolo dall'inventario.
     * @param player il giocatore
     * @param itemName nome dell'oggetto da montare
     * @param part componente corrispondente
     * @return esito dell'operazione da mostrare al giocatore
     */
    String installPart(Player player, String itemName, RadioPart part) {
        if (repaired) {
            return "La radio e' gia' stata riparata.\n" +
                   "Prova a usare il trasmettitore.";
        }
        if (!player.hasItem("radio")) {
            return "Ti serve prima la radio danneggiata del cockpit.\n" +
                   "Cerca nella giungla vicino alla cabina schiantata.";
        }
        if (player.removeItem(itemName) == null) {
            return "Non hai " + itemName + " nell'inventario.";
        }

        String montaggio;
        switch (part) {
            case BATTERIA:
                batteryInstalled = true;
                montaggio = "Inserisci la batteria DHARMA nel vano della radio.\n";
                break;
            case ANTENNA:
                antennaInstalled = true;
                montaggio = "Colleghi il cavo antenna al circuito spezzato.\n";
                break;
            case FUSIBILE:
            default:
                fuseInstalled = true;
                montaggio = "Sostituisci il fusibile bruciato.\n";
                break;
        }

        return completeIfReady(player, montaggio + getRepairStatus());
    }

    // Se i tre componenti sono montati, la radio diventa un trasmettitore.
    private String completeIfReady(Player player, String currentMessage) {
        if (!batteryInstalled || !antennaInstalled || !fuseInstalled) {
            return currentMessage;
        }

        repaired = true;
        player.removeItem("Radio danneggiata");
        player.addItem(new Item("Trasmettitore riparato",
            "Radio del cockpit riparata con componenti DHARMA.",
            true, Item.ItemType.STRUMENTO, -1));

        return currentMessage + "\n" +
               "La radio gracchia, poi prende vita.\n" +
               "Sayid sorride appena: 'Ora possiamo ascoltare l'isola.'\n" +
               "Hai ottenuto: Trasmettitore riparato.";
    }

    /**
     * Usa il trasmettitore fuori dal capitolo del Cargo.
     * @param player il giocatore
     * @return il testo della trasmissione, o le indicazioni su cosa manca
     */
    String useTransmitter(Player player) {
        if (!repaired) {
            if (player.hasItem("radio")) {
                return "La radio non e' ancora pronta.\n" + getRepairStatus();
            }
            return "Non hai una radio funzionante.\n" +
                   "La cabina di pilotaggio nella giungla potrebbe avere qualcosa.";
        }
        if (!player.hasItem("trasmettitore")) {
            return "Il trasmettitore riparato non e' nel tuo inventario.";
        }
        if (messageReceived) {
            return "Risintonizzi il trasmettitore.\n" +
                   "La stessa voce disturbata ripete: '...Orchidea... cargo... non fidatevi degli Altri...'";
        }

        messageReceived = true;
        return " ACCENDI IL TRASMETTITORE\n\n" +
               "KRRR... KRRR...\n" +
               "Tra scariche e fischi, una voce lontana emerge:\n\n" +
               "\"...stazione Fiamma compromessa...\n" +
               "...l'Orchidea non deve cadere in mano al cargo...\n" +
               "...non fidatevi degli Altri...\"\n\n" +
               "Poi solo rumore bianco.\n" +
               "Ora sai che l'Orchidea non e' una leggenda.";
    }

    /** {@return il riepilogo dei componenti montati e mancanti} */
    String getRepairStatus() {
        return "\nStato riparazione:\n" +
               "• Alimentazione: " + (batteryInstalled ? "OK" : "manca batteria") + "\n" +
               "• Antenna: " + (antennaInstalled ? "OK" : "manca cavo antenna") + "\n" +
               "• Circuito: " + (fuseInstalled ? "OK" : "manca fusibile") + "\n";
    }

    /** Componenti montabili sulla radio del cockpit. */
    enum RadioPart {
        /** Alimentazione. */
        BATTERIA,
        /** Cavo d'antenna. */
        ANTENNA,
        /** Fusibile del circuito. */
        FUSIBILE
    }
}
