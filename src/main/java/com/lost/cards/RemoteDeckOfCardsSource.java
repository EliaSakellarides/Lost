package com.lost.cards;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Sorgente di carte che CONSUMA l'API REST esterna Deck of Cards
 * (https://deckofcardsapi.com): mescola un mazzo e pesca le carte via HTTP.
 * Se la rete o l'API non rispondono, ripiega in modo trasparente su un
 * {@link LocalCardSource}, cosi' il gioco non dipende dalla connessione.
 */
public final class RemoteDeckOfCardsSource implements CardSource {

    private static final String BASE = "https://deckofcardsapi.com/api/deck/";

    private final HttpClient http = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(3))
        .build();

    private String deckId;
    /** Non null quando si gioca offline: tutte le pescate passano da qui. */
    private LocalCardSource fallback;

    /** Crea il client verso la Deck of Cards API. */
    public RemoteDeckOfCardsSource() {
        // L'HttpClient e' creato nell'inizializzatore di campo.
    }

    @Override
    public void shuffleNewDeck() {
        deckId = null;
        fallback = null;
        try {
            JsonObject obj = getJson(BASE + "new/shuffle/?deck_count=1");
            if (obj != null && obj.has("deck_id")) {
                deckId = obj.get("deck_id").getAsString();
            }
        } catch (Exception ignored) {
            // si ripiega sul mazzo locale qui sotto
        }
        if (deckId == null) {
            goLocal();
        }
    }

    @Override
    public List<Card> draw(int count) {
        if (fallback != null) {
            return fallback.draw(count);
        }
        try {
            JsonObject obj = getJson(BASE + deckId + "/draw/?count=" + count);
            if (obj != null && obj.has("cards")) {
                List<Card> cards = new ArrayList<>();
                for (JsonElement element : obj.getAsJsonArray("cards")) {
                    JsonObject card = element.getAsJsonObject();
                    cards.add(new Card(
                        card.get("value").getAsString(),
                        card.get("suit").getAsString()));
                }
                if (cards.size() == count) {
                    return cards;
                }
            }
        } catch (Exception ignored) {
            // qualunque problema -> mazzo locale
        }
        goLocal();
        return fallback.draw(count);
    }

    @Override
    public boolean isOnline() {
        return fallback == null;
    }

    private void goLocal() {
        fallback = new LocalCardSource();
        fallback.shuffleNewDeck();
    }

    private JsonObject getJson(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofSeconds(4))
            .GET()
            .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            return null;
        }
        return JsonParser.parseString(response.body()).getAsJsonObject();
    }
}
