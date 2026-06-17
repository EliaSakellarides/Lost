package com.lost.gui;

import com.lost.engine.GameEngine;
import com.lost.graphics.GameFonts;
import com.lost.graphics.FullScreenRenderer;
import com.lost.graphics.TextColorizer;
import com.lost.minigames.MiniGame;
import com.lost.save.GameSave;
import com.lost.save.GameSaveInstance;
import com.lost.save.GameState;
import com.lost.records.GameRecord;
import com.lost.records.RecordService;

import java.util.List;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

/**
 * GUI fullscreen per Lost
 * Ispirata alla serie TV LOST
 */
public class FullScreenGUI extends JFrame {
    /** Motore di gioco interrogato per ogni comando. */
    private GameEngine engine;
    /** Renderer dell'immagine di scena e del layout grafico. */
    private FullScreenRenderer renderer;
    /** Pannello centrale con il rendering custom della scena. */
    private GamePanel gamePanel;

    // Componenti UI
    /** Casella di testo per i comandi liberi. */
    private JTextField inputField;
    /** Bottoni delle scelte rapide A, B e C. */
    private JButton btnA, btnB, btnC;
    /** Bottone che prosegue la storia. */
    private JButton btnAdvance;
    /** Bottone che mostra l'inventario. */
    private JButton btnInventory;
    /** Bottone che mostra lo stato del giocatore. */
    private JButton btnStatus;
    /** Area HTML del testo narrativo colorato. */
    private JTextPane textPane;
    /** Scroll del testo narrativo. */
    private JScrollPane textScrollPane;

    // Stato display
    /** Testo correntemente mostrato. */
    private String currentText = "";
    /** Titolo del capitolo mostrato sopra il testo. */
    private String currentTitle = "";
    /** Chiave della stanza corrente (per la barra di stato). */
    private String currentLocation = "spiaggia";
    /** Chiave dell'immagine di scena corrente. */
    private String currentImageKey = "spiaggia";
    /** True mentre la sequenza introduttiva e' in corso. */
    private boolean introRunning = false;
    /** Evita di mostrare due volte il dialog di vittoria. */
    private boolean victoryDialogShown = false;
    /** Evita di mostrare due volte il dialog di game over. */
    private boolean gameOverDialogShown = false;
    /** Evita di registrare due volte il record di completamento. */
    private boolean completionRecordSaved = false;
    /** Inizio partita, per il tempo di completamento. */
    private long gameStartMillis = 0L;

    // Countdown della stazione Il Cigno (capitolo 9)
    /** Etichetta del countdown sovrapposta alla scena. */
    private JLabel swanCountdownLabel;
    /** Timer al secondo del countdown del Cigno. */
    private Timer swanCountdownTimer;
    /** Secondi rimanenti del countdown (parte da 108, i Numeri). */
    private int swanSecondsLeft;
    /** True mentre il countdown del Cigno e' attivo. */
    private boolean swanActive = false;
    /** Chiave immagine del capitolo del Cigno. */
    private static final String SWAN_KEY = "cap9_swan";

    // Effetto macchina da scrivere
    /** Timer che rivela il testo un po' alla volta. */
    private Timer typewriterTimer;
    /** Testo completo in corso di digitazione. */
    private String typewriterFullText = "";
    /** Quanti caratteri del testo sono gia' visibili. */
    private int typewriterIndex = 0;
    /** Caratteri rivelati a ogni tick: 1 alla volta per un effetto fluido. */
    private static final int TYPEWRITER_CHARS_PER_TICK = 1;
    /** Millisecondi tra un tick e l'altro (ritmo piacevole, non a scatti). */
    private static final int TYPEWRITER_TICK_MS = 18;

    // Etichette originali dei bottoni
    private static final String DEFAULT_BTN_A = "A";
    private static final String DEFAULT_BTN_B = "B";
    private static final String DEFAULT_BTN_C = "C";

    // Dimensioni schermo
    /** Larghezza iniziale della finestra. */
    private int screenWidth;
    /** Altezza iniziale della finestra. */
    private int screenHeight;

    // Pannello stato permanente
    /** Barra di stato permanente (giorno e luogo). */
    private StatusPanelFactory.StatusPanel statusPanel;
    /** Timer Swing che aggiorna la barra di stato. */
    private Timer statusUpdateTimer;
    /** Servizio della classifica dei record. */
    private RecordService recordService;
    /** Preferenza musica: sopravvive a nuove partite e caricamenti. */
    private boolean musicMuted = false;

