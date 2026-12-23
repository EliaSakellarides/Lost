package com.lost.graphics;

import com.lost.cards.Card;
import com.lost.minigames.BlackjackGame;
import com.lost.minigames.MiniGameState;

import java.awt.*;
import java.util.List;

/**
 * Disegna sulla scena le carte della partita a blackjack: a sinistra la
 * mano del giocatore, a destra quella di Sawyer.
 */
public final class CardPainter {
    private static final int MARGIN = 24;
    private static final int GAP = 10;
    private static final int LABEL_HEIGHT = 30;
    private static final Color CARD_COLOR = new Color(240, 232, 210);
    private static final Color CARD_BACK_COLOR = new Color(120, 35, 35);
    private static final Color RED_SUIT_COLOR = new Color(180, 30, 30);
    private static final Color BLACK_SUIT_COLOR = new Color(25, 25, 25);

    private CardPainter() {
    }

    /**
     * Disegna le due mani nella parte bassa dell'immagine di scena.
     * @param g contesto grafico su cui disegnare
     * @param game partita in corso
     * @param scene area occupata dall'immagine di scena
     */
    public static void paint(Graphics2D g, BlackjackGame game, Rectangle scene) {
        // La seconda carta di Sawyer resta coperta finche' la mano e' aperta
        boolean covered = game.getState() == MiniGameState.IN_PROGRESS;
        int handWidth = (scene.width - 3 * MARGIN) / 2;

        paintHand(g, game.getPlayerHand(), false, "TU: " + game.getPlayerTotal(),
            scene.x + MARGIN, handWidth, scene);
        paintHand(g, game.getDealerHand(), covered,
            "SAWYER: " + game.getDealerTotal() + (covered ? " + ?" : ""),
            scene.x + 2 * MARGIN + handWidth, handWidth, scene);
    }

    private static void paintHand(Graphics2D g, List<Card> hand, boolean covered,
                                  String label, int x, int maxWidth, Rectangle scene) {
        int cardHeight = (int) (scene.height * 0.42);
        int cardWidth = (int) (cardHeight * 0.7);
        int y = scene.y + scene.height - cardHeight - 14;
        int count = hand.size() + (covered ? 1 : 0);

        // Con molte carte in mano si sovrappongono invece di uscire dalla scena
        int step = cardWidth + GAP;
        if (count > 1) {
            step = Math.min(step, (maxWidth - cardWidth) / (count - 1));
        }

        g.setFont(GameFonts.retroBold(26f));
        int labelWidth = g.getFontMetrics().stringWidth(label) + 20;
        g.setColor(new Color(0, 0, 0, 200));
        g.fillRoundRect(x, y - LABEL_HEIGHT - 6, labelWidth, LABEL_HEIGHT, 8, 8);
        g.setColor(FullScreenRenderer.TITLE_COLOR);
        g.drawString(label, x + 10, y - 14);

        for (int i = 0; i < count; i++) {
            Card card = i < hand.size() ? hand.get(i) : null;
            paintCard(g, card, x + i * step, y, cardWidth, cardHeight);
        }
    }

    // Una carta null e' disegnata coperta.
    private static void paintCard(Graphics2D g, Card card, int x, int y, int w, int h) {
        g.setColor(card == null ? CARD_BACK_COLOR : CARD_COLOR);
        g.fillRoundRect(x, y, w, h, 10, 10);
        g.setStroke(new BasicStroke(2));
        g.setColor(Color.BLACK);
        g.drawRoundRect(x, y, w, h, 10, 10);

        if (card == null) {
            g.setColor(CARD_COLOR);
            g.drawRoundRect(x + 6, y + 6, w - 12, h - 12, 6, 6);
            return;
        }

        g.setColor(card.isRed() ? RED_SUIT_COLOR : BLACK_SUIT_COLOR);
        g.setFont(GameFonts.retroBold(h * 0.36f));
        g.drawString(card.rankSymbol(), x + 7, y + (int) (h * 0.3));

        // Il font retro' non contiene i semi: si usa quello di sistema
        g.setFont(new Font(Font.DIALOG, Font.PLAIN, (int) (h * 0.46)));
        int suitWidth = g.getFontMetrics().stringWidth(card.suitSymbol());
        g.drawString(card.suitSymbol(), x + (w - suitWidth) / 2, y + (int) (h * 0.85));
    }
}
