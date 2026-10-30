package com.lost.engine;

import java.util.*;

/**
 * Rappresenta un capitolo/livello del gioco
 */
public class Level {
    private String key;
    private String title;
    private String prompt;
    private List<String> acceptableAnswers;
    private String hint;
    private Map<String, String> choices; // A -> risposta, B -> risposta, C -> risposta
    private String miniGameKey; // chiave del mini gioco opzionale (es. "jungle_tracking")
    private String quickAnswerLabel; // etichetta del bottone rapido nei capitoli a risposta libera
    private final List<String> choiceKeywords = new ArrayList<>(); // parole chiave extra per la scelta corretta

    /**
     * Crea un capitolo a risposta libera.
     * @param key chiave identificativa del capitolo
     * @param title titolo del capitolo
     * @param prompt testo narrativo/domanda del capitolo
     * @param acceptableAnswers risposte accettate (case insensitive)
     * @param hint suggerimento mostrato in caso di errore
     */
    public Level(String key, String title, String prompt, List<String> acceptableAnswers, String hint) {
        this.key = key;
        this.title = title;
        this.prompt = prompt;
        this.acceptableAnswers = new ArrayList<>();
        for (String a : acceptableAnswers) this.acceptableAnswers.add(a.toLowerCase());
        this.hint = hint;
        this.choices = null;
    }

    /**
     * Crea un capitolo a scelte multiple (A/B/C).
     * @param key chiave identificativa del capitolo
     * @param title titolo del capitolo
     * @param prompt testo narrativo/domanda del capitolo
     * @param choices mappa lettera - testo dell'opzione
     * @param correctChoice lettera della scelta corretta
     * @param hint suggerimento mostrato in caso di errore
     */
    public Level(String key, String title, String prompt, Map<String, String> choices, String correctChoice, String hint) {
        this.key = key;
        this.title = title;
        this.prompt = prompt;
        this.acceptableAnswers = new ArrayList<>();
        this.acceptableAnswers.add(correctChoice.toLowerCase());
        this.hint = hint;
        this.choices = choices;
    }

    /** {@return la chiave identificativa del capitolo} */
    public String getKey() { return key; }
    /** {@return il titolo del capitolo} */
    public String getTitle() { return title; }
    /** {@return il testo narrativo/domanda del capitolo} */
    public String getPrompt() { return prompt; }
    /** {@return il suggerimento per il giocatore} */
    public String getHint() { return hint; }
    /** {@return le opzioni A/B/C, null se il capitolo e' a risposta libera} */
    public Map<String, String> getChoices() { return choices; }
    /** {@return true se il capitolo prevede scelte multiple} */
    public boolean hasChoices() { return choices != null && !choices.isEmpty(); }
    /** {@return la chiave del mini gioco associato, null se assente} */
    public String getMiniGameKey() { return miniGameKey; }
    /**
     * Associa un mini gioco al capitolo.
     * @param miniGameKey chiave del mini gioco (es. "jungle_tracking")
     */
    public void setMiniGameKey(String miniGameKey) { this.miniGameKey = miniGameKey; }
    /** {@return true se il capitolo ha un mini gioco associato} */
    public boolean hasMiniGame() { return miniGameKey != null && !miniGameKey.isEmpty(); }
    /** {@return l'etichetta del bottone rapido, null se il capitolo non lo prevede} */
    public String getQuickAnswerLabel() { return quickAnswerLabel; }
    /**
     * Imposta l'etichetta del bottone rapido per i capitoli a risposta libera
     * di tipo conferma (es. FINE, PRENDI). Premendo il bottone viene
     * inviata la risposta "a", che il capitolo deve accettare.
     * @param quickAnswerLabel testo del bottone
     */
    public void setQuickAnswerLabel(String quickAnswerLabel) { this.quickAnswerLabel = quickAnswerLabel; }

