package com.lost.minigames;

import com.lost.cards.Card;
import com.lost.cards.CardSource;
import com.lost.cards.RemoteDeckOfCardsSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Minigioco di blackjack contro Sawyer. Le carte arrivano da una
 * {@link CardSource}: di norma la Deck of Cards API (consumo di API REST
 * esterna), con ripiego locale se la rete manca.
 *
 * <p>Regole: ci si avvicina a 21 senza superarlo; figure valgono 10,
 * l'Asso 11 o 1. Il banco (Sawyer) pesca fino a 17. Il pareggio va al banco.
 */
public final class BlackjackGame implements MiniGame {

    private final CardSource cards;
    private MiniGameState state;
    private final List<Card> playerHand = new ArrayList<>();
    private final List<Card> dealerHand = new ArrayList<>();
    private boolean playerWon;

    /** Costruttore di gioco: usa l'API esterna (con ripiego locale). */
    public BlackjackGame() {
        this(new RemoteDeckOfCardsSource());
    }

    /**
     * Crea il minigioco con una sorgente di carte specifica.
     * @param source sorgente delle carte (iniettabile per i test offline)
     */
    public BlackjackGame(CardSource source) {
        this.cards = source;
        // Niente shuffle qui: evitiamo chiamate di rete alla costruzione
        // dell'engine. reset() (chiamato all'avvio del minigioco) prepara il mazzo.
        this.state = MiniGameState.PENDING;
    }

    @Override
    public String getName() {
        return "Blackjack con Sawyer";
    }

    @Override
    public String getInstructions() {
        return "Avvicinati a 21 senza superarlo. Figure = 10, Asso = 11 o 1.\n" +
               "Scrivi 'carta' per pescare, 'stai' per fermarti.";
    }

    @Override
    public MiniGameState getState() {
        return state;
    }

    @Override
    public void reset() {
        state = MiniGameState.IN_PROGRESS;
        playerHand.clear();
        dealerHand.clear();
        playerWon = false;
        cards.shuffleNewDeck();
        playerHand.addAll(cards.draw(2));
        dealerHand.addAll(cards.draw(1));
        if (handTotal(playerHand) == 21) {
            // Blackjack naturale: si va subito allo showdown.
            stand();
        }
    }

    @Override
    public String handleButtonInput(String button) {
        if (state != MiniGameState.IN_PROGRESS) {
            return getCurrentDisplay();
        }
        if ("A".equals(button)) {
            return hit();
        }
        if ("B".equals(button)) {
            return stand();
        }
        return getCurrentDisplay();
    }

    @Override
    public String handleTextInput(String text) {
        if (state != MiniGameState.IN_PROGRESS) {
            return getCurrentDisplay();
        }
        String t = text.toLowerCase().trim();
        if (t.contains("carta") || t.contains("pesca") || t.contains("hit")) {
            return hit();
        }
        if (t.contains("stai") || t.contains("fermo") || t.contains("stand") || t.contains("basta")) {
            return stand();
        }
        return "Scrivi 'carta' per pescare o 'stai' per fermarti.\n\n" + getCurrentDisplay();
    }

    private String hit() {
        playerHand.addAll(cards.draw(1));
        int total = handTotal(playerHand);
        if (total > 21) {
            state = MiniGameState.LOST;
            playerWon = false;
            return "Peschi " + last(playerHand) + ". Sballi con " + total + "!\n" +
                   "Sawyer sogghigna: 'Sfortuna, dottore.'\n\n" + showdownView();
        }
        return "Peschi " + last(playerHand) + ".\n\n" + getCurrentDisplay();
    }

    private String stand() {
        while (handTotal(dealerHand) < 17) {
            dealerHand.addAll(cards.draw(1));
        }
        int player = handTotal(playerHand);
        int dealer = handTotal(dealerHand);
        if (dealer > 21 || player > dealer) {
            state = MiniGameState.WON;
            playerWon = true;
        } else {
            // Pareggio incluso: Sawyer si tiene i pari.
            state = MiniGameState.LOST;
            playerWon = false;
        }
        return showdownView();
    }

    private String showdownView() {
        return "CARTE SCOPERTE\n" +
               "Tu:     " + handLabels(playerHand) + "  = " + handTotal(playerHand) + "\n" +
               "Sawyer: " + handLabels(dealerHand) + "  = " + handTotal(dealerHand);
    }

    @Override
    public String getCurrentDisplay() {
        if (playerHand.isEmpty()) {
            return getInstructions();
        }
        if (state == MiniGameState.IN_PROGRESS) {
            return "Le tue carte: " + handLabels(playerHand) + "  (totale " + handTotal(playerHand) + ")\n" +
                   "Sawyer mostra: " + dealerHand.get(0).shortLabel() + "\n\n" +
                   "'carta' o 'stai'?";
        }
        return showdownView();
    }

    @Override
    public String getButtonALabel() {
        return "Carta";
    }

    @Override
    public String getButtonBLabel() {
        return "Stai";
    }

    @Override
    public String getButtonCLabel() {
        return "";
    }

    /** {@return true se l'ultima mano e' stata vinta dal giocatore} */
    public boolean playerWon() {
        return playerWon;
    }

    /** {@return true se le carte arrivano dall'API online, false se dal mazzo locale} */
    public boolean isOnline() {
        return cards.isOnline();
    }

    /** {@return le carte del giocatore, in sola lettura} */
    public List<Card> getPlayerHand() {
        return Collections.unmodifiableList(playerHand);
    }

    /** {@return le carte scoperte di Sawyer, in sola lettura} */
    public List<Card> getDealerHand() {
        return Collections.unmodifiableList(dealerHand);
    }

    /** {@return il totale della mano del giocatore} */
    public int getPlayerTotal() {
        return handTotal(playerHand);
    }

    /** {@return il totale delle carte scoperte di Sawyer} */
    public int getDealerTotal() {
        return handTotal(dealerHand);
    }

    private static int handTotal(List<Card> hand) {
        int total = 0;
        int aces = 0;
        for (Card card : hand) {
            total += card.blackjackValue();
            if (card.isAce()) {
                aces++;
            }
        }
        while (total > 21 && aces > 0) {
            total -= 10;
            aces--;
        }
        return total;
    }

    private static String handLabels(List<Card> hand) {
        StringBuilder sb = new StringBuilder();
        for (Card card : hand) {
            if (sb.length() > 0) {
                sb.append(", ");
            }
            sb.append(card.shortLabel());
        }
        return sb.toString();
    }

    private static String last(List<Card> hand) {
        return hand.get(hand.size() - 1).shortLabel();
    }
}
