import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.plaf.basic.BasicScrollBarUI;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;

public class CustomGame extends JFrame {
    public static final int WIDTH = 1280;
    public static final int HEIGHT = 720;
    public static final int MIN_GRID = 5;
    public static final int MAX_GRID = 50;
    public static final int MIN_TILE_SIZE = 40;

    private static final Color BG_DARK = Color.BLACK;
    private static final Color PANEL_DARK = new Color(18, 22, 28);
    private static final Color COLOR_SAFE = new Color(0x53DA3F);
    private static final Color COLOR_ALARM = new Color(0xFF4D4D);
    private static final Color COLOR_WARN = new Color(0xFFA500);
    private static final Color COLOR_CYAN = new Color(0x01EDFA);

    private static final Color BTN_RESTART = new Color(0, 125, 195);
    private static final Color BTN_UNDO = new Color(185, 115, 0);
    private static final Color BTN_HINT = new Color(0, 150, 65);
    private static final Color BTN_SOUND = new Color(55, 75, 95);
    private static final Color BTN_CHANGE = new Color(175, 45, 45);
    private static final Color BTN_DISABLED = new Color(45, 50, 58);

    private static final Color TILE_GRAY = new Color(192, 192, 192);
    private static final Color TILE_LIGHT = Color.WHITE;
    private static final Color TILE_DARK = new Color(128, 128, 128);
    private static final Color GRID_LINE = new Color(120, 120, 120);
    private static final Color[] NUM_COLORS = {
            Color.BLACK,
            new Color(0, 0, 255),
            new Color(0, 128, 0),
            new Color(220, 0, 0),
            new Color(0, 0, 128),
            new Color(128, 0, 0),
            new Color(0, 128, 128),
            Color.BLACK,
            new Color(100, 100, 100)
    };

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel cards = new JPanel(cardLayout);

    private final MinesweeperCore core = new MinesweeperCore();
    private final AudioEngine audioEngine = new AudioEngine();

    private final JLabel statusLabel = new JLabel("Mines left: 0 | Time: 0s");
    private final JLabel hintLabel = new JLabel(" ");
    private final JButton undoButton = new JButton("Undo");
    private final JButton soundButton = new JButton("Sound: ON");
    private final CustomBoardPanel boardPanel = new CustomBoardPanel();

    private final Timer timer;
    private int elapsedSeconds = 0;
    private boolean timerStarted = false;
    private int currentGridSize = 10;
    private int currentBombs = 15;
    private int tileSize = 32;
    private MinesweeperCore.HintResult activeHint = null;

