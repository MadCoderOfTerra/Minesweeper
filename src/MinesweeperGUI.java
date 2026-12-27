import javax.sound.sampled.*;
import javax.swing.*;
import javax.swing.Timer;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;
import java.awt.event.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.prefs.*;

public class MinesweeperGUI extends JFrame {
    private static final Color CLASSIC_GRAY = new Color(192, 192, 192);
    private static final Color BEVEL_LIGHT = Color.WHITE;
    private static final Color BEVEL_DARK = new Color(128, 128, 128);
    private static final Color REVEALED_GRID_LINE = new Color(138, 138, 138);
    private static final Color HINT_SAFE_COLOR = new Color(0, 160, 0);
    private static final Color HINT_MINE_COLOR = new Color(220, 90, 0);
    private static final Color[] NUMBER_COLORS = {
            Color.BLACK,
            new Color(0, 0, 255),
            new Color(0, 128, 0),
            new Color(255, 0, 0),
            new Color(0, 0, 128),
            new Color(128, 0, 0),
            new Color(0, 128, 128),
            Color.BLACK,
            new Color(128, 128, 128)
    };

    private static final String CARD_START_MENU = "StartMenu";
    private static final String CARD_GAME_BOARD = "GameBoard";

    private enum SmileyExpression {
        HAPPY,
        SURPRISED,
        WON,
        LOST
    }

    private final MinesweeperCore gameCore = new MinesweeperCore();
    private final Preferences statisticsPreferences = Preferences.userNodeForPackage(MinesweeperGUI.class);
    private final SoundPlayer soundPlayer = new SoundPlayer();

    private final LedCounterPanel remainingMinesCounter = new LedCounterPanel();
    private final LedCounterPanel elapsedSecondsCounter = new LedCounterPanel();
    private final SmileyButton smileyButton = new SmileyButton();
    private final BoardPanel boardPanel = new BoardPanel();

    private final CardLayout screenLayout = new CardLayout();
    private final JPanel screenContainer = new JPanel(screenLayout) {
        @Override
        public Dimension getPreferredSize() {
            for (Component component : getComponents()) {
                if (component.isVisible()) {
                    return component.getPreferredSize();
                }
            }
            return super.getPreferredSize();
        }
    };

    private final Map<MinesweeperCore.Difficulty, JRadioButtonMenuItem> difficultyMenuItems =
            new EnumMap<>(MinesweeperCore.Difficulty.class);
    private final Map<MinesweeperCore.Difficulty, JRadioButton> startMenuDifficultyButtons =
            new EnumMap<>(MinesweeperCore.Difficulty.class);

    private final JButton backToMenuButton = new JButton("Menu");
    private final JButton undoButton = new JButton();
    private final JButton hintButton = new JButton("Hint");
    private final JButton soundToggleButton = new JButton();
    private final JLabel chordStatusLabel = new JLabel();
    private final JLabel hintStatusLabel = new JLabel(" ");
    private final JLabel startMenuFooterLabel = new JLabel();

    private JMenuItem backToMenuItem;
    private JCheckBoxMenuItem soundMenuCheckBox;
    private JMenuItem undoMenuItem;
    private JMenuItem hintMenuItem;

    private final Timer gameTimer;
    private int elapsedSeconds = 0;
    private boolean timerStarted = false;
    private boolean gameResultRecorded = false;
    private boolean isOnStartMenu = true;
    private MinesweeperCore.Difficulty selectedDifficulty = MinesweeperCore.Difficulty.EASY;
    private MinesweeperCore.HintResult activeHint = null;
    private int tilePixelSize = 32;

