import javax.swing.*;
import java.awt.*;

public class Launcher extends JFrame {
    public static final int WIDTH = 854;
    public static final int HEIGHT = 480;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel container = new JPanel(cardLayout);

    public Launcher() {
        super("Minesweeper Launcher");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(WIDTH, HEIGHT);
        setResizable(false);
        setLocationRelativeTo(null);

        container.add(createMenuPanel(), "Menu");
        container.add(createCreditsPanel(), "Credits");
        setContentPane(container);
    }

    private JPanel createMenuPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(Color.BLACK);

        Box box = Box.createVerticalBox();

        JLabel title = new JLabel("<html>" +
                "<font color='#FD3F59'>M</font>" +
                "<font color='#FFC82E'>I</font>" +
                "<font color='#FEFB34'>N</font>" +
                "<font color='#53DA3F'>E</font>" +
                "<font color='#01EDFA'>S</font>" +
                "<font color='#DD0AB2'>W</font>" +
                "<font color='#FD3F59'>E</font>" +
                "<font color='#FFC82E'>E</font>" +
                "<font color='#FEFB34'>P</font>" +
                "<font color='#01EDFA'>E</font>" +
                "<font color='#01EDDC'>R</font>" +
                "</html>");
        title.setFont(new Font("Monospaced", Font.BOLD, 68));
        title.setAlignmentX(Component.CENTER_ALIGNMENT);

        JButton classicBtn = new JButton("CLASSIC MODE");
        JButton customBtn = new JButton("CUSTOM MODE");
        JButton creditsBtn = new JButton("CREDITS");
        JButton exitBtn = newButton("EXIT");

        styleButton(classicBtn, new Color(0, 180, 0));
        styleButton(customBtn, new Color(0, 100, 255));
        styleButton(creditsBtn, new Color(255, 128, 0));
        styleButton(exitBtn, new Color(200, 0, 0));

        classicBtn.addActionListener(e -> {
            dispose();
            SwingUtilities.invokeLater(() -> {
                MinesweeperGUI classicWindow = new MinesweeperGUI();
                classicWindow.setVisible(true);
            });
        });

        customBtn.addActionListener(e -> {
            dispose();
            SwingUtilities.invokeLater(() -> {
                CustomGame customWindow = new CustomGame();
                customWindow.setVisible(true);
            });
        });

        creditsBtn.addActionListener(e -> cardLayout.show(container, "Credits"));
        exitBtn.addActionListener(e -> System.exit(0));

        box.add(title);
        box.add(Box.createVerticalStrut(24));
        box.add(classicBtn);
        box.add(Box.createVerticalStrut(12));
        box.add(customBtn);
        box.add(Box.createVerticalStrut(12));
        box.add(creditsBtn);
        box.add(Box.createVerticalStrut(12));
        box.add(exitBtn);

        panel.add(box);
        return panel;
    }

    private JButton newButton(String text) {
        return new JButton(text);
    }

    private JPanel createCreditsPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(Color.BLACK);

        JLabel creditsLabel = new JLabel("<html><center>" +
                "<h1 style='font-size: 36px; color: #FF8000; margin: 0;'>CREDITS</h1><br>" +
                "<div style='font-size: 20px; color: white;'>Made by Group Chud Nation<br><i>" +
                "Bùi Gia Bảo<br>" +
                "Võ Tuấn Kiệt<br>" +
                "Trần Khánh Duy<br>" +
                "Trần Quốc Bảo" +
                "</i></div></center></html>");
        creditsLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        JButton backBtn = new JButton("BACK");
        styleButton(backBtn, new Color(128, 0, 128));
        backBtn.addActionListener(e -> cardLayout.show(container, "Menu"));

        Box box = Box.createVerticalBox();
        box.add(creditsLabel);
        box.add(Box.createVerticalStrut(28));
        box.add(backBtn);

        panel.add(box);
        return panel;
    }

    private void styleButton(JButton btn, Color bgColor) {
        Dimension fixedSize = new Dimension(260, 48);
        btn.setBackground(bgColor);
        btn.setForeground(Color.WHITE);
        btn.setFont(new Font("Monospaced", Font.BOLD, 20));
        btn.setFocusPainted(false);
        btn.setOpaque(true);
        btn.setAlignmentX(Component.CENTER_ALIGNMENT);
        btn.setMinimumSize(fixedSize);
        btn.setPreferredSize(fixedSize);
        btn.setMaximumSize(fixedSize);
        btn.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(Color.WHITE, 3),
                BorderFactory.createEmptyBorder(6, 20, 6, 20)
        ));
    }

    public static void main(String[] args) {
        System.setProperty("sun.java2d.uiScale", "1.0");
        SwingUtilities.invokeLater(() -> {
            Launcher launcher = new Launcher();
            launcher.setVisible(true);
        });
    }
}