    public CustomGame() {
        super("Minesweeper - Custom Mode");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(WIDTH, HEIGHT);
        setResizable(false);
        setLocationRelativeTo(null);

        timer = new Timer(1000, e -> {
            elapsedSeconds++;
            updateHud();
        });

        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                timer.stop();
                audioEngine.closeAll();
            }
        });

        cards.add(createSetupPanel(), "Setup");
        cards.add(createGamePanel(), "Game");
        setContentPane(cards);
        cardLayout.show(cards, "Setup");
    }

    private JPanel createSetupPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(BG_DARK);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(12, 14, 12, 14);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        JLabel title = new JLabel("Input custom value", SwingConstants.CENTER);
        title.setForeground(COLOR_CYAN);
        title.setFont(new Font("Monospaced", Font.BOLD, 42));
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 3;
        panel.add(title, gbc);

        JTextField sizeField = new JTextField("10", 8);
        JTextField bombsField = new JTextField("15", 8);
        styleField(sizeField);
        styleField(bombsField);

        JLabel capLabel = new JLabel("Max (60%): " + computeMaxBombs(10));
        capLabel.setForeground(COLOR_SAFE);
        capLabel.setFont(new Font("Monospaced", Font.PLAIN, 16));

        Runnable refreshCap = () -> {
            try {
                int n = Integer.parseInt(sizeField.getText().trim());
                if (n >= MIN_GRID && n <= MAX_GRID) {
                    capLabel.setForeground(COLOR_SAFE);
                    capLabel.setText("Max (60%): " + computeMaxBombs(n));
                    return;
                }
            } catch (NumberFormatException ignored) {
            }
            capLabel.setForeground(COLOR_ALARM);
            capLabel.setText("Max (60%): -- (5-50)");
        };

        sizeField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { refreshCap.run(); }
            @Override public void removeUpdate(DocumentEvent e) { refreshCap.run(); }
            @Override public void changedUpdate(DocumentEvent e) { refreshCap.run(); }
        });

        gbc.gridwidth = 1;
        gbc.gridy = 1;
        gbc.gridx = 0;
        panel.add(makeLabel("Square grid size:", Color.WHITE), gbc);
        gbc.gridx = 1;
        panel.add(sizeField, gbc);
        JLabel rangeHint = new JLabel("(5 - 50)");
        rangeHint.setForeground(COLOR_SAFE);
        rangeHint.setFont(new Font("Monospaced", Font.PLAIN, 16));
        gbc.gridx = 2;
        panel.add(rangeHint, gbc);

        gbc.gridy = 2;
        gbc.gridx = 0;
        panel.add(makeLabel("Bombs:", Color.WHITE), gbc);
        gbc.gridx = 1;
        panel.add(bombsField, gbc);
        gbc.gridx = 2;
        panel.add(capLabel, gbc);

        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.CENTER, 18, 8));
        buttonRow.setBackground(BG_DARK);

        JButton startBtn = new JButton("START GAME");
        JButton backBtn = new JButton("BACK TO LAUNCHER");
        styleButton(startBtn, BTN_HINT, 18, 8, 18);
        styleButton(backBtn, BTN_CHANGE, 18, 8, 18);

        startBtn.addActionListener(e -> {
            try {
                int n = Integer.parseInt(sizeField.getText().trim());
                int bombs = Integer.parseInt(bombsField.getText().trim());

                if (n < MIN_GRID || n > MAX_GRID) {
                    JOptionPane.showMessageDialog(this,
                            "Grid size must be between " + MIN_GRID + " and " + MAX_GRID + ".");
                    return;
                }

                int maxBombs = computeMaxBombs(n);
                if (bombs < 1 || bombs > maxBombs) {
                    JOptionPane.showMessageDialog(this,
                            "Bombs must be between 1 and " + maxBombs + " (60% rounded).");
                    return;
                }

                audioEngine.playSfx("click");
                startCustomBoard(n, bombs);
            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(this, "Enter whole numbers for grid size and bombs.");
            }
        });

        backBtn.addActionListener(e -> {
            timer.stop();
            audioEngine.closeAll();
            dispose();
            SwingUtilities.invokeLater(() -> {
                Launcher launcher = new Launcher();
                launcher.setVisible(true);
            });
        });

        buttonRow.add(startBtn);
        buttonRow.add(backBtn);

        gbc.gridy = 3;
        gbc.gridx = 0;
        gbc.gridwidth = 3;
        panel.add(buttonRow, gbc);

        return panel;
    }

    private JPanel createGamePanel() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBackground(BG_DARK);
        panel.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));

        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 4));
        topBar.setBackground(BG_DARK);

        statusLabel.setForeground(COLOR_SAFE);
        statusLabel.setFont(new Font("Monospaced", Font.BOLD, 18));

        JButton restartBtn = new JButton("Restart");
        JButton hintBtn = new JButton("Hint");
        JButton changeSizeBtn = new JButton("Change Size");

        styleButton(restartBtn, BTN_RESTART, 13, 5, 12);
        styleButton(undoButton, BTN_UNDO, 13, 5, 12);
        styleButton(hintBtn, BTN_HINT, 13, 5, 12);
        styleButton(soundButton, BTN_SOUND, 13, 5, 12);
        styleButton(changeSizeBtn, BTN_CHANGE, 13, 5, 12);

        restartBtn.addActionListener(e -> {
            audioEngine.playSfx("click");
            startCustomBoard(currentGridSize, currentBombs);
        });
        undoButton.addActionListener(e -> handleUndo());
        hintBtn.addActionListener(e -> handleHint());
        soundButton.addActionListener(e -> {
            audioEngine.setEnabled(!audioEngine.isEnabled());
            updateHud();
        });
        changeSizeBtn.addActionListener(e -> {
            timer.stop();
            activeHint = null;
            audioEngine.stopSfx();
            audioEngine.setGameplayActive(false);
            audioEngine.stopEndTrack();
            cardLayout.show(cards, "Setup");
        });

        topBar.add(statusLabel);
        topBar.add(restartBtn);
        topBar.add(undoButton);
        topBar.add(hintBtn);
        topBar.add(soundButton);
        topBar.add(changeSizeBtn);

        JPanel centerWrapper = new JPanel(new GridBagLayout());
        centerWrapper.setBackground(BG_DARK);
        centerWrapper.add(boardPanel);

        JScrollPane scrollPane = new JScrollPane(centerWrapper);
        scrollPane.getViewport().setBackground(BG_DARK);
        scrollPane.setBorder(BorderFactory.createLineBorder(COLOR_CYAN, 2));
        scrollPane.getVerticalScrollBar().setUI(new NeonScrollBarUI());
        scrollPane.getHorizontalScrollBar().setUI(new NeonScrollBarUI());
        scrollPane.getVerticalScrollBar().setPreferredSize(new Dimension(18, 0));
        scrollPane.getHorizontalScrollBar().setPreferredSize(new Dimension(0, 18));
        scrollPane.getVerticalScrollBar().setUnitIncrement(24);
        scrollPane.getHorizontalScrollBar().setUnitIncrement(24);

        setBanner(COLOR_SAFE, "Left-click: open | Right-click: flag/? | Click number: chord");
        hintLabel.setFont(new Font("Monospaced", Font.BOLD, 14));
        hintLabel.setHorizontalAlignment(SwingConstants.CENTER);

        panel.add(topBar, BorderLayout.NORTH);
        panel.add(scrollPane, BorderLayout.CENTER);
        panel.add(hintLabel, BorderLayout.SOUTH);
        return panel;
    }

    private void setBanner(Color color, String text) {
        hintLabel.setForeground(color);
        hintLabel.setText(text);
    }

    private int computeMaxBombs(int n) {
        return (int) Math.round(n * n * 0.60);
    }

    private void startCustomBoard(int n, int bombs) {
        timer.stop();
        elapsedSeconds = 0;
        timerStarted = false;
        activeHint = null;
        currentGridSize = n;
        currentBombs = bombs;

        core.startCustomGame(n, bombs);

        int usableW = WIDTH - 80;
        int usableH = HEIGHT - 160;
        tileSize = Math.max(MIN_TILE_SIZE, Math.min(usableW / n, usableH / n));

        Dimension boardDim = new Dimension(n * tileSize, n * tileSize);
        boardPanel.setPreferredSize(boardDim);
        boardPanel.setMinimumSize(boardDim);
        boardPanel.revalidate();

        setBanner(COLOR_SAFE, "SAFE ZONE READY // Left-click: open | Right-click: flag/? | Click number: chord");
        updateHud();

        audioEngine.stopSfx();
        audioEngine.stopEndTrack();
        audioEngine.setGameplayActive(true);
        cardLayout.show(cards, "Game");
        boardPanel.repaint();
    }

    private void handleUndo() {
        if (core.undoLastMove()) {
            activeHint = null;
            audioEngine.playSfx("undo");
            setBanner(COLOR_SAFE, "Undid last move — back to safe.");
            updateHud();
            boardPanel.repaint();
        }
    }

    private void handleHint() {
        if (core.isGameWon || core.isGameLost || core.isAwaitingMineDecision) {
            return;
        }
        activeHint = core.findLogicalHint();
        if (activeHint == null) {
            setBanner(COLOR_WARN, "No guaranteed logical hint right now.");
        } else {
            audioEngine.playSfx("undo");
            Color c = activeHint.shouldPlaceFlag ? COLOR_ALARM : COLOR_SAFE;
            setBanner(c, activeHint.explanation);
        }
        boardPanel.repaint();
    }

    private void handleOutcome(MinesweeperCore.ActionOutcome outcome) {
        if (outcome == MinesweeperCore.ActionOutcome.NONE) {
            return;
        }
        activeHint = null;

        switch (outcome) {
            case REVEALED_NUMBER:
                startTimerIfNeeded();
                setBanner(COLOR_SAFE, "Clear.");
                audioEngine.playSfx("click");
                break;
            case REVEALED_EMPTY_AREA:
                startTimerIfNeeded();
                setBanner(COLOR_SAFE, "Clear.");
                audioEngine.playSfx("flood");
                break;
            case FLAG_CHANGED:
                audioEngine.playSfx("flag");
                break;
            case WON:
                timer.stop();
                audioEngine.setGameplayActive(false);
                audioEngine.playEndTrack("win");
                setBanner(COLOR_SAFE, "Cleared!");
                updateHud();
                boardPanel.repaint();
                JOptionPane.showMessageDialog(this,
                        "You cleared " + currentGridSize + "x" + currentGridSize
                                + " in " + elapsedSeconds + "s!");
                return;
            case HIT_MINE:
                timer.stop();
                audioEngine.setGameplayActive(false);
                audioEngine.playSfx("boom");
                audioEngine.playEndTrack("gameover");
                setBanner(COLOR_ALARM, "Gameover, literally.");
                updateHud();
                boardPanel.repaint();

                if (core.isAwaitingMineDecision) {
                    int choice = JOptionPane.showOptionDialog(
                            this,
                            "Ouch, undo?",
                            "Mine Alarm",
                            JOptionPane.YES_NO_OPTION,
                            JOptionPane.WARNING_MESSAGE,
                            null,
                            new Object[]{"Undo", "Give Up"},
                            "Undo"
                    );
                    if (choice == 0) {
                        core.undoLastMove();
                        audioEngine.playSfx("undo");
                        audioEngine.stopEndTrack();
                        audioEngine.setGameplayActive(true);
                        setBanner(COLOR_SAFE, "Rescue successful.");
                        timer.start();
                    } else {
                        core.confirmGameOver();
                    }
                } else {
                    JOptionPane.showMessageDialog(this, "Game Over!");
                }
                break;
            default:
                break;
        }

        updateHud();
        boardPanel.repaint();
    }

    private void startTimerIfNeeded() {
        if (!timerStarted && !core.isGameWon && !core.isGameLost && !core.isAwaitingMineDecision) {
            timerStarted = true;
            timer.start();
        }
    }

    private void updateHud() {
        int remaining = core.getRemainingMinesDisplay();
        statusLabel.setForeground(core.isGameLost ? COLOR_ALARM : COLOR_SAFE);
        statusLabel.setText("Mines left: " + remaining + " | Time: " + elapsedSeconds + "s");

        boolean canUndo = core.canUndo();
        undoButton.setText("Undo (" + core.remainingUndos + "/" + MinesweeperCore.MAX_UNDOS_PER_GAME + ")");
        undoButton.setEnabled(canUndo);
        undoButton.setBackground(canUndo ? BTN_UNDO : BTN_DISABLED);
        undoButton.setForeground(canUndo ? Color.WHITE : new Color(150, 155, 165));

        boolean soundOn = audioEngine.isEnabled();
        soundButton.setText(soundOn ? "Sound: ON" : "Sound: OFF");
        soundButton.setBackground(soundOn ? BTN_SOUND : BTN_DISABLED);
        soundButton.setForeground(soundOn ? Color.WHITE : new Color(170, 175, 185));
    }

    private JLabel makeLabel(String text, Color color) {
        JLabel l = new JLabel(text);
        l.setForeground(color);
        l.setFont(new Font("Monospaced", Font.BOLD, 20));
        return l;
    }

    private void styleField(JTextField field) {
        field.setFont(new Font("Monospaced", Font.BOLD, 20));
        field.setHorizontalAlignment(SwingConstants.CENTER);
    }

    private void styleButton(JButton btn, Color baseBg, int fontSize, int padV, int padH) {
        btn.setBackground(baseBg);
        btn.setForeground(Color.WHITE);
        btn.setFont(new Font("Monospaced", Font.BOLD, fontSize));
        btn.setFocusPainted(false);
        btn.setContentAreaFilled(false);
        btn.setOpaque(true);
        btn.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        btn.putClientProperty("baseBg", baseBg);
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.WHITE, 2),
                BorderFactory.createEmptyBorder(padV, padH, padV, padH)
        ));

        btn.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                if (!btn.isEnabled()) {
                    return;
                }
                Color c = (Color) btn.getClientProperty("baseBg");
                btn.setBackground(c.brighter());
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (!btn.isEnabled()) {
                    return;
                }
                Color c = (Color) btn.getClientProperty("baseBg");
                btn.setBackground(c);
            }
        });
    }

    private static class NeonScrollBarUI extends BasicScrollBarUI {
        @Override
        protected void configureScrollBarColors() {
            thumbColor = COLOR_CYAN;
            thumbHighlightColor = Color.WHITE;
            thumbDarkShadowColor = new Color(0, 120, 140);
            trackColor = PANEL_DARK;
            trackHighlightColor = BG_DARK;
        }

        @Override
        protected JButton createDecreaseButton(int orientation) {
            return createArrowButton("▲".equals(arrowText(orientation)) ? "▲" : "◀");
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return createArrowButton("▼".equals(arrowText(orientation)) ? "▼" : "▶");
        }

        private String arrowText(int orientation) {
            return (orientation == SwingConstants.HORIZONTAL) ? "◀" : "▲";
        }

        private JButton createArrowButton(String glyph) {
            JButton btn = new JButton(glyph);
            btn.setBackground(PANEL_DARK);
            btn.setForeground(COLOR_CYAN);
            btn.setFont(new Font("Monospaced", Font.BOLD, 10));
            btn.setFocusPainted(false);
            btn.setBorder(BorderFactory.createLineBorder(new Color(0, 140, 165), 1));
            btn.setPreferredSize(new Dimension(18, 18));
            return btn;
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, Rectangle trackBounds) {
            g.setColor(trackColor);
            g.fillRect(trackBounds.x, trackBounds.y, trackBounds.width, trackBounds.height);
            g.setColor(new Color(45, 55, 70));
            g.drawRect(trackBounds.x, trackBounds.y, trackBounds.width - 1, trackBounds.height - 1);
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle thumbBounds) {
            if (thumbBounds.isEmpty() || !scrollbar.isEnabled()) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            Color fill = isDragging ? Color.WHITE : (isThumbRollover() ? COLOR_CYAN.brighter() : COLOR_CYAN);
            g2.setColor(fill);
            g2.fillRect(thumbBounds.x + 2, thumbBounds.y + 2,
                    Math.max(4, thumbBounds.width - 4), Math.max(4, thumbBounds.height - 4));
            g2.setColor(BG_DARK);
            g2.drawRect(thumbBounds.x + 2, thumbBounds.y + 2,
                    Math.max(4, thumbBounds.width - 4), Math.max(4, thumbBounds.height - 4));
            g2.dispose();
        }
    }

    private class CustomBoardPanel extends JPanel {
        CustomBoardPanel() {
            setBackground(BG_DARK);
            addMouseListener(new MouseAdapter() {
                @Override
                public void mouseReleased(MouseEvent e) {
                    if (core.isGameWon || core.isGameLost || core.isAwaitingMineDecision) {
                        return;
                    }
                    int row = e.getY() / tileSize;
                    int col = e.getX() / tileSize;
                    if (!core.isInsideBoard(row, col)) {
                        return;
                    }

                    if (SwingUtilities.isRightMouseButton(e)) {
                        handleOutcome(core.toggleFlag(row, col));
                    } else if (SwingUtilities.isLeftMouseButton(e)) {
                        if (core.isUnopenedAndUnflagged(row, col)) {
                            handleOutcome(core.openCell(row, col));
                        } else if (core.isRevealedNumber(row, col)) {
                            handleOutcome(core.chordCell(row, col));
                        }
                    }
                }
            });
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            if (core.visibleBoard == null) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();

            for (int r = 0; r < core.rowCount; r++) {
                for (int c = 0; c < core.columnCount; c++) {
                    int x = c * tileSize;
                    int y = r * tileSize;
                    char cell = core.visibleBoard[r][c];

                    if (cell == MinesweeperCore.CELL_HIDDEN
                            || cell == MinesweeperCore.CELL_FLAG
                            || cell == MinesweeperCore.CELL_QUESTION) {
                        g2.setColor(TILE_GRAY);
                        g2.fillRect(x, y, tileSize, tileSize);
                        g2.setColor(TILE_LIGHT);
                        g2.drawLine(x, y, x + tileSize - 1, y);
                        g2.drawLine(x, y, x, y + tileSize - 1);
                        g2.setColor(TILE_DARK);
                        g2.drawLine(x, y + tileSize - 1, x + tileSize - 1, y + tileSize - 1);
                        g2.drawLine(x + tileSize - 1, y, x + tileSize - 1, y + tileSize - 1);

                        if (cell == MinesweeperCore.CELL_FLAG) {
                            drawCentered(g2, "F", x, y, COLOR_ALARM);
                        } else if (cell == MinesweeperCore.CELL_QUESTION) {
                            drawCentered(g2, "?", x, y, Color.BLACK);
                        }
                    } else {
                        g2.setColor(cell == MinesweeperCore.CELL_TRIGGERED_MINE
                                ? COLOR_ALARM
                                : TILE_GRAY);
                        g2.fillRect(x, y, tileSize, tileSize);
                        g2.setColor(GRID_LINE);
                        g2.drawRect(x, y, tileSize - 1, tileSize - 1);

                        if (cell >= '1' && cell <= '8') {
                            int d = cell - '0';
                            drawCentered(g2, String.valueOf(d), x, y, NUM_COLORS[d]);
                        } else if (cell == MinesweeperCore.CELL_MINE
                                || cell == MinesweeperCore.CELL_TRIGGERED_MINE) {
                            drawCentered(g2, "*", x, y, Color.BLACK);
                        } else if (cell == MinesweeperCore.CELL_WRONG_FLAG) {
                            drawCentered(g2, "X", x, y, COLOR_ALARM);
                        }
                    }

                    if (activeHint != null && activeHint.row == r && activeHint.column == c) {
                        g2.setColor(activeHint.shouldPlaceFlag ? COLOR_ALARM : COLOR_SAFE);
                        g2.setStroke(new BasicStroke(2f));
                        g2.drawRect(x + 1, y + 1, tileSize - 3, tileSize - 3);
                        g2.setStroke(new BasicStroke(1f));
                    }
                }
            }
            g2.dispose();
        }

        private void drawCentered(Graphics2D g2, String text, int x, int y, Color color) {
            g2.setColor(color);
            int fontSize = Math.max(10, (int) (tileSize * 0.6));
            g2.setFont(new Font("Monospaced", Font.BOLD, fontSize));
            FontMetrics fm = g2.getFontMetrics();
            int tx = x + (tileSize - fm.stringWidth(text)) / 2;
            int ty = y + ((tileSize - fm.getHeight()) / 2) + fm.getAscent();
            g2.drawString(text, tx, ty);
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            CustomGame window = new CustomGame();
            window.setVisible(true);
        });
    }
}