    /** Crea la finestra principale e mostra la schermata del menu. */
    public FullScreenGUI() {
        screenWidth = 1024;
        screenHeight = 768;

        setTitle("LOST");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(true);
        setSize(screenWidth, screenHeight);
        setLocationRelativeTo(null);

        renderer = new FullScreenRenderer(screenWidth, screenHeight - 70);
        recordService = new RecordService();

        gamePanel = new GamePanel();
        gamePanel.setPreferredSize(new Dimension(screenWidth, screenHeight - 70));
        gamePanel.setLayout(null);

        // Etichetta del countdown del Cigno (nascosta finche' non serve)
        swanCountdownLabel = new JLabel("", SwingConstants.CENTER);
        swanCountdownLabel.setFont(GameFonts.retroBold(40f));
        swanCountdownLabel.setForeground(new Color(255, 80, 80));
        swanCountdownLabel.setOpaque(true);
        swanCountdownLabel.setBackground(new Color(0, 0, 0, 200));
        swanCountdownLabel.setBorder(BorderFactory.createLineBorder(new Color(120, 0, 0), 2));
        swanCountdownLabel.setVisible(false);
        gamePanel.add(swanCountdownLabel);

        // JTextPane per testo colorato HTML
        textPane = new JTextPane();
        textPane.setContentType("text/html");
        textPane.setEditable(false);
        textPane.setOpaque(false);
        textPane.setFocusable(false);
        // Un click sul testo completa la digitazione in corso
        textPane.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (isTypewriterRunning()) {
                    finishTypewriter();
                }
            }
        });

        textScrollPane = new JScrollPane(textPane);
        textScrollPane.setOpaque(false);
        textScrollPane.getViewport().setOpaque(false);
        textScrollPane.setBorder(null);
        textScrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        textScrollPane.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED);
        // Scrollbar sottile e scura
        textScrollPane.getVerticalScrollBar().setPreferredSize(new Dimension(6, 0));
        textScrollPane.getVerticalScrollBar().setOpaque(false);

        repositionTextPane();
        gamePanel.add(textScrollPane);

        setLayout(new BorderLayout());

        statusPanel = StatusPanelFactory.createPermanentStatusPanel(screenWidth);
        add(statusPanel.getPanel(), BorderLayout.NORTH);

        add(gamePanel, BorderLayout.CENTER);

        JPanel controlPanel = createControlPanel();
        add(controlPanel, BorderLayout.SOUTH);

        // Resize listener
        gamePanel.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                int w = gamePanel.getWidth();
                int h = gamePanel.getHeight();
                if (w > 0 && h > 0) {
                    renderer.updateLayout(w, h);
                    repositionTextPane();
                    repositionSwanLabel();
                    gamePanel.repaint();
                }
            }
        });

        setVisible(true);

        setupKeyBindings();

        statusUpdateTimer = new Timer(500, e -> statusPanel.update(engine, currentLocation));
        statusUpdateTimer.start();

        // askPlayerName viene chiamato solo se non si usa startGame()
        SwingUtilities.invokeLater(() -> {
            if (engine == null) askPlayerName();
        });
    }

    private JPanel createControlPanel() {
        JPanel panel = new JPanel();
        panel.setBackground(Color.BLACK);
        panel.setLayout(new FlowLayout(FlowLayout.CENTER, 8, 8));
        panel.setPreferredSize(new Dimension(screenWidth, 86));

        Font buttonFont = GameFonts.retroBold(20f);
        Color buttonBg = new Color(45, 130, 85);
        Color buttonFg = Color.WHITE;

        btnA = GuiButtonFactory.create("A", buttonFont, buttonBg, buttonFg);
        btnB = GuiButtonFactory.create("B", buttonFont, buttonBg, buttonFg);
        btnC = GuiButtonFactory.create("C", buttonFont, buttonBg, buttonFg);

        btnA.addActionListener(e -> processInput("A"));
        btnB.addActionListener(e -> processInput("B"));
        btnC.addActionListener(e -> processInput("C"));

        btnAdvance = GuiButtonFactory.create("AVANTI", buttonFont,
            new Color(50, 150, 100), buttonFg);
        btnAdvance.addActionListener(e -> submitInputOrAdvance());

        inputField = new JTextField(16);
        inputField.setFont(GameFonts.retroPlain(20f));
        inputField.setBackground(new Color(8, 8, 8));
        inputField.setForeground(Color.WHITE);
        inputField.setCaretColor(Color.WHITE);
        inputField.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(100, 150, 100), 2),
            BorderFactory.createEmptyBorder(5, 10, 5, 10)
        ));
        inputField.addActionListener(e -> {
            String text = inputField.getText().trim();
            if (!text.isEmpty()) {
                processInput(text);
                inputField.setText("");
            }
        });

        btnInventory = GuiButtonFactory.create("INV", buttonFont, buttonBg, buttonFg);
        btnStatus = GuiButtonFactory.create("STATO", buttonFont, buttonBg, buttonFg);
        JButton btnHelp = GuiButtonFactory.create("AIUTO", buttonFont, buttonBg, buttonFg);
        JButton btnExit = GuiButtonFactory.create("ESCI", buttonFont, new Color(180, 60, 60), buttonFg);

        JButton btnSave = GuiButtonFactory.create("SALVA", buttonFont, buttonBg, buttonFg);
        btnSave.addActionListener(e -> showSaveDialog());

        JButton btnMap = GuiButtonFactory.create("MAPPA", buttonFont, buttonBg, buttonFg);
        btnMap.setToolTipText("Mappa dell'isola");
        btnMap.addActionListener(e -> showMapDialog());

        JButton btnRecords = GuiButtonFactory.create("RECORD", buttonFont, buttonBg, buttonFg);
        btnRecords.setToolTipText("Record");
        btnRecords.addActionListener(e -> showRecordsDialog());

        JButton btnAudio = GuiButtonFactory.create("🔊",
            new Font(Font.DIALOG, Font.PLAIN, 20), buttonBg, buttonFg);
        btnAudio.setToolTipText("Attiva/disattiva la musica");
        btnAudio.addActionListener(e -> {
            musicMuted = !musicMuted;
            btnAudio.setText(musicMuted ? "🔇" : "🔊");
            if (engine != null) {
                engine.getAudioManager().setMusicEnabled(!musicMuted);
            }
        });

        btnInventory.addActionListener(e -> processInput("inventario"));
        btnStatus.addActionListener(e -> processInput("stato"));
        btnHelp.addActionListener(e -> processInput("aiuto"));
        btnExit.addActionListener(e -> {
            int choice = JOptionPane.showConfirmDialog(this,
                "Vuoi davvero uscire dall'isola?", "Esci", JOptionPane.YES_NO_OPTION);
            if (choice == JOptionPane.YES_OPTION) {
                System.exit(0);
            }
        });

        panel.add(Box.createHorizontalStrut(0));
        panel.add(btnA);
        panel.add(btnB);
        panel.add(btnC);
        panel.add(Box.createHorizontalStrut(8));
        panel.add(btnAdvance);
        panel.add(Box.createHorizontalStrut(8));
        panel.add(inputField);
        panel.add(Box.createHorizontalStrut(8));
        panel.add(btnSave);
        panel.add(btnMap);
        panel.add(btnRecords);
        panel.add(btnAudio);
        panel.add(btnInventory);
        panel.add(btnStatus);
        panel.add(btnHelp);
        panel.add(btnExit);

        return panel;
    }

    /**
     * Imposta le etichette dei tre pulsanti di scelta.
     * @param a etichetta del pulsante A
     * @param b etichetta del pulsante B
     * @param c etichetta del pulsante C
     */
    public void setButtonLabels(String a, String b, String c) {
        if (btnA != null) btnA.setText(a);
        if (btnB != null) btnB.setText(b);
        if (btnC != null) btnC.setText(c);
    }

    /** Ripristina le etichette di default dei pulsanti di scelta. */
    public void resetButtonLabels() {
        setButtonLabels(DEFAULT_BTN_A, DEFAULT_BTN_B, DEFAULT_BTN_C);
    }

    private void updateButtonLabelsForMiniGame() {
        if (engine != null && engine.hasMiniGameActive()) {
            MiniGame mg = engine.getActiveMiniGame();
            setButtonLabels(mg.getButtonALabel(), mg.getButtonBLabel(), mg.getButtonCLabel());
            btnA.setEnabled(true);
            btnB.setEnabled(true);
            btnC.setEnabled(true);
            return;
        }

        resetButtonLabels();
        boolean hasChoices = engine != null && engine.currentChapterHasChoices();
        String quickLabel = engine != null ? engine.getCurrentChapterQuickAnswerLabel() : null;

        if (hasChoices) {
            // Capitolo a scelte: A/B/C attivi
            btnA.setEnabled(true);
            btnB.setEnabled(true);
            btnC.setEnabled(true);
        } else if (quickLabel != null) {
            // Capitolo conferma: il bottone A diventa il bottone rapido (es. FINE)
            btnA.setText(quickLabel);
            btnA.setEnabled(true);
            btnB.setEnabled(false);
            btnC.setEnabled(false);
        } else {
            // Capitolo a risposta libera: si risponde scrivendo
            btnA.setEnabled(false);
            btnB.setEnabled(false);
            btnC.setEnabled(false);
        }
    }

    private void setupKeyBindings() {
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
            .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "exit");
        getRootPane().getActionMap().put("exit", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                int choice = JOptionPane.showConfirmDialog(FullScreenGUI.this,
                    "Vuoi davvero uscire?", "Esci", JOptionPane.YES_NO_OPTION);
                if (choice == JOptionPane.YES_OPTION) {
                    System.exit(0);
                }
            }
        });

        KeyboardFocusManager.getCurrentKeyboardFocusManager()
            .addKeyEventDispatcher(e -> {
                if (e.getID() == KeyEvent.KEY_PRESSED &&
                    !inputField.hasFocus()) {
                    switch (e.getKeyCode()) {
                        case KeyEvent.VK_A:
                            processInput("A");
                            return true;
                        case KeyEvent.VK_B:
                            processInput("B");
                            return true;
                        case KeyEvent.VK_C:
                            processInput("C");
                            return true;
                        case KeyEvent.VK_ENTER:
                        case KeyEvent.VK_SPACE:
                            submitInputOrAdvance();
                            return true;
                    }
                }
                return false;
            });
    }

    private void askPlayerName() {
        // Sipario nero: dietro il menu non deve vedersi la UI del gioco
        JPanel menuCover = new JPanel();
        menuCover.setOpaque(true);
        menuCover.setBackground(Color.BLACK);
        setGlassPane(menuCover);
        menuCover.setVisible(true);

        JDialog dialog = new JDialog(this, "LOST", true);
        dialog.setUndecorated(true);
        dialog.setLayout(new BorderLayout());
        dialog.getContentPane().setBackground(Color.BLACK);

        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBackground(Color.BLACK);
        content.setBorder(BorderFactory.createEmptyBorder(30, 50, 30, 50));

        JLabel titleLabel = new JLabel("LOST");
        titleLabel.setFont(GameFonts.retroBold(36f));
        titleLabel.setForeground(new Color(255, 220, 100));
        titleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel subLabel = new JLabel("L'Isola Misteriosa");
        subLabel.setFont(GameFonts.retro(Font.ITALIC, 22f));
        subLabel.setForeground(new Color(150, 180, 150));
        subLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel msgLabel = new JLabel("Il volo Oceanic 815 \u00E8 precipitato...");
        msgLabel.setFont(GameFonts.retroPlain(20f));
        msgLabel.setForeground(Color.WHITE);
        msgLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        JLabel msg2Label = new JLabel("Come ti chiami, sopravvissuto?");
        msg2Label.setFont(GameFonts.retroPlain(20f));
        msg2Label.setForeground(Color.WHITE);
        msg2Label.setAlignmentX(Component.CENTER_ALIGNMENT);

        JTextField nameField = new JTextField("Jack", 20);
        nameField.setFont(GameFonts.retroBold(24f));
        nameField.setMaximumSize(new Dimension(200, 35));
        nameField.setHorizontalAlignment(JTextField.CENTER);
        nameField.setBackground(new Color(8, 8, 8));
        nameField.setForeground(Color.WHITE);
        nameField.setCaretColor(Color.WHITE);
        nameField.setBorder(BorderFactory.createLineBorder(new Color(100, 150, 100), 2));
        nameField.setAlignmentX(Component.CENTER_ALIGNMENT);

        JButton startBtn = GuiButtonFactory.create(" INIZIA L'AVVENTURA",
            GameFonts.retroBold(24f),
            new Color(50, 100, 50), Color.WHITE);
        startBtn.setAlignmentX(Component.CENTER_ALIGNMENT);

        Runnable startGameAction = () -> {
            String name = nameField.getText().trim();
            if (name.isEmpty()) name = "Jack";
            dialog.dispose();
            initializeGame(name);
        };

        startBtn.addActionListener(e -> startGameAction.run());
        nameField.addActionListener(e -> startGameAction.run());

        content.add(titleLabel);
        content.add(Box.createVerticalStrut(10));
        content.add(subLabel);
        content.add(Box.createVerticalStrut(30));
        content.add(msgLabel);
        content.add(Box.createVerticalStrut(5));
        content.add(msg2Label);
        content.add(Box.createVerticalStrut(20));
        content.add(nameField);
        content.add(Box.createVerticalStrut(25));
        content.add(startBtn);

        content.add(Box.createVerticalStrut(10));
        JButton loadBtn = GuiButtonFactory.create(" CARICA PARTITA",
            GameFonts.retroBold(22f),
            new Color(70, 70, 100), Color.WHITE);
        loadBtn.setAlignmentX(Component.CENTER_ALIGNMENT);
        if (GameSave.hasSaves()) {
            loadBtn.addActionListener(e -> {
                dialog.dispose();
                showLoadDialog();
            });
        } else {
            loadBtn.setEnabled(false);
            loadBtn.setToolTipText("Nessun salvataggio presente");
        }
        content.add(loadBtn);

        content.add(Box.createVerticalStrut(10));
        JPanel menuRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 0));
        menuRow.setBackground(Color.BLACK);
        JButton recordsBtn = GuiButtonFactory.create("RECORD",
            GameFonts.retroBold(18f), new Color(60, 90, 60), Color.WHITE);
        recordsBtn.addActionListener(e -> showRecordsDialog());
        JButton exitBtn = GuiButtonFactory.create("ESCI",
            GameFonts.retroBold(18f), new Color(120, 50, 50), Color.WHITE);
        exitBtn.addActionListener(e -> System.exit(0));
        menuRow.add(recordsBtn);
        menuRow.add(exitBtn);
        menuRow.setAlignmentX(Component.CENTER_ALIGNMENT);
        menuRow.setMaximumSize(new Dimension(400, 60));
        content.add(menuRow);

        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setBackground(new Color(100, 150, 100));
        wrapper.setBorder(BorderFactory.createEmptyBorder(3, 3, 3, 3));
        wrapper.add(content, BorderLayout.CENTER);

        dialog.add(wrapper);
        dialog.pack();
        dialog.setLocationRelativeTo(this);
        dialog.setVisible(true);
    }

    /**
     * Avvia una nuova partita con il nome indicato.
     * @param playerName nome del giocatore
     */
    public void startGame(String playerName) {
        initializeGame(playerName);
    }

    private void initializeGame(String playerName) {
        engine = new GameEngine();
        // Rispetta la preferenza musica prima che parta qualsiasi brano
        engine.getAudioManager().setMusicEnabled(!musicMuted);
        engine.initializeGame(playerName);
        victoryDialogShown = false;
        gameOverDialogShown = false;
        completionRecordSaved = false;
        gameStartMillis = System.currentTimeMillis();
        introRunning = true;
        textScrollPane.setVisible(false);

        // Glass pane nero per coprire il frame durante l'intro
        JPanel glassPane = new JPanel();
        glassPane.setOpaque(true);
        glassPane.setBackground(Color.BLACK);
        setGlassPane(glassPane);
        glassPane.setVisible(true);

        IntroSequence intro = new IntroSequence(this, engine,
            screenWidth, screenHeight, () -> showGameIntro(playerName));
        intro.start(playerName);
    }

    private void showGameIntro(String playerName) {
        introRunning = false;
        textScrollPane.setVisible(true);
        getGlassPane().setVisible(false);
        currentText = playerName + ", sei vivo.\n\n" +
                      "Hai aiutato i sopravvissuti e curato le tue ferite.\n" +
                      "Il mondo sa che siamo spariti.\n" +
                      "E' solo questione di ore prima che qualcuno venga a salvarci.\n\n" +
                      "Premi AVANTI per iniziare...";
        currentTitle = "GIORNO 1";
        currentLocation = "spiaggia";

        updateTextDisplay();
        gamePanel.repaint();
    }

    /**
     * Invia il testo digitato nella casella se presente,
     * altrimenti il comando avanti. Cosi' AVANTI e INVIO
     * non ignorano una risposta gia' scritta.
     */
    private void submitInputOrAdvance() {
        // Se il testo sta ancora scorrendo, il primo AVANTI lo completa
        if (isTypewriterRunning() && inputField.getText().trim().isEmpty()) {
            finishTypewriter();
            return;
        }

        String pending = inputField.getText().trim();
        if (!pending.isEmpty()) {
            inputField.setText("");
            processInput(pending);
        } else {
            processInput("avanti");
        }
    }

    private void processInput(String input) {
        if (engine == null) return;

        String response = engine.processCommand(input);
        if ("##MAPPA##".equals(response)) {
            showMapDialog();
            return;
        }
        currentText = response;
        currentLocation = engine.getCurrentRoomKey();

        currentImageKey = engine.getCurrentSceneImageKey();

        if (response.contains("CAP.")) {
            int start = response.indexOf(": ");
            int end = response.indexOf("\n\n");
            if (start > 0 && end > start) {
                currentTitle = response.substring(start + 2, end);
            }
        }

        updateButtonLabelsForMiniGame();
        updateTextDisplay();
        syncSwanCountdown();

        gamePanel.repaint();

        if (engine.isGameWon() && !victoryDialogShown) {
            victoryDialogShown = true;
            GameRecord record = saveCompletionRecord();
            Timer timer = new Timer(5000, e -> {
                String recordLine = record != null
                    ? "Tempo finale: " + record.getFormattedTime() + "\n"
                    : "";
                String[] options = {"Nuova partita", "Continua a leggere", "Esci"};
                int choice = JOptionPane.showOptionDialog(this,
                    "HAI COMPLETATO LOST!\n\n" +
                    "Sei fuggito dall'isola!\n" +
                    "La mappa DHARMA ti ha riportato a casa!\n\n" +
                    recordLine +
                    "Grazie per aver giocato!",
                    "VITTORIA!",
                    JOptionPane.DEFAULT_OPTION,
                    JOptionPane.INFORMATION_MESSAGE,
                    null, options, options[1]);
                if (choice == 0) {
                    askPlayerName();
                } else if (choice == 2) {
                    System.exit(0);
                }
            });
            timer.setRepeats(false);
            timer.start();
        }

        if (engine.isGameOver() && !gameOverDialogShown) {
            gameOverDialogShown = true;
            showGameOverDialog();
        }
    }

    private void showGameOverDialog() {
        String[] options = {"Nuova partita", "Carica partita", "Esci"};
        int choice = JOptionPane.showOptionDialog(this,
            "SEI MORTO\n\n" +
            "L'isola ha avuto la meglio su di te.\n" +
            "\"Vivere insieme, morire soli.\"",
            "GAME OVER",
            JOptionPane.DEFAULT_OPTION,
            JOptionPane.WARNING_MESSAGE,
            null, options, options[0]);

        if (choice == 0) {
            askPlayerName();
        } else if (choice == 1) {
            showLoadDialog();
        } else if (choice == 2) {
            System.exit(0);
        }
        // Dialog chiuso senza scelta: il giocatore puo' riaprire con ESCI o ricominciare.
    }

    private GameRecord saveCompletionRecord() {
        if (completionRecordSaved || engine == null || engine.getPlayer() == null
                || engine.isLoadedFromSave()) {
            return null;
        }

        completionRecordSaved = true;
        long elapsedMillis = Math.max(0L, System.currentTimeMillis() - gameStartMillis);
        try {
            return recordService.saveCompletion(engine.getPlayer().getName(), elapsedMillis);
        } catch (RuntimeException e) {
            System.out.println("Record non salvato: " + e.getMessage());
            return null;
        }
    }

    private class GamePanel extends JPanel {
        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2d = (Graphics2D) g;

            if (introRunning) {
                g2d.setColor(Color.BLACK);
                g2d.fillRect(0, 0, getWidth(), getHeight());
                return;
            }

            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING,
                RenderingHints.VALUE_ANTIALIAS_ON);
            g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            String status = "";
            if (engine != null && engine.getPlayer() != null) {
                status = String.format("Giorno %d | %s",
                    engine.getPlayer().getDaysOnIsland(),
                    currentLocation.toUpperCase());
            }

            renderer.render(g2d, currentImageKey, status);
        }
    }

    private void showSaveDialog() {
        if (engine == null) return;

        String slotName = JOptionPane.showInputDialog(this,
            "Nome del salvataggio:",
            "Salva Partita",
            JOptionPane.PLAIN_MESSAGE);

        if (slotName == null || slotName.trim().isEmpty()) return;
        slotName = slotName.trim().replaceAll("[^a-zA-Z0-9_-]", "_");

        boolean ok = GameSave.save(engine, slotName);
        if (ok) {
            JOptionPane.showMessageDialog(this,
                "Partita salvata nello slot '" + slotName + "'!",
                "Salvato", JOptionPane.INFORMATION_MESSAGE);
        } else {
            JOptionPane.showMessageDialog(this,
                "Errore durante il salvataggio!",
                "Errore", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void showLoadDialog() {
        List<GameSaveInstance> saves = GameSave.listSaves();
        if (saves.isEmpty()) {
            JOptionPane.showMessageDialog(this,
                "Nessun salvataggio trovato.",
                "Carica Partita", JOptionPane.INFORMATION_MESSAGE);
            SwingUtilities.invokeLater(this::askPlayerName);
            return;
        }

        String[] options = new String[saves.size()];
        for (int i = 0; i < saves.size(); i++) {
            options[i] = saves.get(i).getDisplayText();
        }

        String choice = (String) JOptionPane.showInputDialog(this,
            "Scegli un salvataggio da caricare:",
            "Carica Partita",
            JOptionPane.PLAIN_MESSAGE,
            null, options, options[0]);

        if (choice == null) {
            SwingUtilities.invokeLater(this::askPlayerName);
            return;
        }

        GameSaveInstance selected = null;
        for (GameSaveInstance s : saves) {
            if (s.getDisplayText().equals(choice)) {
                selected = s;
                break;
            }
        }

        if (selected == null) return;

        GameState state = GameSave.load(selected.getSlotName());
        if (state == null) {
            JOptionPane.showMessageDialog(this,
                "Errore nel caricamento!",
                "Errore", JOptionPane.ERROR_MESSAGE);
            return;
        }

        engine = new GameEngine();
        engine.getAudioManager().setMusicEnabled(!musicMuted);
        engine.loadGameState(state);
        victoryDialogShown = engine.isGameWon();
        gameOverDialogShown = false;
        completionRecordSaved = true;
        gameStartMillis = System.currentTimeMillis();

        // Chi carica salta l'intro: via il sipario, il tema dell'isola parte subito
        getGlassPane().setVisible(false);
        engine.getAudioManager().playBackgroundMusic(IntroSequence.ISLAND_THEME);

        currentLocation = engine.getCurrentRoomKey();
        currentImageKey = engine.getCurrentSceneImageKey();
        currentText = "Partita caricata!\n\n" +
            engine.getPlayer().getName() +
            " | Cap. " + engine.getCurrentChapterNumber() +
            "/" + engine.getTotalChapters() +
            " | Giorno " + engine.getPlayer().getDaysOnIsland() + "\n\n" +
            "I record sono disponibili solo per le nuove partite.\n\n" +
            "Premi AVANTI per continuare...";
        currentTitle = "PARTITA CARICATA";

        updateButtonLabelsForMiniGame();
        updateTextDisplay();
        gamePanel.repaint();
    }

    private void showMapDialog() {
        JDialog mapDialog = new JDialog(this, "Mappa dell'Isola", true);
        mapDialog.setLayout(new BorderLayout());
        mapDialog.getContentPane().setBackground(Color.BLACK);

        ImageIcon icon = null;
        java.net.URL url = getClass().getClassLoader().getResource("images/mappa_isola.jpg");
        if (url != null) {
            icon = new ImageIcon(url);
        }

        if (icon != null && icon.getIconWidth() > 0) {
            // Scala l'immagine per adattarla allo schermo
            int maxW = (int) (getWidth() * 0.85);
            int maxH = (int) (getHeight() * 0.85);
            int imgW = icon.getIconWidth();
            int imgH = icon.getIconHeight();
            double scale = Math.min((double) maxW / imgW, (double) maxH / imgH);
            int newW = (int) (imgW * scale);
            int newH = (int) (imgH * scale);
            Image scaled = icon.getImage().getScaledInstance(newW, newH, Image.SCALE_SMOOTH);

            JLabel imgLabel = new JLabel(new ImageIcon(scaled));
            imgLabel.setHorizontalAlignment(SwingConstants.CENTER);
            mapDialog.add(imgLabel, BorderLayout.CENTER);
        } else {
            JLabel errLabel = new JLabel("Mappa non trovata.");
            errLabel.setForeground(Color.WHITE);
            errLabel.setHorizontalAlignment(SwingConstants.CENTER);
            mapDialog.add(errLabel, BorderLayout.CENTER);
        }

        JButton closeBtn = GuiButtonFactory.create("Chiudi",
            GameFonts.retroBold(22f),
            new Color(50, 70, 50), Color.WHITE);
        closeBtn.addActionListener(e -> mapDialog.dispose());
        JPanel btnPanel = new JPanel();
        btnPanel.setBackground(Color.BLACK);
        btnPanel.add(closeBtn);
        mapDialog.add(btnPanel, BorderLayout.SOUTH);

        mapDialog.pack();
        mapDialog.setLocationRelativeTo(this);
        mapDialog.setVisible(true);
    }

    private void showRecordsDialog() {
        List<GameRecord> records;
        try {
            records = recordService.getBestRecords(5);
        } catch (RuntimeException e) {
            JOptionPane.showMessageDialog(this,
                "Impossibile leggere i record.",
                "Record", JOptionPane.ERROR_MESSAGE);
            return;
        }

        StringBuilder message = new StringBuilder("Migliori fughe dall'isola:\n\n");
        if (records.isEmpty()) {
            message.append("Nessun record salvato.");
        } else {
            for (int i = 0; i < records.size(); i++) {
                GameRecord record = records.get(i);
                message.append(i + 1)
                    .append(". ")
                    .append(record.getPlayerName())
                    .append(" - ")
                    .append(record.getFormattedTime())
                    .append("\n");
            }
        }

        JOptionPane.showMessageDialog(this,
            message.toString(),
            "Record", JOptionPane.INFORMATION_MESSAGE);
    }

    private void updateTextDisplay() {
        String fullText = currentText;
        if (currentTitle != null && !currentTitle.isEmpty()) {
            fullText = currentTitle + "\n\n" + currentText;
        }
        startTypewriter(fullText);
    }

    /**
     * Avvia l'effetto macchina da scrivere sul testo dato.
     * @param fullText testo completo da rivelare gradualmente
     */
    private void startTypewriter(String fullText) {
        stopTypewriter();
        typewriterFullText = fullText == null ? "" : fullText;
        typewriterIndex = 0;
        renderTypewriterText();

        typewriterTimer = new Timer(TYPEWRITER_TICK_MS, e -> {
            typewriterIndex = Math.min(typewriterFullText.length(),
                typewriterIndex + TYPEWRITER_CHARS_PER_TICK);
            renderTypewriterText();
            if (typewriterIndex >= typewriterFullText.length()) {
                stopTypewriter();
            }
        });
        typewriterTimer.start();
    }

    private void renderTypewriterText() {
        String visible = typewriterFullText.substring(0, typewriterIndex);
        textPane.setText(TextColorizer.colorize(visible));
        // Segui il testo mentre scorre
        textPane.setCaretPosition(textPane.getDocument().getLength());
    }

    private boolean isTypewriterRunning() {
        return typewriterTimer != null && typewriterTimer.isRunning();
    }

    private void stopTypewriter() {
        if (typewriterTimer != null) {
            typewriterTimer.stop();
            typewriterTimer = null;
        }
    }

    /** Completa subito il testo in corso di digitazione. */
    private void finishTypewriter() {
        stopTypewriter();
        typewriterIndex = typewriterFullText.length();
        renderTypewriterText();
    }

    private void repositionTextPane() {
        int padding = 10;
        int x = renderer.getTextBoxX() + padding;
        int y = renderer.getTextBoxY() + padding;
        int w = renderer.getTextBoxWidth() - 2 * padding;
        int h = renderer.getTextBoxHeight() - 2 * padding;
        textScrollPane.setBounds(x, y, w, h);
    }

    /** Posiziona il countdown del Cigno in alto al centro della scena. */
    private void repositionSwanLabel() {
        int w = 320;
        int h = 60;
        int x = (gamePanel.getWidth() - w) / 2;
        swanCountdownLabel.setBounds(Math.max(0, x), 40, w, h);
    }

    /**
     * Sincronizza il countdown del Cigno con il capitolo corrente:
     * lo avvia entrando nella stazione, lo ferma uscendone.
     */
    private void syncSwanCountdown() {
        boolean atSwan = SWAN_KEY.equals(currentImageKey);
        if (atSwan && !swanActive) {
            startSwanCountdown();
        } else if (!atSwan && swanActive) {
            stopSwanCountdown();
        }
    }

    private void startSwanCountdown() {
        swanActive = true;
        swanSecondsLeft = 108; // i Numeri: 4+8+15+16+23+42 = 108
        repositionSwanLabel();
        swanCountdownLabel.setForeground(new Color(255, 80, 80));
        renderSwanLabel();
        swanCountdownLabel.setVisible(true);
        if (engine != null) {
            engine.getAudioManager().playSoundEffect("spinup.wav"); // avvio terminale
        }

        swanCountdownTimer = new Timer(1000, e -> {
            if (swanSecondsLeft > 0) {
                swanSecondsLeft--;
                renderSwanLabel();
                if (swanSecondsLeft == 0) {
                    triggerSwanFailure();
                } else if (swanSecondsLeft <= 10 && engine != null) {
                    engine.getAudioManager().playSoundEffect("tick.wav"); // tensione finale
                }
            }
        });
        swanCountdownTimer.start();
    }

    private void renderSwanLabel() {
        int m = swanSecondsLeft / 60;
        int s = swanSecondsLeft % 60;
        swanCountdownLabel.setText(String.format("IL CIGNO  %d:%02d", m, s));
        // Diventa giallo sotto i 30 secondi, lampeggia sotto i 10
        if (swanSecondsLeft <= 10) {
            swanCountdownLabel.setForeground(swanSecondsLeft % 2 == 0
                ? new Color(255, 60, 60) : new Color(255, 200, 0));
        } else if (swanSecondsLeft <= 30) {
            swanCountdownLabel.setForeground(new Color(255, 180, 60));
        }
    }

    private void triggerSwanFailure() {
        swanCountdownLabel.setText("SYSTEM FAILURE");
        swanCountdownLabel.setForeground(new Color(255, 40, 40));
        if (engine != null) {
            // Allarme del Cigno come effetto: non interrompe la musica (fail-safe)
            engine.getAudioManager().playSoundEffect("allarme_cigno.wav");
        }
    }

    private void stopSwanCountdown() {
        // Se il giocatore prosegue prima che scada, il sistema viene resettato
        boolean resettedInTime = swanActive && swanSecondsLeft > 0;
        swanActive = false;
        if (swanCountdownTimer != null) {
            swanCountdownTimer.stop();
            swanCountdownTimer = null;
        }
        swanCountdownLabel.setVisible(false);
        if (resettedInTime && engine != null) {
            engine.getAudioManager().playSoundEffect("reset.wav");
        }
    }

    /**
     * Punto di ingresso della GUI: imposta il look and feel
     * di sistema e crea la finestra sull'EDT.
     * @param args argomenti da riga di comando (non usati)
     */
    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            System.out.println("Look and feel di sistema non disponibile: " + e.getMessage());
        }

        SwingUtilities.invokeLater(() -> {
            new FullScreenGUI();
        });
    }
}
