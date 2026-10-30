package com.lost.cards;

/**
 * Una carta da gioco, con il valore ai fini del blackjack.
 * Il formato di rank/suit segue quello della Deck of Cards API
 * (es. rank "ACE"/"KING"/"10", suit "HEARTS"/"SPADES").
 */
public final class Card {

    private final String rank;
    private final String suit;

    /**
     * Crea una carta dal valore e dal seme restituiti dall'API.
     * @param rank valore della carta ("ACE", "KING", "QUEEN", "JACK", "2".."10")
     * @param suit seme ("HEARTS", "SPADES", "DIAMONDS", "CLUBS")
     */
    public Card(String rank, String suit) {
        this.rank = rank;
        this.suit = suit;
    }

    /** {@return il valore base ai fini del blackjack (l'Asso conta 11)} */
    public int blackjackValue() {
        switch (rank) {
            case "ACE":
                return 11;
            case "KING":
            case "QUEEN":
            case "JACK":
                return 10;
            default:
                try {
                    return Integer.parseInt(rank);
                } catch (NumberFormatException e) {
                    return 0;
                }
        }
    }

    /** {@return true se la carta e' un Asso} */
    public boolean isAce() {
        return "ACE".equals(rank);
    }

    /** {@return etichetta breve della carta, es. "A♠", "10♥", "K♣"} */
    public String shortLabel() {
        return rankSymbol() + suitSymbol();
    }

    private String rankSymbol() {
        switch (rank) {
            case "ACE": return "A";
            case "KING": return "K";
            case "QUEEN": return "Q";
            case "JACK": return "J";
            default: return rank;
        }
    }

    private String suitSymbol() {
        switch (suit) {
            case "HEARTS": return "♥";
            case "DIAMONDS": return "♦";
            case "CLUBS": return "♣";
            case "SPADES": return "♠";
            default: return "?";
        }
    }
}
