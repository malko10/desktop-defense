package desktopdefense.rendering;

import java.awt.*;

/** Square highlights, stepped edges and a 5 x 7 display alphabet shared by the game panels. */
final class PixelUi {
    static final Color EDGE = new Color(0x111728), PANEL = new Color(0x253149), LIGHT = new Color(0x495978),
            TEXT = new Color(0xf5f2dd), MUTED = new Color(0xb1c2d1), MINT = new Color(0x91e7cc),
            GOLD = new Color(0xffcf82), RED = new Color(0xff998d);
    static final Font BODY = new Font(Font.DIALOG, Font.BOLD, 15);
    private static final String[] LETTERS = {
            "0e11111f111111", "1e11111e11111e", "0f10101010100f", "1e11111111111e",
            "1f10101e10101f", "1f10101e101010", "0f10101711110f", "1111111f111111",
            "1f04040404041f", "0702020212120c", "11121418141211", "1010101010101f",
            "111b1515111111", "11191915131311", "0e11111111110e", "1e11111e101010",
            "0e11111115120d", "1e11111e141211", "0f10100e01011e", "1f040404040404",
            "1111111111110e", "11111111110a04", "1111111515150a", "11110a040a1111",
            "11110a04040404", "1f01020408101f"};
    private static final int[][] ROWS = new int[LETTERS.length][7];
    static {
        for (int i = 0; i < LETTERS.length; i++)
            for (int y = 0; y < 7; y++) ROWS[i][y] = Integer.parseInt(LETTERS[i].substring(y * 2, y * 2 + 2), 16);
    }

    static void title(Graphics2D g, String value, int x, int y, int scale, Color color) {
        g.setColor(color);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c != ' ') {
                int[] rows = ROWS[c - 'A'];
                for (int row = 0; row < 7; row++)
                    for (int col = 0; col < 5; col++)
                        if ((rows[row] & (16 >> col)) != 0)
                            g.fillRect(x + col * scale, y + row * scale, scale, scale);
            }
            x += 6 * scale;
        }
    }

    static void label(Graphics2D g, String value, int x, int baseline, int size, Color color) {
        g.setFont(BODY.deriveFont((float) size));
        g.setColor(color);
        g.drawString(value, x, baseline);
    }

    static void keycap(Graphics2D g, String key, int x, int y, int width, Color ink) {
        rect(g, x, y, width, 16, EDGE);
        rect(g, x + 2, y + 14, width - 4, 1, LIGHT);
        g.setFont(BODY.deriveFont(11f));
        g.setColor(ink);
        g.drawString(key, x + (width - g.getFontMetrics().stringWidth(key)) / 2, y + 12);
    }

    static void rect(Graphics2D g, int x, int y, int w, int h, Color color) {
        g.setColor(color);
        g.fillRect(x, y, w, h);
    }

    static void plate(Graphics2D g, java.awt.Rectangle r, Color fill, Color trim) {
        plate(g, r.x, r.y, r.width, r.height, fill, trim);
    }

    static void plate(Graphics2D g, int x, int y, int w, int h, Color fill, Color trim) {
        rect(g, x + 4, y, w - 8, h, EDGE);
        rect(g, x, y + 4, w, h - 8, EDGE);
        rect(g, x + 3, y + 5, w - 6, h - 10, fill);
        rect(g, x + 6, y + 3, w - 12, h - 6, fill);
        rect(g, x + 6, y + 3, w - 12, 2, trim);
        rect(g, x + 3, y + 6, 2, h - 12, trim);
        rect(g, x + w - 12, y + h - 8, 6, 2, trim);
    }

    static void coin(Graphics2D g, int x, int y) {
        rect(g, x + 3, y, 8, 14, EDGE);
        rect(g, x, y + 3, 14, 8, EDGE);
        rect(g, x + 3, y + 2, 8, 10, new Color(0xdb9250));
        rect(g, x + 2, y + 4, 10, 6, GOLD);
        rect(g, x + 5, y + 3, 3, 7, new Color(0xfff3b9));
    }

    private PixelUi() {}
}
