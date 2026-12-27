import javax.swing.*;
import java.awt.*;

public class CustomGame extends JFrame {
    public static final int WIDTH = 1280;
    public static final int HEIGHT = 720;

    public CustomGame() {
        super("Minesweeper - Custom Mode");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(WIDTH, HEIGHT);
        setResizable(false);
        setLocationRelativeTo(null);

        JPanel content = new JPanel();
        content.setBackground(Color.WHITE);
        setContentPane(content);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            CustomGame window = new CustomGame();
            window.setVisible(true);
        });
    }
}