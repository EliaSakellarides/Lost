package com.lost.cards;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * Mazzo locale di 52 carte mescolate. Usato come riserva quando la
 * Deck of Cards API non e' raggiungibile, e nei test (nessuna rete).
 */
public final class LocalCardSource implements CardSource {

    private static final String[] RANKS = {
        "2", "3", "4", "5", "6", "7", "8", "9", "10", "JACK", "QUEEN", "KING", "ACE"
    };
    private static final String[] SUITS = {"HEARTS", "SPADES", "DIAMONDS", "CLUBS"};

    private final Deque<Card> deck = new ArrayDeque<>();

    /** Crea un mazzo locale vuoto: va preparato con {@link #shuffleNewDeck()}. */
    public LocalCardSource() {
        // Nessuno stato da inizializzare oltre al mazzo vuoto.
    }

    @Override
    public void shuffleNewDeck() {
        List<Card> cards = new ArrayList<>();
        for (String suit : SUITS) {
            for (String rank : RANKS) {
                cards.add(new Card(rank, suit));
            }
        }
        Collections.shuffle(cards);
        deck.clear();
        deck.addAll(cards);
    }

    @Override
    public List<Card> draw(int count) {
        if (deck.isEmpty()) {
            shuffleNewDeck();
        }
        List<Card> drawn = new ArrayList<>();
        for (int i = 0; i < count && !deck.isEmpty(); i++) {
            drawn.add(deck.poll());
        }
        return drawn;
    }

    @Override
    public boolean isOnline() {
        return false;
    }
}