    public MinesweeperGUI() {
        super("Minesweeper");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setResizable(false);

        gameTimer = new Timer(1000, e -> {
            if (elapsedSeconds < 999) {
                elapsedSeconds++;
                elapsedSecondsCounter.setValue(elapsedSeconds);
            }
        });

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                gameTimer.stop();
                soundPlayer.closeAll();
            }
        });

        screenContainer.setBackground(CLASSIC_GRAY);
        screenContainer.add(createStartMenuPanel(), CARD_START_MENU);
        screenContainer.add(createMainContentPanel(), CARD_GAME_BOARD);

        setJMenuBar(createTopMenuBar());
        setContentPane(screenContainer);

        gameCore.startNewGame(MinesweeperCore.Difficulty.EASY);
        tilePixelSize = 32;
        boardPanel.updatePreferredBoardSize();
        showStartMenu();
    }

    private JMenuBar createTopMenuBar() {
        JMenuBar menuBar = new JMenuBar();

        JMenu gameMenu = new JMenu("Game");
        JMenuItem newGameItem = new JMenuItem("New Game");
        newGameItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0));
        newGameItem.addActionListener(e -> startFreshGame(selectedDifficulty));
        gameMenu.add(newGameItem);

        backToMenuItem = new JMenuItem("Back to Start Menu");
        backToMenuItem.addActionListener(e -> showStartMenu());
        gameMenu.add(backToMenuItem);
        gameMenu.addSeparator();

        ButtonGroup difficultyGroup = new ButtonGroup();
        for (MinesweeperCore.Difficulty difficulty : MinesweeperCore.Difficulty.values()) {
            String label = difficulty.displayName + " (" + difficulty.rows + "x" + difficulty.columns
                    + ", " + difficulty.totalMines + " mines)";
            JRadioButtonMenuItem difficultyItem = new JRadioButtonMenuItem(label);
            difficultyItem.setSelected(difficulty == selectedDifficulty);
            difficultyItem.addActionListener(e -> {
                selectedDifficulty = difficulty;
                syncDifficultySelections(difficulty);
                startFreshGame(difficulty);
            });
            difficultyGroup.add(difficultyItem);
            difficultyMenuItems.put(difficulty, difficultyItem);
            gameMenu.add(difficultyItem);
        }

        gameMenu.addSeparator();
        JMenuItem statisticsItem = new JMenuItem("Statistics...");
        statisticsItem.addActionListener(e -> showStatisticsDialog());
        gameMenu.add(statisticsItem);

        JMenuItem creditsItem = new JMenuItem("Credits...");
        creditsItem.addActionListener(e -> showCreditsDialog());
        gameMenu.add(creditsItem);

        gameMenu.addSeparator();
        JMenuItem exitItem = new JMenuItem("Exit");
        exitItem.addActionListener(e -> {
            gameTimer.stop();
            soundPlayer.closeAll();
            dispose();
            System.exit(0);
        });
        gameMenu.add(exitItem);

        JMenu settingsMenu = new JMenu("Settings");
        JMenu chordSubMenu = new JMenu("Clicks to Chord");
        ButtonGroup chordGroup = new ButtonGroup();
        for (MinesweeperCore.ChordMode mode : MinesweeperCore.ChordMode.values()) {
            JRadioButtonMenuItem chordItem = new JRadioButtonMenuItem(mode.displayName);
            chordItem.setSelected(mode == gameCore.chordMode);
            chordItem.addActionListener(e -> {
                gameCore.chordMode = mode;
                updateStatusLabels();
            });
            chordGroup.add(chordItem);
            chordSubMenu.add(chordItem);
        }
        settingsMenu.add(chordSubMenu);

        soundMenuCheckBox = new JCheckBoxMenuItem("Sound Effects", soundPlayer.isEnabled());
        soundMenuCheckBox.addActionListener(e -> setSoundEnabled(soundMenuCheckBox.isSelected()));
        settingsMenu.add(soundMenuCheckBox);

        JMenu toolsMenu = new JMenu("Tools");
        undoMenuItem = new JMenuItem("Undo Move");
        undoMenuItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_Z, InputEvent.CTRL_DOWN_MASK));
        undoMenuItem.addActionListener(e -> handleUndoAction());
        toolsMenu.add(undoMenuItem);

        hintMenuItem = new JMenuItem("Hint");
        hintMenuItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_H, 0));
        hintMenuItem.addActionListener(e -> handleHintAction());
        toolsMenu.add(hintMenuItem);

        menuBar.add(gameMenu);
        menuBar.add(settingsMenu);
        menuBar.add(toolsMenu);
        return menuBar;
    }

    private JPanel createMainContentPanel() {
        JPanel outerPanel = new JPanel(new BorderLayout(0, 6));
        outerPanel.setBackground(CLASSIC_GRAY);
        outerPanel.setBorder(BorderFactory.createCompoundBorder(
                createRaisedBevelBorder(3),
                BorderFactory.createEmptyBorder(6, 6, 6, 6)
        ));

        JPanel topSectionPanel = new JPanel(new BorderLayout(0, 5));
        topSectionPanel.setBackground(CLASSIC_GRAY);

        JPanel hudPanel = new JPanel(new BorderLayout(8, 0));
        hudPanel.setBackground(CLASSIC_GRAY);
        hudPanel.setBorder(BorderFactory.createCompoundBorder(
                createSunkenBevelBorder(2),
                BorderFactory.createEmptyBorder(5, 7, 5, 7)
        ));

        smileyButton.addActionListener(e -> startFreshGame(gameCore.currentDifficulty));
        JPanel smileyWrapper = new JPanel(new GridBagLayout());
        smileyWrapper.setBackground(CLASSIC_GRAY);
        smileyWrapper.add(smileyButton);

        hudPanel.add(remainingMinesCounter, BorderLayout.WEST);
        hudPanel.add(smileyWrapper, BorderLayout.CENTER);
        hudPanel.add(elapsedSecondsCounter, BorderLayout.EAST);

        JPanel controlsStrip = new JPanel(new FlowLayout(FlowLayout.CENTER, 4, 2));
        controlsStrip.setBackground(CLASSIC_GRAY);
        styleClassicButton(backToMenuButton, new Insets(3, 6, 3, 6));
        styleClassicButton(undoButton, new Insets(3, 6, 3, 6));
        styleClassicButton(hintButton, new Insets(3, 7, 3, 7));
        styleClassicButton(soundToggleButton, new Insets(3, 6, 3, 6));

        backToMenuButton.addActionListener(e -> showStartMenu());
        undoButton.addActionListener(e -> handleUndoAction());
        hintButton.addActionListener(e -> handleHintAction());
        soundToggleButton.addActionListener(e -> setSoundEnabled(!soundPlayer.isEnabled()));

        controlsStrip.add(backToMenuButton);
        controlsStrip.add(undoButton);
        controlsStrip.add(hintButton);
        controlsStrip.add(soundToggleButton);

        topSectionPanel.add(hudPanel, BorderLayout.NORTH);
        topSectionPanel.add(controlsStrip, BorderLayout.SOUTH);

        JPanel boardBorderPanel = new JPanel(new BorderLayout());
        boardBorderPanel.setBackground(CLASSIC_GRAY);
        boardBorderPanel.setBorder(createSunkenBevelBorder(3));
        boardBorderPanel.add(boardPanel, BorderLayout.CENTER);

        JPanel statusPanel = new JPanel(new BorderLayout(0, 1));
        statusPanel.setBackground(CLASSIC_GRAY);
        statusPanel.setBorder(BorderFactory.createCompoundBorder(
                createSunkenBevelBorder(1),
                BorderFactory.createEmptyBorder(2, 5, 2, 5)
        ));
        chordStatusLabel.setFont(new Font("Dialog", Font.PLAIN, 11));
        chordStatusLabel.setForeground(new Color(40, 40, 40));
        hintStatusLabel.setFont(new Font("Dialog", Font.BOLD, 11));
        hintStatusLabel.setForeground(new Color(0, 90, 0));

        statusPanel.add(chordStatusLabel, BorderLayout.NORTH);
        statusPanel.add(hintStatusLabel, BorderLayout.SOUTH);

        outerPanel.add(topSectionPanel, BorderLayout.NORTH);
        outerPanel.add(boardBorderPanel, BorderLayout.CENTER);
        outerPanel.add(statusPanel, BorderLayout.SOUTH);
        return outerPanel;
    }

    private void styleClassicButton(JButton button, Insets margin) {
        button.setFont(new Font("Dialog", Font.BOLD, 11));
        button.setBackground(CLASSIC_GRAY);
        button.setForeground(Color.BLACK);
        button.setFocusPainted(false);
        button.setMargin(margin);
        button.setBorder(BorderFactory.createCompoundBorder(
                createRaisedBevelBorder(2),
                BorderFactory.createEmptyBorder(margin.top, margin.left, margin.bottom, margin.right)
        ));
    }

    private Border createRaisedBevelBorder(int thickness) {
        return BorderFactory.createBevelBorder(
                BevelBorder.RAISED,
                BEVEL_LIGHT, BEVEL_LIGHT, BEVEL_DARK, BEVEL_DARK
        );
    }

    private Border createSunkenBevelBorder(int thickness) {
        return BorderFactory.createBevelBorder(
                BevelBorder.LOWERED,
                BEVEL_LIGHT, BEVEL_LIGHT, BEVEL_DARK, BEVEL_DARK
        );
    }

    private JPanel createStartMenuPanel() {
        JPanel outerPanel = new JPanel(new BorderLayout(0, 10));
        outerPanel.setBackground(CLASSIC_GRAY);
        outerPanel.setBorder(BorderFactory.createCompoundBorder(
                createRaisedBevelBorder(3),
                BorderFactory.createEmptyBorder(12, 12, 12, 12)
        ));

        JPanel logoWrapper = new JPanel(new BorderLayout());
        logoWrapper.setBackground(CLASSIC_GRAY);
        logoWrapper.setBorder(createSunkenBevelBorder(2));
        logoWrapper.add(new StartLogoPanel(), BorderLayout.CENTER);
        outerPanel.add(logoWrapper, BorderLayout.NORTH);

        JPanel centerPanel = new JPanel();
        centerPanel.setLayout(new BoxLayout(centerPanel, BoxLayout.Y_AXIS));
        centerPanel.setBackground(CLASSIC_GRAY);

        JPanel difficultyPanel = new JPanel();
        difficultyPanel.setLayout(new BoxLayout(difficultyPanel, BoxLayout.Y_AXIS));
        difficultyPanel.setBackground(CLASSIC_GRAY);
        difficultyPanel.setBorder(BorderFactory.createCompoundBorder(
                createSunkenBevelBorder(2),
                BorderFactory.createEmptyBorder(8, 18, 8, 18)
        ));
        difficultyPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        difficultyPanel.setMaximumSize(new Dimension(260, 130));

        JLabel difficultyHeader = new JLabel("Select Difficulty");
        difficultyHeader.setFont(new Font("Dialog", Font.BOLD, 12));
        difficultyHeader.setForeground(new Color(0, 0, 128));
        difficultyHeader.setAlignmentX(Component.LEFT_ALIGNMENT);
        difficultyPanel.add(difficultyHeader);
        difficultyPanel.add(Box.createVerticalStrut(6));

        ButtonGroup startDifficultyGroup = new ButtonGroup();
        for (MinesweeperCore.Difficulty difficulty : MinesweeperCore.Difficulty.values()) {
            String text = difficulty.displayName + "  -  " + difficulty.rows + "x" + difficulty.columns
                    + ", " + difficulty.totalMines + " mines";
            JRadioButton radioButton = new JRadioButton(text);
            radioButton.setBackground(CLASSIC_GRAY);
            radioButton.setForeground(Color.BLACK);
            radioButton.setFocusPainted(false);
            radioButton.setFont(new Font("Dialog", Font.PLAIN, 12));
            radioButton.setAlignmentX(Component.LEFT_ALIGNMENT);
            radioButton.setSelected(difficulty == selectedDifficulty);
            radioButton.addActionListener(e -> {
                selectedDifficulty = difficulty;
                syncDifficultySelections(difficulty);
            });
            startDifficultyGroup.add(radioButton);
            startMenuDifficultyButtons.put(difficulty, radioButton);
            difficultyPanel.add(radioButton);
            difficultyPanel.add(Box.createVerticalStrut(2));
        }

        centerPanel.add(difficultyPanel);
        centerPanel.add(Box.createVerticalStrut(12));

        JButton playButton = createStartMenuButton("PLAY GAME", 13, new Color(0, 0, 128));
        playButton.addActionListener(e -> {
            soundPlayer.play("click");
            startFreshGame(selectedDifficulty);
        });

        JButton statisticsButton = createStartMenuButton("STATISTICS", 12, Color.BLACK);
        statisticsButton.addActionListener(e -> showStatisticsDialog());

        JButton creditsButton = createStartMenuButton("CREDITS", 12, Color.BLACK);
        creditsButton.addActionListener(e -> showCreditsDialog());

        JButton exitButton = createStartMenuButton("EXIT", 12, new Color(130, 0, 0));
        exitButton.addActionListener(e -> {
            gameTimer.stop();
            soundPlayer.closeAll();
            dispose();
            System.exit(0);
        });

        centerPanel.add(playButton);
        centerPanel.add(Box.createVerticalStrut(6));
        centerPanel.add(statisticsButton);
        centerPanel.add(Box.createVerticalStrut(6));
        centerPanel.add(creditsButton);
        centerPanel.add(Box.createVerticalStrut(6));
        centerPanel.add(exitButton);

        outerPanel.add(centerPanel, BorderLayout.CENTER);

        JPanel footerPanel = new JPanel(new BorderLayout());
        footerPanel.setBackground(CLASSIC_GRAY);
        footerPanel.setBorder(BorderFactory.createCompoundBorder(
                createSunkenBevelBorder(1),
                BorderFactory.createEmptyBorder(3, 6, 3, 6)
        ));
        startMenuFooterLabel.setFont(new Font("Dialog", Font.PLAIN, 11));
        startMenuFooterLabel.setForeground(new Color(40, 40, 40));
        startMenuFooterLabel.setHorizontalAlignment(SwingConstants.CENTER);
        footerPanel.add(startMenuFooterLabel, BorderLayout.CENTER);
        outerPanel.add(footerPanel, BorderLayout.SOUTH);

        return outerPanel;
    }

    private JButton createStartMenuButton(String text, int fontSize, Color textColor) {
        JButton button = new JButton(text);
        button.setFont(new Font("Dialog", Font.BOLD, fontSize));
        button.setForeground(textColor);
        button.setBackground(CLASSIC_GRAY);
        button.setFocusPainted(false);
        Dimension size = new Dimension(220, 34);
        button.setPreferredSize(size);
        button.setMinimumSize(size);
        button.setMaximumSize(size);
        button.setAlignmentX(Component.CENTER_ALIGNMENT);
        button.setBorder(BorderFactory.createCompoundBorder(
                createRaisedBevelBorder(2),
                BorderFactory.createEmptyBorder(4, 12, 4, 12)
        ));
        return button;
    }

    private void syncDifficultySelections(MinesweeperCore.Difficulty difficulty) {
        JRadioButtonMenuItem menuItem = difficultyMenuItems.get(difficulty);
        if (menuItem != null) {
            menuItem.setSelected(true);
        }
        JRadioButton startButton = startMenuDifficultyButtons.get(difficulty);
        if (startButton != null) {
            startButton.setSelected(true);
        }
    }

    public void showStartMenu() {
        gameTimer.stop();
        activeHint = null;
        isOnStartMenu = true;
        syncDifficultySelections(selectedDifficulty);

        if (undoMenuItem != null) {
            undoMenuItem.setEnabled(false);
        }
        if (hintMenuItem != null) {
            hintMenuItem.setEnabled(false);
        }
        if (backToMenuItem != null) {
            backToMenuItem.setEnabled(false);
        }

        updateStatusLabels();
        screenLayout.show(screenContainer, CARD_START_MENU);
        pack();
        setLocationRelativeTo(null);
    }

    public void startFreshGame(MinesweeperCore.Difficulty difficulty) {
        gameTimer.stop();
        elapsedSeconds = 0;
        timerStarted = false;
        gameResultRecorded = false;
        activeHint = null;
        isOnStartMenu = false;
        selectedDifficulty = difficulty;
        syncDifficultySelections(difficulty);

        if (backToMenuItem != null) {
            backToMenuItem.setEnabled(true);
        }

        gameCore.startNewGame(difficulty);
        tilePixelSize = (difficulty == MinesweeperCore.Difficulty.HARD) ? 28 : 32;

        boardPanel.updatePreferredBoardSize();
        smileyButton.setExpression(SmileyExpression.HAPPY);
        hintStatusLabel.setText(" ");
        hintStatusLabel.setForeground(new Color(0, 90, 0));
        refreshUserInterface();

        screenLayout.show(screenContainer, CARD_GAME_BOARD);
        pack();
        setLocationRelativeTo(null);
    }

    private void startTimerIfNeeded() {
        if (!timerStarted && !gameCore.isGameWon && !gameCore.isGameLost && !gameCore.isAwaitingMineDecision) {
            timerStarted = true;
            gameTimer.start();
        }
    }

    private void setSoundEnabled(boolean enabled) {
        soundPlayer.setEnabled(enabled);
        if (soundMenuCheckBox != null) {
            soundMenuCheckBox.setSelected(enabled);
        }
        updateSoundButtonText();
        updateStatusLabels();
    }

    private void updateSoundButtonText() {
        soundToggleButton.setText(soundPlayer.isEnabled() ? "Sound: ON" : "Sound: OFF");
    }

    private void updateStatusLabels() {
        chordStatusLabel.setText("Chord: " + gameCore.chordMode.displayName);
        String soundText = soundPlayer.isEnabled() ? "ON" : "OFF";
        startMenuFooterLabel.setText("Chord: " + gameCore.chordMode.displayName + "  |  Sound: " + soundText);
    }

    private void refreshUserInterface() {
        remainingMinesCounter.setValue(gameCore.getRemainingMinesDisplay());
        elapsedSecondsCounter.setValue(elapsedSeconds);

        String undoLabel = "Undo (" + gameCore.remainingUndos + "/" + MinesweeperCore.MAX_UNDOS_PER_GAME + ")";
        undoButton.setText(undoLabel);
        boolean canUndoNow = gameCore.canUndo();
        undoButton.setEnabled(canUndoNow);
        if (undoMenuItem != null) {
            undoMenuItem.setText("Undo Move (" + gameCore.remainingUndos + " left)");
            undoMenuItem.setEnabled(canUndoNow);
        }

        boolean gameActive = !isOnStartMenu && !gameCore.isGameWon && !gameCore.isGameLost && !gameCore.isAwaitingMineDecision;
        hintButton.setEnabled(gameActive);
        if (hintMenuItem != null) {
            hintMenuItem.setEnabled(gameActive);
        }

        if (gameCore.isGameWon) {
            smileyButton.setExpression(SmileyExpression.WON);
        } else if (gameCore.isGameLost || gameCore.isAwaitingMineDecision) {
            smileyButton.setExpression(SmileyExpression.LOST);
        } else {
            smileyButton.setExpression(SmileyExpression.HAPPY);
        }

        updateSoundButtonText();
        updateStatusLabels();
        boardPanel.repaint();
    }

    private void handleUndoAction() {
        if (!gameCore.canUndo()) {
            return;
        }
        if (gameCore.undoLastMove()) {
            activeHint = null;
            hintStatusLabel.setText("Undid last move.");
            hintStatusLabel.setForeground(new Color(40, 40, 120));
            soundPlayer.play("undo");
            if (timerStarted && !gameCore.isFirstClick) {
                gameTimer.start();
            }
            refreshUserInterface();
        }
    }

    private void handleHintAction() {
        if (gameCore.isGameWon || gameCore.isGameLost || gameCore.isAwaitingMineDecision) {
            return;
        }
        MinesweeperCore.HintResult hint = gameCore.findLogicalHint();
        activeHint = hint;
        if (hint == null) {
            hintStatusLabel.setText("No guaranteed logical move found.");
            hintStatusLabel.setForeground(new Color(140, 60, 0));
        } else {
            hintStatusLabel.setText(hint.explanation);
            hintStatusLabel.setToolTipText(hint.explanation);
            hintStatusLabel.setForeground(hint.shouldPlaceFlag ? HINT_MINE_COLOR : HINT_SAFE_COLOR);
            soundPlayer.play("undo");
        }
        boardPanel.repaint();
    }

    private void processActionOutcome(MinesweeperCore.ActionOutcome outcome) {
        if (outcome == MinesweeperCore.ActionOutcome.NONE) {
            return;
        }

        activeHint = null;
        hintStatusLabel.setText(" ");

        switch (outcome) {
            case REVEALED_NUMBER:
                startTimerIfNeeded();
                soundPlayer.play("click");
                refreshUserInterface();
                break;

            case REVEALED_EMPTY_AREA:
                startTimerIfNeeded();
                soundPlayer.play("flood");
                refreshUserInterface();
                break;

            case FLAG_CHANGED:
                soundPlayer.play("flag");
                refreshUserInterface();
                break;

            case WON:
                gameTimer.stop();
                soundPlayer.play("win");
                refreshUserInterface();
                boolean isNewRecord = recordFinishedGame(true);
                String victoryMessage = "You cleared " + gameCore.currentDifficulty.displayName
                        + " in " + elapsedSeconds + " seconds!"
                        + (isNewRecord ? "\nNew Best Time!" : "");
                Object[] winOptions = {"New Game", "Close"};
                int winChoice = JOptionPane.showOptionDialog(
                        this,
                        victoryMessage,
                        "Victory!",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.INFORMATION_MESSAGE,
                        null,
                        winOptions,
                        winOptions[0]
                );
                if (winChoice == JOptionPane.YES_OPTION) {
                    startFreshGame(gameCore.currentDifficulty);
                }
                break;

            case HIT_MINE:
                gameTimer.stop();
                soundPlayer.play("boom");
                refreshUserInterface();

                if (gameCore.isAwaitingMineDecision) {
                    Object[] mineOptions = {
                            "Undo (" + gameCore.remainingUndos + " left)",
                            "New Game",
                            "Give Up"
                    };
                    int choice = JOptionPane.showOptionDialog(
                            this,
                            "Boom! You hit a mine.\nUse an Undo to rescue your move?",
                            "Mine Hit!",
                            JOptionPane.DEFAULT_OPTION,
                            JOptionPane.WARNING_MESSAGE,
                            null,
                            mineOptions,
                            mineOptions[0]
                    );
                    if (choice == 0) {
                        gameCore.undoLastMove();
                        soundPlayer.play("undo");
                        hintStatusLabel.setText("Saved by Undo!");
                        hintStatusLabel.setForeground(new Color(40, 40, 120));
                        if (timerStarted) {
                            gameTimer.start();
                        }
                        refreshUserInterface();
                    } else if (choice == 1) {
                        recordFinishedGame(false);
                        startFreshGame(gameCore.currentDifficulty);
                    } else {
                        gameCore.confirmGameOver();
                        recordFinishedGame(false);
                        refreshUserInterface();
                    }
                } else {
                    recordFinishedGame(false);
                    Object[] loseOptions = {"New Game", "Close"};
                    int loseChoice = JOptionPane.showOptionDialog(
                            this,
                            "Game Over! No Undos remaining.",
                            "Game Over",
                            JOptionPane.YES_NO_OPTION,
                            JOptionPane.ERROR_MESSAGE,
                            null,
                            loseOptions,
                            loseOptions[0]
                    );
                    if (loseChoice == JOptionPane.YES_OPTION) {
                        startFreshGame(gameCore.currentDifficulty);
                    }
                }
                break;

            default:
                break;
        }
    }

    private String preferenceKey(MinesweeperCore.Difficulty difficulty, String metric) {
        return "stats_" + difficulty.name().toLowerCase() + "_" + metric;
    }

    private boolean recordFinishedGame(boolean won) {
        if (gameResultRecorded) {
            return false;
        }
        gameResultRecorded = true;

        MinesweeperCore.Difficulty difficulty = gameCore.currentDifficulty;
        int played = statisticsPreferences.getInt(preferenceKey(difficulty, "played"), 0) + 1;
        statisticsPreferences.putInt(preferenceKey(difficulty, "played"), played);

        if (!won) {
            return false;
        }

        int wins = statisticsPreferences.getInt(preferenceKey(difficulty, "won"), 0) + 1;
        statisticsPreferences.putInt(preferenceKey(difficulty, "won"), wins);

        int previousBest = statisticsPreferences.getInt(preferenceKey(difficulty, "best"), -1);
        if (previousBest == -1 || elapsedSeconds < previousBest) {
            statisticsPreferences.putInt(preferenceKey(difficulty, "best"), elapsedSeconds);
            return true;
        }
        return false;
    }

    private void showStatisticsDialog() {
        String[] columnNames = {"Difficulty", "Played", "Won", "Win Rate", "Best Time"};
        MinesweeperCore.Difficulty[] difficulties = MinesweeperCore.Difficulty.values();
        Object[][] rows = new Object[difficulties.length][columnNames.length];

        for (int index = 0; index < difficulties.length; index++) {
            MinesweeperCore.Difficulty difficulty = difficulties[index];
            int played = statisticsPreferences.getInt(preferenceKey(difficulty, "played"), 0);
            int won = statisticsPreferences.getInt(preferenceKey(difficulty, "won"), 0);
            int best = statisticsPreferences.getInt(preferenceKey(difficulty, "best"), -1);
            String winRate = (played == 0) ? "0%" : String.format("%.1f%%", (won * 100.0) / played);
            String bestText = (best == -1) ? "--" : (best + " s");

            rows[index][0] = difficulty.displayName;
            rows[index][1] = played;
            rows[index][2] = won;
            rows[index][3] = winRate;
            rows[index][4] = bestText;
        }

        DefaultTableModel tableModel = new DefaultTableModel(rows, columnNames) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        JTable table = new JTable(tableModel);
        table.setRowHeight(24);
        table.getTableHeader().setReorderingAllowed(false);
        DefaultTableCellRenderer centerRenderer = new DefaultTableCellRenderer();
        centerRenderer.setHorizontalAlignment(SwingConstants.CENTER);
        for (int col = 0; col < columnNames.length; col++) {
            table.getColumnModel().getColumn(col).setCellRenderer(centerRenderer);
        }

        JScrollPane scrollPane = new JScrollPane(table);
        scrollPane.setPreferredSize(new Dimension(400, 100));

        Object[] options = {"Reset Statistics", "Close"};
        int choice = JOptionPane.showOptionDialog(
                this,
                scrollPane,
                "Minesweeper Statistics",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.PLAIN_MESSAGE,
                null,
                options,
                options[1]
        );

        if (choice == 0) {
            int confirm = JOptionPane.showConfirmDialog(
                    this,
                    "Reset all saved statistics and best times?",
                    "Confirm Reset",
                    JOptionPane.YES_NO_OPTION
            );
            if (confirm == JOptionPane.YES_OPTION) {
                for (MinesweeperCore.Difficulty difficulty : difficulties) {
                    statisticsPreferences.remove(preferenceKey(difficulty, "played"));
                    statisticsPreferences.remove(preferenceKey(difficulty, "won"));
                    statisticsPreferences.remove(preferenceKey(difficulty, "best"));
                }
                showStatisticsDialog();
            }
        }
    }

    private void showCreditsDialog() {
        String html = "<html><div style='text-align:center; padding:6px;'>"
                + "<h2 style='margin:0;'>Minesweeper (Classic Edition)</h2>"
                + "<p style='margin:8px 0 4px 0;'><b>Made by Group Chud Nation</b></p>"
                + "<p style='margin:2px 0;'>Bùi Gia Bảo</p>"
                + "<p style='margin:2px 0;'>Võ Tuấn Kiệt</p>"
                + "<p style='margin:2px 0;'>Trần Khánh Duy</p>"
                + "<p style='margin:2px 0;'>Trần Quốc Bảo</p>"
                + "</div></html>";
        JLabel creditsLabel = new JLabel(html);
        JOptionPane.showMessageDialog(this, creditsLabel, "Credits", JOptionPane.INFORMATION_MESSAGE);
    }

    private class BoardPanel extends JPanel {
        BoardPanel() {
            setBackground(CLASSIC_GRAY);
            setFocusable(true);
            MouseAdapter mouseHandler = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (gameCore.isGameWon || gameCore.isGameLost || gameCore.isAwaitingMineDecision) {
                        return;
                    }
                    int row = e.getY() / tilePixelSize;
                    int column = e.getX() / tilePixelSize;
                    if (!gameCore.isInsideBoard(row, column)) {
                        return;
                    }

                    if (SwingUtilities.isRightMouseButton(e)) {
                        MinesweeperCore.ActionOutcome outcome = gameCore.toggleFlag(row, column);
                        processActionOutcome(outcome);
                    } else if (SwingUtilities.isLeftMouseButton(e)) {
                        if (gameCore.isUnopenedAndUnflagged(row, column) || gameCore.isRevealedNumber(row, column)) {
                            smileyButton.setExpression(SmileyExpression.SURPRISED);
                        }
                    }
                }

                @Override
                public void mouseReleased(MouseEvent e) {
                    if (gameCore.isGameWon || gameCore.isGameLost || gameCore.isAwaitingMineDecision) {
                        return;
                    }
                    smileyButton.setExpression(SmileyExpression.HAPPY);

                    if (!SwingUtilities.isLeftMouseButton(e)) {
                        return;
                    }

                    int row = e.getY() / tilePixelSize;
                    int column = e.getX() / tilePixelSize;
                    if (!gameCore.isInsideBoard(row, column)) {
                        return;
                    }

                    if (gameCore.isUnopenedAndUnflagged(row, column)) {
                        MinesweeperCore.ActionOutcome outcome = gameCore.openCell(row, column);
                        processActionOutcome(outcome);
                    } else if (gameCore.isRevealedNumber(row, column)) {
                        boolean shouldChord = (gameCore.chordMode == MinesweeperCore.ChordMode.SINGLE_CLICK
                                || gameCore.chordMode == MinesweeperCore.ChordMode.AUTO)
                                || (gameCore.chordMode == MinesweeperCore.ChordMode.DOUBLE_CLICK
                                && e.getClickCount() >= 2);
                        if (shouldChord) {
                            MinesweeperCore.ActionOutcome outcome = gameCore.chordCell(row, column);
                            processActionOutcome(outcome);
                        }
                    }
                }
            };
            addMouseListener(mouseHandler);
        }

        void updatePreferredBoardSize() {
            Dimension boardSize = new Dimension(
                    gameCore.columnCount * tilePixelSize,
                    gameCore.rowCount * tilePixelSize
            );
            setPreferredSize(boardSize);
            setMinimumSize(boardSize);
            setMaximumSize(boardSize);
            revalidate();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            for (int row = 0; row < gameCore.rowCount; row++) {
                for (int column = 0; column < gameCore.columnCount; column++) {
                    int x = column * tilePixelSize;
                    int y = row * tilePixelSize;
                    char cell = gameCore.visibleBoard[row][column];
                    drawSingleCell(g2, x, y, tilePixelSize, cell);

                    if (activeHint != null && activeHint.row == row && activeHint.column == column) {
                        Color highlight = activeHint.shouldPlaceFlag ? HINT_MINE_COLOR : HINT_SAFE_COLOR;
                        g2.setColor(highlight);
                        g2.setStroke(new BasicStroke(3f));
                        g2.drawRect(x + 2, y + 2, tilePixelSize - 5, tilePixelSize - 5);
                        g2.setStroke(new BasicStroke(1f));
                    }
                }
            }
            g2.dispose();
        }

        private void drawSingleCell(Graphics2D g2, int x, int y, int size, char cell) {
            if (cell == MinesweeperCore.CELL_HIDDEN
                    || cell == MinesweeperCore.CELL_FLAG
                    || cell == MinesweeperCore.CELL_QUESTION) {
                drawRaisedTile(g2, x, y, size);
                if (cell == MinesweeperCore.CELL_FLAG) {
                    drawFlagIcon(g2, x, y, size);
                } else if (cell == MinesweeperCore.CELL_QUESTION) {
                    drawCenteredText(g2, "?", x, y, size, Color.BLACK, (int) (size * 0.62));
                }
                return;
            }

            if (cell == MinesweeperCore.CELL_TRIGGERED_MINE) {
                g2.setColor(new Color(235, 35, 35));
            } else {
                g2.setColor(CLASSIC_GRAY);
            }
            g2.fillRect(x, y, size, size);
            g2.setColor(REVEALED_GRID_LINE);
            g2.drawRect(x, y, size - 1, size - 1);

            if (cell >= '1' && cell <= '8') {
                int digit = cell - '0';
                drawCenteredText(g2, String.valueOf(digit), x, y, size,
                        NUMBER_COLORS[digit], (int) (size * 0.62));
            } else if (cell == MinesweeperCore.CELL_MINE || cell == MinesweeperCore.CELL_TRIGGERED_MINE) {
                drawMineIcon(g2, x, y, size);
            } else if (cell == MinesweeperCore.CELL_WRONG_FLAG) {
                drawMineIcon(g2, x, y, size);
                g2.setColor(new Color(220, 0, 0));
                g2.setStroke(new BasicStroke(2.2f));
                int pad = Math.max(4, size / 6);
                g2.drawLine(x + pad, y + pad, x + size - pad, y + size - pad);
                g2.drawLine(x + size - pad, y + pad, x + pad, y + size - pad);
                g2.setStroke(new BasicStroke(1f));
            }
        }

        private void drawRaisedTile(Graphics2D g2, int x, int y, int size) {
            g2.setColor(CLASSIC_GRAY);
            g2.fillRect(x, y, size, size);

            int bevel = Math.max(2, size / 11);
            g2.setColor(BEVEL_LIGHT);
            for (int i = 0; i < bevel; i++) {
                g2.drawLine(x + i, y + i, x + size - 1 - i, y + i);
                g2.drawLine(x + i, y + i, x + i, y + size - 1 - i);
            }
            g2.setColor(BEVEL_DARK);
            for (int i = 0; i < bevel; i++) {
                g2.drawLine(x + i, y + size - 1 - i, x + size - 1 - i, y + size - 1 - i);
                g2.drawLine(x + size - 1 - i, y + i, x + size - 1 - i, y + size - 1 - i);
            }
        }

        private void drawCenteredText(Graphics2D g2, String text, int x, int y, int size, Color color, int fontSize) {
            g2.setColor(color);
            g2.setFont(new Font("Monospaced", Font.BOLD, fontSize));
            FontMetrics metrics = g2.getFontMetrics();
            int textX = x + (size - metrics.stringWidth(text)) / 2;
            int textY = y + ((size - metrics.getHeight()) / 2) + metrics.getAscent();
            g2.drawString(text, textX, textY);
        }
    }

    private static void drawFlagIcon(Graphics2D g2, int x, int y, int size) {
        int centerX = x + size / 2;
        int poleTop = y + (int) (size * 0.22);
        int poleBottom = y + (int) (size * 0.72);

        g2.setColor(Color.BLACK);
        g2.fillRect(centerX, poleTop, 2, poleBottom - poleTop);

        int[] flagX = {centerX + 1, centerX - (int) (size * 0.28), centerX + 1};
        int[] flagY = {poleTop, poleTop + (int) (size * 0.16), poleTop + (int) (size * 0.32)};
        g2.setColor(new Color(220, 0, 0));
        g2.fillPolygon(flagX, flagY, 3);

        g2.setColor(Color.BLACK);
        int baseWidth = (int) (size * 0.52);
        g2.fillRect(centerX - baseWidth / 2 + 1, poleBottom, baseWidth, Math.max(3, size / 10));
        int stepWidth = (int) (size * 0.32);
        g2.fillRect(centerX - stepWidth / 2 + 1, poleBottom - 2, stepWidth, 3);
    }

    private static void drawMineIcon(Graphics2D g2, int x, int y, int size) {
        int centerX = x + size / 2;
        int centerY = y + size / 2;
        int bodyRadius = Math.max(5, (int) (size * 0.26));
        int spikeRadius = Math.max(7, (int) (size * 0.36));
        int diagonalSpike = (int) (bodyRadius * 1.18);

        g2.setColor(Color.BLACK);
        g2.setStroke(new BasicStroke(Math.max(1.8f, size / 15f)));
        g2.drawLine(centerX - spikeRadius, centerY, centerX + spikeRadius, centerY);
        g2.drawLine(centerX, centerY - spikeRadius, centerX, centerY + spikeRadius);
        g2.drawLine(centerX - diagonalSpike, centerY - diagonalSpike,
                centerX + diagonalSpike, centerY + diagonalSpike);
        g2.drawLine(centerX - diagonalSpike, centerY + diagonalSpike,
                centerX + diagonalSpike, centerY - diagonalSpike);
        g2.setStroke(new BasicStroke(1f));

        g2.fillOval(centerX - bodyRadius, centerY - bodyRadius, bodyRadius * 2, bodyRadius * 2);

        g2.setColor(Color.WHITE);
        int glintSize = Math.max(2, size / 9);
        g2.fillOval(centerX - bodyRadius / 2, centerY - bodyRadius / 2, glintSize, glintSize);
    }

    private static class StartLogoPanel extends JPanel {
        StartLogoPanel() {
            setBackground(CLASSIC_GRAY);
            Dimension size = new Dimension(330, 76);
            setPreferredSize(size);
            setMinimumSize(size);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            drawMineIcon(g2, 12, 14, 48);
            drawFlagIcon(g2, getWidth() - 60, 14, 48);

            g2.setFont(new Font("Dialog", Font.BOLD, 22));
            FontMetrics titleMetrics = g2.getFontMetrics();
            String title = "MINESWEEPER";
            int titleX = (getWidth() - titleMetrics.stringWidth(title)) / 2;
            g2.setColor(new Color(0, 0, 128));
            g2.drawString(title, titleX, 39);

            g2.setFont(new Font("Dialog", Font.BOLD, 11));
            FontMetrics subMetrics = g2.getFontMetrics();
            String subtitle = "Classic Edition";
            int subX = (getWidth() - subMetrics.stringWidth(subtitle)) / 2;
            g2.setColor(new Color(70, 70, 70));
            g2.drawString(subtitle, subX, 58);

            g2.dispose();
        }
    }

    private static class LedCounterPanel extends JPanel {
        private int value = 0;

        LedCounterPanel() {
            setBackground(Color.BLACK);
            setPreferredSize(new Dimension(62, 34));
            setMinimumSize(new Dimension(62, 34));
            setBorder(BorderFactory.createBevelBorder(
                    BevelBorder.LOWERED,
                    BEVEL_LIGHT, BEVEL_LIGHT, BEVEL_DARK, BEVEL_DARK
            ));
        }

        void setValue(int newValue) {
            value = Math.max(-99, Math.min(999, newValue));
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

            String formatted = (value < 0)
                    ? String.format("-%02d", Math.abs(value))
                    : String.format("%03d", value);

            g2.setFont(new Font("Monospaced", Font.BOLD, 24));
            FontMetrics metrics = g2.getFontMetrics();
            int textX = (getWidth() - metrics.stringWidth(formatted)) / 2;
            int textY = ((getHeight() - metrics.getHeight()) / 2) + metrics.getAscent();

            g2.setColor(new Color(255, 25, 25));
            g2.drawString(formatted, textX, textY);
            g2.dispose();
        }
    }

    private static class SmileyButton extends JButton {
        private SmileyExpression expression = SmileyExpression.HAPPY;

        SmileyButton() {
            setPreferredSize(new Dimension(36, 36));
            setMinimumSize(new Dimension(36, 36));
            setMaximumSize(new Dimension(36, 36));
            setBackground(CLASSIC_GRAY);
            setFocusPainted(false);
            setBorder(BorderFactory.createBevelBorder(
                    BevelBorder.RAISED,
                    BEVEL_LIGHT, BEVEL_LIGHT, BEVEL_DARK, BEVEL_DARK
            ));
        }

        void setExpression(SmileyExpression newExpression) {
            expression = newExpression;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g2 = (Graphics2D) graphics.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int size = Math.min(getWidth(), getHeight()) - 10;
            int x = (getWidth() - size) / 2;
            int y = (getHeight() - size) / 2;
            int cx = x + size / 2;
            int cy = y + size / 2;

            g2.setColor(new Color(255, 232, 40));
            g2.fillOval(x, y, size, size);
            g2.setColor(Color.BLACK);
            g2.setStroke(new BasicStroke(1.5f));
            g2.drawOval(x, y, size, size);

            if (expression == SmileyExpression.HAPPY) {
                g2.fillOval(cx - 5, cy - 5, 3, 3);
                g2.fillOval(cx + 3, cy - 5, 3, 3);
                g2.drawArc(cx - 6, cy - 3, 12, 9, 200, 140);
            } else if (expression == SmileyExpression.SURPRISED) {
                g2.fillOval(cx - 6, cy - 5, 4, 4);
                g2.fillOval(cx + 3, cy - 5, 4, 4);
                g2.drawOval(cx - 3, cy + 1, 6, 6);
            } else if (expression == SmileyExpression.WON) {
                g2.fillRect(cx - 9, cy - 5, 7, 5);
                g2.fillRect(cx + 2, cy - 5, 7, 5);
                g2.drawLine(cx - 2, cy - 3, cx + 2, cy - 3);
                g2.drawLine(cx - 12, cy - 1, cx - 9, cy - 4);
                g2.drawLine(cx + 9, cy - 4, cx + 12, cy - 1);
                g2.drawArc(cx - 6, cy - 2, 12, 8, 200, 140);
            } else if (expression == SmileyExpression.LOST) {
                g2.drawLine(cx - 7, cy - 6, cx - 3, cy - 2);
                g2.drawLine(cx - 3, cy - 6, cx - 7, cy - 2);
                g2.drawLine(cx + 3, cy - 6, cx + 7, cy - 2);
                g2.drawLine(cx + 7, cy - 6, cx + 3, cy - 2);
                g2.drawArc(cx - 5, cy + 2, 10, 7, 20, 140);
            }

            g2.dispose();
        }
    }

    private static class SoundPlayer {
        private final Map<String, Clip> loadedClips = new HashMap<>();
        private boolean enabled = true;

        SoundPlayer() {
            File soundsDirectory = locateSoundsDirectory();
            if (soundsDirectory == null) {
                return;
            }
            String[] soundNames = {"click", "flood", "flag", "boom", "win", "undo"};
            for (String soundName : soundNames) {
                loadClip(soundName, new File(soundsDirectory, soundName + ".wav"));
            }
        }

        private File locateSoundsDirectory() {
            try {
                URI locationUri = MinesweeperGUI.class.getProtectionDomain().getCodeSource().getLocation().toURI();
                File codeLocation = new File(locationUri);
                File currentDirectory = codeLocation.isDirectory() ? codeLocation : codeLocation.getParentFile();
                for (int level = 0; level <= 4 && currentDirectory != null; level++) {
                    File candidate = new File(currentDirectory, "sounds");
                    if (candidate.isDirectory()) {
                        return candidate;
                    }
                    currentDirectory = currentDirectory.getParentFile();
                }
            } catch (Exception ignored) {
            }
            File fallback = new File("sounds");
            return fallback.isDirectory() ? fallback : null;
        }

        private void loadClip(String soundName, File audioFile) {
            if (!audioFile.isFile()) {
                return;
            }
            try (AudioInputStream stream = AudioSystem.getAudioInputStream(audioFile)) {
                Clip clip = AudioSystem.getClip();
                clip.open(stream);
                loadedClips.put(soundName, clip);
            } catch (Exception ignored) {
            }
        }

        boolean isEnabled() {
            return enabled;
        }

        void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        void play(String soundName) {
            if (!enabled) {
                return;
            }
            Clip clip = loadedClips.get(soundName);
            if (clip == null) {
                return;
            }
            try {
                if (clip.isRunning()) {
                    clip.stop();
                }
                clip.setFramePosition(0);
                clip.start();
            } catch (Exception ignored) {
            }
        }

        void closeAll() {
            for (Clip clip : loadedClips.values()) {
                try {
                    clip.close();
                } catch (Exception ignored) {
                }
            }
            loadedClips.clear();
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            MinesweeperGUI window = new MinesweeperGUI();
            window.setVisible(true);
        });
    }
}
