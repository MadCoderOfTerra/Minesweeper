import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.util.prefs.Preferences;

public class GameCanvas extends JPanel implements Runnable {
    public int Width;
    public int Height;
    public int gameSpeed = 1000;
    public int score = 0;
    public int linesClearAmount = 0;
    public boolean running = true;
    public boolean paused = false;
    public boolean gameover = false;

    Grid_ Grid;
    Thread gameThread;

    public GameCanvas() {
        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        Width = (int) screenSize.getWidth();
        Height = (int) screenSize.getHeight();
        Grid = new Grid_(Width, Height);
        setPreferredSize(new Dimension(Width,Height));
        setLayout(null); 
        setFocusable(true);
        initControls();
    }

    public void LaunchGame(){
        gameThread = new Thread(this);
        gameThread.start();
    }

    @Override
    public void run() {
        int c = 0;
        int lastClearedAmount = 0;
        while(running){
            if(lastClearedAmount!=linesClearAmount){
                lastClearedAmount = linesClearAmount;
                c = 0;
            }
            if(linesClearAmount>0)c++;
            if(c>2){
                linesClearAmount = 0;
                c = 0;
            }

            if (!paused && !gameover) {
                update();
            }
            repaint();
            try { Thread.sleep(gameSpeed); } catch (InterruptedException var2) { return; }
            if (!paused && !gameover) {
                gameSpeed = 1000 - 100*(score/2000);
                if(gameSpeed<100) gameSpeed = 100;
            }
        }
    }

    private synchronized void update() {
        if (!running) return;

        Grid.reset();
    }

    private void gameOver() {
        running = false;
        gameover = true;
        Preferences prefs = Preferences.userNodeForPackage(GameCanvas.class);
        int currentHigh = prefs.getInt("HighScore", 0);
        if(score > currentHigh) prefs.putInt("HighScore", score);

        repaint();
    }

    public void initControls() {
        InputMap im = getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = getActionMap();
        im.put(KeyStroke.getKeyStroke("RIGHT"), "right");
        im.put(KeyStroke.getKeyStroke("LEFT"), "left");
        im.put(KeyStroke.getKeyStroke("UP"), "up");
        im.put(KeyStroke.getKeyStroke("DOWN"), "down");
        im.put(KeyStroke.getKeyStroke("SPACE"), "space");
        im.put(KeyStroke.getKeyStroke("C"), "hold");
        im.put(KeyStroke.getKeyStroke("P"), "pause");
        im.put(KeyStroke.getKeyStroke("ESCAPE"), "pause");
        im.put(KeyStroke.getKeyStroke("Q"), "quit");

        am.put("pause", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                if (running && !gameover) {
                    paused = !paused;
                    repaint();
                }
            }
        });

        am.put("quit", new AbstractAction() {
            public void actionPerformed(ActionEvent e) {
                if (paused || gameover) {
                    running = false;

                    Container parent = getParent();
                    if (parent != null && parent.getLayout() instanceof CardLayout) {
                        CardLayout cl = (CardLayout) parent.getLayout();
                        cl.show(parent, "Menu");
                    }
                }
            }
        });

    }

    private void refreshGrid(){
        Grid.reset();
        repaint();
    }

    public void resetGame() {
        Grid = new Grid_(Width, Height);
        score = 0;
        running = true;
        gameover = false;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        g.setColor(new Color(25, 25, 25));
        g.fillRect(0, 0, Width, Height);
        Grid.Draw(g, Width, Height);
        //drawHUD(g);
        g.setColor(Color.LIGHT_GRAY);
        int controlFont = (int)(Grid.CellSize * 0.6);
        g.setFont(new Font("Monospaced", Font.PLAIN, controlFont));
        int textY = Height - (Grid.CellSize * 5) - 30;
        if (gameover) {
            g.setColor(new Color(150, 0, 0, 180));
            g.fillRect(0, 0, Width, Height);
            g.setColor(Color.WHITE);
            g.setFont(new Font("Monospaced", Font.BOLD, Grid.CellSize * 2));
            g.drawString("GAME OVER", (Width / 2) - (Grid.CellSize * 4), Height / 2 - Grid.CellSize);
            g.setColor(Color.YELLOW);
            g.setFont(new Font("Monospaced", Font.BOLD, (int)(Grid.CellSize * 1.5)));
            g.drawString("FINAL SCORE: " + score, (Width / 2) - (Grid.CellSize * 5), Height / 2 + (Grid.CellSize));
            g.setColor(Color.WHITE);
            g.setFont(new Font("Monospaced", Font.PLAIN, (int)(Grid.CellSize * 0.8)));
            g.drawString("Press [Q] to Quit to Menu", (Width / 2) - (Grid.CellSize * 5), Height / 2 + Grid.CellSize * 3);
        } else if (paused) {
            g.setColor(new Color(0, 0, 0, 180));
            g.fillRect(0, 0, Width, Height);
            g.setColor(Color.WHITE);
            g.setFont(new Font("Monospaced", Font.BOLD, Grid.CellSize * 2));
            g.drawString("PAUSED", (Width / 2) - (Grid.CellSize * 3), Height / 2 - Grid.CellSize);
            g.setFont(new Font("Monospaced", Font.PLAIN, (int)(Grid.CellSize * 0.8)));
            g.drawString("Press [P] or [ESC] to Continue", (Width / 2) - (Grid.CellSize * 6), Height / 2 + Grid.CellSize);
            g.drawString("Press [Q] to Quit to Menu", (Width / 2) - (Grid.CellSize * 5), Height / 2 + Grid.CellSize * 2);
        }
    }

    /*private void drawHUD(Graphics g) {
        g.setColor(Color.WHITE);
        int fontSize = (int)(Grid.CellSize * 0.8);
        g.setFont(new Font("Monospaced", Font.BOLD, fontSize));
        int boxSize = Grid.CellSize * 5;
        int gap = Grid.CellSize * 2;
        int topY = Grid.y + Grid.CellSize;
        int rightSideX = Grid.x + (Grid.Columns * Grid.CellSize) + gap;
        g.drawString("SCORE: " + score, rightSideX, topY);
        g.drawString("LEVEL: " + ((1000-gameSpeed)/100), rightSideX, topY + (Grid.CellSize * 1));
        g.drawString("NEXT", rightSideX, topY + (Grid.CellSize * 3));
        g.setColor(new Color(0, 0, 0, 180));
        g.fillRect(rightSideX, topY + (Grid.CellSize * 4), boxSize, boxSize);
        g.setColor(Color.WHITE);
        g.drawRect(rightSideX, topY + (Grid.CellSize * 4), boxSize, boxSize);

        String[] scores = {"","SINGLE!","DOUBLE!!","TRIPLE!!!","QUADRUPLE!!!!!"};
        g.drawString(scores[linesClearAmount],rightSideX,topY + (Grid.CellSize * 12));

        int leftSideX = Grid.x - boxSize - gap;
        g.drawString("HOLD", leftSideX, topY + (Grid.CellSize * 3));
        g.setColor(new Color(0, 0, 0, 180));
        g.fillRect(leftSideX, topY + (Grid.CellSize * 4), boxSize, boxSize);
        g.setColor(Color.WHITE);
        g.drawRect(leftSideX, topY + (Grid.CellSize * 4), boxSize, boxSize);
    }*/
}