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

    /** {@return etichetta breve della carta, es. "A di picche", "10 di cuori"} */
    public String shortLabel() {
        return rankSymbol() + " di " + suitName();
    }

    /** {@return true se il seme e' rosso (cuori o quadri)} */
    public boolean isRed() {
        return "HEARTS".equals(suit) || "DIAMONDS".equals(suit);
    }

    /** {@return il valore abbreviato, es. "A", "K", "10"} */
    public String rankSymbol() {
        switch (rank) {
            case "ACE": return "A";
            case "KING": return "K";
            case "QUEEN": return "Q";
            case "JACK": return "J";
            default: return rank;
        }
    }

    // Per il testo: il font del gioco non contiene i simboli dei semi.
    private String suitName() {
        switch (suit) {
            case "HEARTS": return "cuori";
            case "DIAMONDS": return "quadri";
            case "CLUBS": return "fiori";
            case "SPADES": return "picche";
            default: return "?";
        }
    }

    /** {@return il simbolo del seme, es. "♠"} */
    public String suitSymbol() {
        switch (suit) {
            case "HEARTS": return "♥";
            case "DIAMONDS": return "♦";
            case "CLUBS": return "♣";
            case "SPADES": return "♠";
            default: return "?";
        }
    }
}
