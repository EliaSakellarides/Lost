package com.lost.cards;

import java.util.List;

/**
 * Sorgente di carte per i giochi di carte (blackjack).
 * Implementata sia da una sorgente remota (Deck of Cards API) sia da
 * una locale di riserva, cosi' il gioco funziona anche senza rete.
 */
public interface CardSource {

    /** Prepara/mescola un nuovo mazzo. */
    void shuffleNewDeck();

    /**
     * Pesca un certo numero di carte dal mazzo corrente.
     * @param count quante carte pescare
     * @return le carte pescate (al piu' {@code count})
     */
    List<Card> draw(int count);

    /** {@return true se le carte arrivano dall'API online, false se dal mazzo locale} */
    boolean isOnline();
}
