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
            int horizon = laneTop + 12;
            g.setPaint(new LinearGradientPaint(0, 0, 0, horizon,
                    new float[]{0, .38f, .66f, .87f, 1},
                    new Color[]{ink(0x101735), ink(0x35376c), ink(0x965986), ink(0xf38a83), ink(0xffca97)}));
            g.fillRect(0, 0, WIDTH, HEIGHT);
            var random = new Random(417);
            for (int i = 0; i < 120; i++) {
                int x = random.nextInt(WIDTH), y = 6 + random.nextInt(horizon * 2 / 3);
                g.setColor(i % 4 == 0 ? ink(0xffe8c2) : ink(0x9692c6));
                g.fillRect(x, y, 1 + i % 2, 1 + i % 2);
                if (i % 19 == 0) {
                    g.fillRect(x - 2, y, 5, 1);
                    g.fillRect(x, y - 3, 1, 7);
                }
            }
            sun(g, 806, horizon - 118);
            for (int i = 0; i < 15; i++) {
                int y = horizon - random.nextInt(55, 197);
                cloud(g, random, random.nextInt(-120, WIDTH), y, random.nextInt(15, 49));
            }
            ridge(g, random, horizon + 14, 0xad6882, 45);
            ridge(g, random, horizon + 38, 0x755279, 43);
            city(g, random, horizon + 78, 0x534473, 0x634e7c, 0xd08b98, 104);
            city(g, random, horizon + 126, 0x31315a, 0x413962, 0xb48696, 115);
            city(g, random, HEIGHT + 12, 0x191f40, 0x232947, 0x54608c, 83);
            g.setPaint(new GradientPaint(0, HEIGHT - 100, new Color(13,19,43,0), 0, HEIGHT, new Color(13,19,43,175)));
            g.fillRect(0, HEIGHT - 100, WIDTH, 100);
        } finally { g.dispose(); }
        return image;
    }

    private static void sun(Graphics2D g, int cx, int cy) {
        int radius = 71;
        g.setPaint(new RadialGradientPaint(cx, cy, 175, new float[]{0, .46f, 1},
                new Color[]{ink(0xffab72), new Color(255,138,104,100), new Color(255,124,100,0)}));
        g.fillRect(cx - 175, cy - 175, 350, 350);
        g.setPaint(new GradientPaint(0, cy - radius, ink(0xfff5c8), 0, cy + radius, ink(0xff9f76)));
        for (int dy = -radius; dy <= radius; dy += 2) {
            if (dy > 1 && dy % 12 < 2 + dy / 13) continue;
            int dx = (int)Math.sqrt(radius * radius - dy * dy) / 2 * 2;
            g.fillRect(cx - dx, cy + dy, dx * 2, 2);
        }
    }

    private static void cloud(Graphics2D g, Random random, int x, int y, int width) {
        int peak = 2;
        Color body = new Color(83, 53, 109, 83), rim = new Color(255, 165, 138, 110);
        for (int i = 0; i < width; i++) {
            peak = Math.clamp(peak + random.nextInt(-2, 3), 1, Math.min(9, width - i));
            g.setColor(body);
            g.fillRect(x + 6 * i, y - 2 * peak, 6, peak * 2);
        }
        g.setColor(rim);
        g.fillRect(x + 24, y, width * 4, 2);
        g.fillRect(x - 18, y + 4, width * 2, 2);
        g.fillRect(x + width * 5, y + 8, width, 2);
    }

    private static void ridge(Graphics2D g, Random random, int base, int color, int amplitude) {
        g.setColor(ink(color));
        int height = 24;
        for (int x = 0; x < WIDTH; x += 6) {
            height = Math.clamp(height + random.nextInt(-7, 8), 0, amplitude);
            g.fillRect(x, base - height, 6, HEIGHT - base + height);
        }
    }

    private static void city(Graphics2D g, Random random, int base, int wall, int face, int light, int maxHeight) {
        int x = -15;
        while (x < WIDTH) {
            int w = 18 + random.nextInt(36), h = 15 + random.nextInt(maxHeight);
            int top = base - h;
            g.setColor(ink(wall));
            g.fillRect(x, top, w, HEIGHT - top);
            if (w > 30) {
                g.fillRect(x + 8, top - 6, w - 18, 6);
                if (h > 70) {
                    g.fillRect(x + 10, top - 25, 2, 19);
                    g.setColor(ink(0xff9788));
                    g.fillRect(x + 10, top - 26, 2, 2);
                }
            }
            g.setColor(ink(face));
            g.fillRect(x, top, w / 3, HEIGHT - top);
            g.fillRect(x - 2, top, w + 4, 2);
            var warm = ink(light);
            var cool = ink(0x7889bd);
            for (int wy = top + 7; wy < Math.min(HEIGHT, base); wy += 9) {
                for (int wx = x + 4; wx < x + w - 4; wx += 7) {
                    int lamp = random.nextInt(13);
                    if (lamp >= 3) continue;
                    g.setColor(lamp == 0 ? cool : warm);
                    g.fillRect(wx, wy, 3, 3);
                }
            }
            x += w + random.nextInt(0, 6);
        }
    }
}
