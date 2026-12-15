package desktopdefense.rendering;

import desktopdefense.core.Game;
import java.awt.*;
import static desktopdefense.core.GameConfig.*;
import static desktopdefense.rendering.PixelUi.*;

/** World-space feedback. The simulation owns the clock, including pause and wave transitions. */
final class CombatArt {
    private static final Color CYAN = new Color(0x6beaff), VIOLET = new Color(0xa787ff),
            HOT = new Color(0xfff7d2), AMBER = new Color(0xff9b49), SCARLET = new Color(0xff756c),
            DARK_RED = new Color(0x7c3447), SHADE = new Color(0x1c2234);
    private static final Font FIGURES = new Font(Font.MONOSPACED, Font.BOLD, 13);

    static void enemyStatus(Graphics2D g, Game.Enemy enemy, double time) {
        int x = (int)Math.round(enemy.x());
        int y = (int)enemy.footY() - enemy.size() - 9;
        if (!enemy.isBoss() && enemy.health() < enemy.maxHealth()) {
            int width = Math.min(50, enemy.size()), left = x - width / 2;
            rect(g, left - 1, y - 1, width + 2, 5, EDGE);
            rect(g, left, y, width, 3, DARK_RED);
            rect(g, left, y, (int)Math.ceil(width * enemy.trailingHealth() / enemy.maxHealth()), 3, HOT);
            rect(g, left, y, (int)Math.ceil(width * (double)enemy.health() / enemy.maxHealth()), 3, RED);
        }
        if (enemy.burning()) {
            int fx = x - 18, fy = y - 6;
            int flicker = (int)(time * 14) % 3;
            rect(g, fx - 3, fy - 4, 7, 5, DARK_RED);
            rect(g, fx - 2, fy - 5, 5, 5, AMBER);
            rect(g, fx - 1, fy - 7 - flicker, 2, 4, AMBER);
            rect(g, fx, fy - 3, 2, 3, HOT);
        }
        if (enemy.stunned()) {
            for (int i = 0; i < 3; i++) {
                double a = time * 8 + i * Math.PI * 2 / 3;
                star(g, x + (int)(Math.cos(a) * 13), y + 9 + (int)(Math.sin(a) * 3), 2, CYAN);
            }
        }
        if (enemy.hitAge() < .45 && enemy.recentDamage() > 0) {
            int lift = (int)(16 * Math.sqrt(enemy.hitAge() / .45));
            int offset = enemy.isBoss() ? enemy.size() / 2 - 2 : 0;
            number(g, Integer.toString(enemy.recentDamage()), x + offset, y - 5 - lift,
                    enemy.recentDamage() >= 100 ? GOLD : HOT);
        }
    }

    private static void number(Graphics2D g, String value, int centerX, int y, Color color) {
        g.setFont(FIGURES);
        int width = g.getFontMetrics().stringWidth(value);
        int x = Math.clamp(centerX - width / 2, 2, WIDTH - width - 2);
        g.setColor(EDGE);
        g.drawString(value, x - 1, y);
        g.drawString(value, x + 1, y);
        g.drawString(value, x, y - 1);
        g.drawString(value, x, y + 2);
        g.setColor(color);
        g.drawString(value, x, y);
    }

