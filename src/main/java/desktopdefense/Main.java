package desktopdefense;

import desktopdefense.ui.GameWindow;
import java.awt.GraphicsEnvironment;
import javax.swing.SwingUtilities;

public final class  Main {
    public static void main(String[] args) {
        if (GraphicsEnvironment.isHeadless()) {
            System.err.println("Desktop Defense requires a graphical desktop.");
            return;
        }
        boolean windowed = java.util.Arrays.asList(args).contains("--windowed");
        SwingUtilities.invokeLater(() -> new GameWindow().open(windowed));
    }
}
