package desktopdefense.rendering;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Random;
import static desktopdefense.core.GameConfig.*;

/** Cached original pixel landscape for the windowed fallback. World rendering is independent. */
final class Backdrop {
    private static Color ink(int rgb) { return new Color(rgb); }

    static BufferedImage paint(int laneTop) {
        var image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        try {
            g.setPaint(new GradientPaint(0, 0, ink(0x242b50), 0, GROUND, ink(0xef9985)));
            g.fillRect(0, 0, WIDTH, HEIGHT);
            var random = new Random(417);
            for (int i = 0; i < 87; i++) {
                int x = random.nextInt(WIDTH), y = 20 + random.nextInt(laneTop - 35);
                g.setColor(i % 4 == 0 ? ink(0xc8b4b0) : ink(0x8f839b));
                g.fillRect(x, y, 2, 2);
                if (i % 17 == 0) { g.fillRect(x - 2, y, 6, 2); g.fillRect(x, y - 2, 2, 6); }
            }
            // A stepped, scan-lined sun. The same pixel vocabulary is used for the skyline and actors.
            int cx = 800, cy = laneTop - 90, radius = 69;
            for (int dy = -radius; dy < radius; dy += 3) {
                if (dy > 5 && (dy + radius) % 15 < 3 + (dy - 5) / 20) continue;
                int dx = (int) Math.sqrt(radius * radius - dy * dy) / 3 * 3;
                g.setColor(dy < -24 ? ink(0xffdab0) : dy < 12 ? ink(0xffc39c) : ink(0xf4a68d));
                g.fillRect(cx - dx, cy + dy, dx * 2, 3);
            }
            ridge(g, random, laneTop - 43, 0x8c7893, 70);
            ridge(g, random, laneTop - 4, 0x655e7e, 45);
            city(g, random, GROUND - 40, 0x595672, 0xa78b91, 115);
            city(g, random, GROUND - 4, 0x373e5b, 0x86788a, 82);
        } finally { g.dispose(); }
        return image;
    }

    private static void ridge(Graphics2D g, Random random, int base, int color, int amplitude) {
        g.setColor(ink(color));
        int height = 24;
        for (int x = 0; x < WIDTH; x += 8) {
            height = Math.clamp(height + random.nextInt(-7, 8), 0, amplitude);
            g.fillRect(x, base - height, 8, GROUND - base + height);
        }
    }

    private static void city(Graphics2D g, Random random, int base, int wall, int light, int maxHeight) {
        int x = -15;
        while (x < WIDTH) {
            int w = 12 + random.nextInt(37), h = 10 + random.nextInt(maxHeight);
            int top = base - h;
            g.setColor(ink(wall));
            g.fillRect(x, top, w, GROUND - top);
            if (w > 30) {
                g.fillRect(x + 8, top - 5, w - 18, 5);
                if (h > 60) g.fillRect(x + 10, top - 17, 2, 14);
            }
            g.setColor(ink(light));
            for (int wy = top + 7; wy < base; wy += 9)
                for (int wx = x + 4; wx < x + w - 3; wx += 7)
                    if (random.nextInt(5) == 0) g.fillRect(wx, wy, 3, 2);
            x += w + random.nextInt(1, 9);
        }
    }
}