    static void impact(Graphics2D g, Game.Effect effect, double t) {
        int x = (int)effect.x(), y = (int)effect.y();
        switch (effect.type()) {
            case DODGE -> {
                int dir = effect.endX() < effect.x() ? 1 : -1;
                for (int i = 0; i < 5; i++) {
                    int px = x + dir * (int)(t * 26 - i * 5);
                    int len = (int)((1 - t) * (18 + i % 3 * 6));
                    rect(g, px - (dir > 0 ? len : 0), y - 13 + i * 6, len, 2, i % 2 == 0 ? CYAN : HOT);
                }
                star(g, x, y - 5, (int)(8 * (1 - t)), HOT);
            }
            case HERO_HIT, CORE_HIT -> {
                boolean core = effect.type() == Game.EffectType.CORE_HIT;
                int radius = (int)(10 + (core ? 37 : 23) * Math.sqrt(t));
                if (core && t < .6) {
                    g.setColor(SCARLET);
                    g.drawOval(x - radius, y - radius, radius * 2, radius * 2);
                }
                chips(g, x, y, radius, t, SCARLET);
                number(g, "−" + effect.amount(), core ? x + 42 : x + 18, y - 22 - (int)(t * 19), RED);
            }
            case LAND, AIR_JUMP -> {
                boolean air = effect.type() == Game.EffectType.AIR_JUMP;
                if (t > .62) return;
                int spread = (int)(8 + 25 * t);
                for (int side = -1; side <= 1; side += 2) {
                    int px = x + side * spread;
                    int lift = (int)(Math.sin(t * 5) * (air ? -6 : 6));
                    rect(g, px - 3, y - lift - 3, 6, 2, air ? CYAN : MUTED);
                    rect(g, px + side * 5, y - lift * 2 - 2, 3, 2, air ? HOT : TEXT);
                }
                if (air) {
                    g.setColor(MINT);
                    g.drawOval(x - spread, y - 2, spread * 2, 5);
                }
            }
            case REVIVE -> {
                for (int i = 0; i < 9; i++) {
                    int px = x + i * 6 - 24;
                    int py = y - (int)(t * (48 + (i * 23) % 42));
                    rect(g, px, py, 2, (int)(16 * (1 - t)), MINT);
                    star(g, px, py, i % 2 + 1, HOT);
                }
            }
            case SHOCK -> shock(g, x, t);
            case DELETE -> {
                chips(g, x, y, (int)(8 + 34 * Math.sqrt(t)), t, MINT);
                int bounty = effect.fallen().type().bounty;
                if (bounty > 0) {
                    int cx = Math.clamp(x, 25, WIDTH - 28);
                    int baseline = y - effect.fallen().size() / 2 - 4 - (int)(20 * Math.sqrt(t));
                    coin(g, cx - 22, baseline - 12);
                    number(g, "+" + bounty, cx + 8, baseline, GOLD);
                }
            }
            case SUMMON -> chips(g, x, y, (int)(40 * (1 - t)), t, GOLD);
            case HIT -> {
                if (t < .25) {
                    int size = (int)(10 * (1 - t * 4));
                    star(g, x, y, size, HOT);
                    g.setColor(AMBER);
                    g.drawLine(x - size, y + size, x + size, y - size);
                }
                chips(g, x, y, (int)(5 + 22 * Math.sqrt(t)), t, AMBER);
            }
            default -> throw new IllegalArgumentException("Unsupported impact " + effect.type());
        }
    }

    private static void star(Graphics2D g, int x, int y, int radius, Color color) {
        rect(g, x - radius, y, radius * 2 + 1, 1, color);
        rect(g, x, y - radius, 1, radius * 2 + 1, color);
    }

    private static void chips(Graphics2D g, int x, int y, int radius, double t, Color color) {
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + .3;
            int px = x + (int)(Math.cos(a) * radius);
            int py = y + (int)(Math.sin(a) * radius + 12 * t * t);
            int size = (int)((1 - t) * 4 + .7);
            rect(g, px, py, size, size, i % 3 == 0 ? HOT : color);
        }
    }

    private static void shock(Graphics2D g, int x, double t) {
        int reach = (int)(Game.SHOCK_RANGE * (1 - Math.pow(1 - t, 4)));
        for (int side = -1; side <= 1; side += 2) {
            for (int i = 0; i < 7; i++) {
                int px = x + side * (reach - i * 6);
                int h = (int)((1 - t) * (23 - 2 * i));
                rect(g, px - 3, GROUND - h, 6, h, i % 2 == 0 ? AMBER : SCARLET);
                rect(g, px - 2, GROUND - h, 4, 3, HOT);
            }
        }
    }

    static void beam(Graphics2D g, Game.Effect effect, double t) {
        if (t > .36) return;
        boolean strong = effect.type() == Game.EffectType.OVERCHARGE;
        int left = (int)Math.min(effect.x(), effect.endX()), width = (int)Math.abs(effect.endX() - effect.x());
        int y = (int)effect.y(), h = (int)((strong ? 6 : 3) * (1 - t / .36)) + 1;
        rect(g, left, y - h - 1, width, h * 2 + 2, SHADE);
        rect(g, left, y - h, width, h * 2, strong ? VIOLET : CYAN);
        rect(g, left, y - 1, width, 2, Color.WHITE);
        if (strong) {
            int dir = effect.endX() < effect.x() ? -1 : 1;
            for (int i = (int)(t * 90); i < width; i += 26)
                star(g, (int)effect.x() + dir * i, y - h, 2, HOT);
        }
    }

    static void lightning(Graphics2D g, Game.Effect effect, double t) {
        if (t > .48) return;
        int x = (int)effect.x(), y = (int)effect.y();
        Stroke old = g.getStroke();
        for (int i = 1; i <= 7; i++) {
            int dx = (int)(effect.x() + (effect.endX() - effect.x()) * i / 7);
            int dy = (int)(effect.y() + (effect.endY() - effect.y()) * i / 7);
            if (i < 7) dy += (i % 2 == 0 ? 1 : -1) * (3 + (int)(t * 11));
            g.setStroke(new BasicStroke(t < .25 ? 4 : 2));
            g.setColor(VIOLET);
            g.drawLine(x, y, dx, dy);
            g.setStroke(old);
            g.setColor(HOT);
            g.drawLine(x, y, dx, dy);
            x = dx;
            y = dy;
        }
    }

    private CombatArt() {}
}
