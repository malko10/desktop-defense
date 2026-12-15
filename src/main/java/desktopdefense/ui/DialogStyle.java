package desktopdefense.ui;

import desktopdefense.rendering.GameRenderer;
import java.awt.*;
import javax.swing.*;
import javax.swing.plaf.basic.BasicButtonUI;
import static javax.swing.BorderFactory.*;

/** Scoped to the game's secondary windows. The platform file chooser keeps its native settings. */
final class DialogStyle {
    static final Color INK = new Color(0x192334), TEXT = new Color(0xf5f2dd), MINT = new Color(0x91e7cc),
            GOLD = new Color(0xffcf82), MUTED = new Color(0xb1c2d1);
    static final Image ICON = GameRenderer.applicationIcon();
    private static final Color TILE = new Color(0x304059), EDGE = new Color(0x101728),
            LIT = new Color(0x425774), LINE = new Color(0x495978);

    static void panel(JPanel panel) {
        panel.setBackground(INK);
        panel.setBorder(createCompoundBorder(createMatteBorder(3, 0, 0, 0, MINT), createEmptyBorder(11, 15, 13, 15)));
    }

    static JLabel heading(String title) {
        var label = new JLabel(title, new ImageIcon(ICON), SwingConstants.LEADING);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 16f));
        label.setForeground(TEXT);
        label.setIconTextGap(9);
        return label;
    }

    static void field(JTextField field) {
        field.setForeground(TEXT);
        field.setDisabledTextColor(MUTED);
        field.setCaretColor(MINT);
        field.setBackground(field.isEditable() ? EDGE : TILE);
        field.setBorder(createCompoundBorder(createLineBorder(LINE), createEmptyBorder(5, 6, 5, 6)));
    }

    static void button(JButton button, boolean primary) {
        button.setUI(new BasicButtonUI() {
            @Override public void paint(Graphics g, JComponent c) {
                var model = button.getModel();
                boolean hot = button.isFocusOwner() || model.isRollover();
                int w = button.getWidth(), h = button.getHeight();
                g.setColor(EDGE);
                g.fillRect(0, 0, w, h);
                g.setColor(primary ? (hot ? new Color(0xb3f6df) : MINT) : hot ? LIT : TILE);
                g.fillRect(1, model.isPressed() ? 3 : 1, w - 2, h - 4);
                g.setColor(hot ? GOLD : primary ? TEXT : LINE);
                g.fillRect(3, 1, w - 6, 2);
                if (button.isFocusOwner()) g.drawRect(1, 1, w - 3, h - 3);
                super.paint(g, c);
            }
        });
        button.setOpaque(false);
        button.setRolloverEnabled(true);
        button.setContentAreaFilled(false);
        button.setForeground(primary ? EDGE : TEXT);
        button.setBorder(createEmptyBorder(8, 12, 9, 12));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    private DialogStyle() {}
}