    /**
     * Aggiunge parole chiave extra che identificano la scelta corretta,
     * utili quando il giocatore scrive la risposta invece di premere un
     * pulsante (es. "no", "mente" per "No, sta mentendo").
     * @param keywords parole chiave da accettare per la scelta corretta
     */
    public void addChoiceKeywords(String... keywords) {
        for (String k : keywords) {
            if (k != null && !k.trim().isEmpty()) {
                choiceKeywords.add(k.trim().toLowerCase());
            }
        }
    }

    /**
     * Verifica se una risposta del giocatore e' corretta.
     * Nei capitoli a scelta non si premono piu' A/B/C: il giocatore scrive
     * una parola della scelta giusta (es. "fuoco", "48", "fuggire"). Si
     * accetta il testo completo dell'opzione, una sua parola distintiva
     * (non condivisa con le altre opzioni), eventuali parole chiave extra e,
     * per compatibilita'/accessibilita', anche la lettera esatta.
     * I capitoli a risposta libera accettano l'esatto o le sottostringhe lunghe.
     * @param answer risposta del giocatore
     * @return true se la risposta e' accettata
     */
    public boolean checkAnswer(String answer) {
        if (answer == null) return false;
        String a = answer.trim().toLowerCase();
        if (a.isEmpty()) return false;

        if (hasChoices()) {
            // Lettera esatta: l'interfaccia non mostra piu' A/B/C, ma chi
            // digita la lettera viene comunque compreso.
            for (String ok : acceptableAnswers) {
                if (a.equals(ok)) return true;
            }
            // Parole chiave extra definite per la scelta corretta.
            for (String kw : choiceKeywords) {
                if (matchesKeyword(a, kw)) return true;
            }
            // Testo della scelta corretta e sue parole distintive.
            String correctText = correctChoiceText();
            if (correctText != null) {
                if (a.equals(correctText)) return true;
                Set<String> otherWords = wordsOfOtherChoices();
                for (String token : tokenize(correctText)) {
                    if (token.length() >= 3 && !otherWords.contains(token)
                            && matchesKeyword(a, token)) {
                        return true;
                    }
                }
            }
            return false;
        }

        for (String ok : acceptableAnswers) {
            if (a.equals(ok)) return true;
            // Il match parziale vale solo per risposte lunghe: altrimenti
            // qualsiasi testo contenente "a" o "ok" verrebbe accettato.
            if (ok.length() >= 4 && a.contains(ok)) return true;
        }
        return false;
    }

    // La parola chiave e' accettata se digitata esattamente, oppure (se
    // abbastanza lunga) se compare dentro la frase scritta dal giocatore.
    private boolean matchesKeyword(String answer, String keyword) {
        if (answer.equals(keyword)) return true;
        return keyword.length() >= 4 && answer.contains(keyword);
    }

    // Testo (minuscolo) dell'opzione corretta, ricavato dalla lettera salvata.
    private String correctChoiceText() {
        if (acceptableAnswers.isEmpty() || choices == null) return null;
        String text = choices.get(acceptableAnswers.get(0).toUpperCase());
        return text == null ? null : text.toLowerCase();
    }

    // Insieme delle parole delle opzioni SBAGLIATE: servono a scartare i
    // termini ambigui (es. "premere" presente sia in A che in B).
    private Set<String> wordsOfOtherChoices() {
        Set<String> words = new HashSet<>();
        String correctLetter = acceptableAnswers.isEmpty() ? "" : acceptableAnswers.get(0).toUpperCase();
        for (Map.Entry<String, String> e : choices.entrySet()) {
            if (e.getKey().equalsIgnoreCase(correctLetter)) continue;
            words.addAll(tokenize(e.getValue().toLowerCase()));
        }
        return words;
    }

    // Spezza un testo nelle sue parole (lettere e cifre), ignorando la punteggiatura.
    private List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<>();
        for (String t : text.split("[^a-z0-9àèéìòù]+")) {
            if (!t.isEmpty()) tokens.add(t);
        }
        return tokens;
    }
}
