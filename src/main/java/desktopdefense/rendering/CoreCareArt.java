package desktopdefense.rendering;

import desktopdefense.core.Game;
import java.awt.Color;
import java.awt.Graphics2D;

import static desktopdefense.core.GameConfig.*;
import static desktopdefense.rendering.PixelUi.*;

/** Core interaction prompt and matching health feedback on the fighter's sprite grid. */
final class CoreCareArt {
    static final Color HEALTH = new Color(0x53db79);
    private static final Color GLEAM = new Color(0xbdffad), WELL = new Color(0x142927),
            SURFACE = new Color(0x20383b), RIM = new Color(0x477467), KEY = new Color(0x345451);
    private static final Color TEAL = new Color(0x3eada7), CORAL = new Color(0xff705d);

    static void beacon(Graphics2D g, Game game) {
        int x = CORE_X, base = GROUND - 14;
        double health = game.coreHealth() / (double)game.coreMax();
        boolean critical = health <= .30;
        double time = game.effectTime();
        double pulse = .5 + .5 * Math.sin(time * (critical ? 6 : 2.5));
        int y = GROUND - 49 + (int)Math.round(3 * Math.sin(time * 2));
        Color energy = critical ? CORAL : MINT;
        int glow = 29 + (int)(pulse * 4);
        g.setColor(new Color(energy.getRed(), energy.getGreen(), energy.getBlue(), 32));
        g.fillOval(x - glow, y - glow, glow * 2, glow * 2);
        g.setColor(new Color(energy.getRed(), energy.getGreen(), energy.getBlue(), 115));
        int angle = (int)(time * 26) % 360;
        for (int quarter = 0; quarter < 4; quarter++)
            g.drawArc(x - 31, y - 31, 62, 62, angle + quarter * 90, 59);
        for (int side = -1; side <= 1; side += 2) {
            int px = x + side * (28 + (int)(pulse * 3));
            rect(g, px - 2, y - 2, 5, 5, EDGE);
            rect(g, px - 1, y - 1, 3, 3, energy);
            rect(g, x + side * 12, base - 11, 2, 11, critical ? CORAL : TEAL);
        }
        rect(g, x - 33, base + 5, 66, 9, EDGE);
        rect(g, x - 26, base, 52, 10, EDGE);
        rect(g, x - 23, base + 2, 46, 3, LIGHT);
        rect(g, x - 15, base + 2, 30, 2, energy);
        for (int i = -3; i <= 3; i++)
            rect(g, x + i * 8 - 2, base + 8, 5, 2, i == (int)(time * 6) % 7 - 3 ? TEXT : energy);
        g.drawImage(Sprites.CORE, x - 21, y - 22, 42, 44, null);
        if (critical) {
            rect(g, x - 6, y - 8, 11, 16, EDGE);
            rect(g, x - 2, y - 6, 3, 7, energy);
            rect(g, x - 2, y + 3, 3, 3, energy);
        }
        if (health < 1) {
            rect(g, x - 27, GROUND - 82, 54, 7, EDGE);
            rect(g, x - 25, GROUND - 80, 50, 3, LIGHT);
            rect(g, x - 25, GROUND - 80, (int)Math.ceil(50 * health), 3, health <= .5 && !critical ? GOLD : energy);
        }
    }

    static void prompt(Graphics2D g, Game game) {
        if (!game.ticking() || game.mode() == Game.Mode.SHOP) return;
        if (game.downed()) {
            int x = CORE_X - 61, y = GROUND - 103;
            plate(g, x, y, 122, 29, WELL, MINT);
            g.drawImage(Sprites.HEART_BREAK, x + 6, y + 5, 16, 16, null);
            label(g, "부활   " + ((game.respawnTicks() + 59) / 60) + "초", x + 28, y + 17, 12, TEXT);
            rect(g, x + 28, y + 21, 85, 3, KEY);
            rect(g, x + 28, y + 21, 85 * (Game.RESPAWN_TICKS - game.respawnTicks()) / Game.RESPAWN_TICKS, 3, MINT);
            return;
        }
        if (!game.nearCore()) return;
        int w = 146, h = 31, x = Math.min(CORE_X - w / 2, WIDTH - w - 5), y = GROUND - 119;
        boolean held = game.healHeld();
        Color accent = held ? HEALTH : MINT;
        plate(g, x, y, w, h, held ? WELL : SURFACE, held ? HEALTH : RIM);
        rect(g, CORE_X - 5, y + h - 1, 10, 2, EDGE);
        rect(g, CORE_X - 3, y + h + 1, 6, 2, RIM);
        rect(g, CORE_X - 1, y + h + 3, 2, 2, accent);
        if (held) {
            rect(g, x + 7, y + 7, 17, 17, KEY);
            cross(g, x + 15, y + 15, 2, game.healPulse() > .45 ? GLEAM : HEALTH);
            String state = game.healLocked() ? "피격 · 대기" : game.healing() ? "회복 중" : "체력 가득";
            label(g, state, x + 29, y + 16, 11, TEXT);
            String hp = game.heroHealth() + " / " + game.heroMax();
            g.setFont(BODY.deriveFont(11f));
            label(g, hp, x + w - 8 - g.getFontMetrics().stringWidth(hp), y + 16, 11, GLEAM);
            meter(g, x + 29, y + 20, w - 37, game);
        } else {
            key(g, x + 7, y + 6, "B");
            label(g, "상점", x + 29, y + 20, 11, TEXT);
            if (game.skillPoints() > 0) rect(g, x + 52, y + 7, 4, 4, GOLD);
            rect(g, x + 60, y + 8, 1, 15, RIM);
            key(g, x + 68, y + 6, "S");
            label(g, "길게 회복", x + 90, y + 20, 11, GLEAM);
        }
    }

    private static void key(Graphics2D g, int x, int y, String key) {
        rect(g, x, y + 2, 19, 18, EDGE);
        rect(g, x + 1, y, 17, 17, RIM);
        rect(g, x + 2, y + 1, 15, 14, KEY);
        label(g, key, x + 5, y + 13, 12, TEXT);
    }

    static void meter(Graphics2D g, int x, int y, int width, Game game) {
        rect(g, x, y, width, 5, EDGE);
        int inner = width - 2;
        rect(g, x + 1, y + 1, inner, 3, KEY);
        int filled = (int)Math.round(inner * game.heroHealth() / (double)game.heroMax());
        rect(g, x + 1, y + 1, filled, 3, HEALTH);
        rect(g, x + 1, y + 1, filled, 1, GLEAM);
    }

    static void channel(Graphics2D g, Game game) {
        if (!game.healing() || !game.ticking() || game.mode() == Game.Mode.SHOP) return;
        int fromY = GROUND - 47, toY = (int)game.footY() - 20;
        for (int i = 0; i < 3; i++) {
            double t = (game.effectTime() * 1.35 + i / 3.0) % 1;
            int px = (int)Math.round(CORE_X + (game.x() - CORE_X) * t);
            int py = (int)Math.round(fromY + (toY - fromY) * t - 8 * Math.sin(Math.PI * t));
            rect(g, px - 2, py - 1, 4, 3, RIM);
            rect(g, px - 1, py - 1, 2, 2, GLEAM);
        }
    }

    static void recovery(Graphics2D g, Game game) {
        if (!game.ticking() || game.mode() == Game.Mode.SHOP) return;
        int x = (int)Math.round(game.x()), y = (int)Math.round(game.footY());
        if (game.healing()) {
            // Two staggered motes rise past the shoulders without hiding the character.
            for (int i = 0; i < 2; i++) {
                double t = (game.effectTime() * 1.7 + i * .5) % 1;
                int side = i == 0 ? -1 : 1;
                int dx = side * (13 + (int)(5 * t));
                cross(g, x + dx, y - 6 - (int)(27 * t), 1, t < .6 ? HEALTH : GLEAM);
            }
        }
        double pulse = game.healPulse();
        if (pulse > 0) {
            int tx = Math.clamp(x <= CORE_X ? x - 33 : x + 16, 2, WIDTH - 24);
            int ty = y - 32 - (int)((1 - pulse) * 12);
            String gain = "+" + game.lastHealAmount();
            label(g, gain, tx + 1, ty + 1, 13, EDGE);
            label(g, gain, tx, ty, 13, GLEAM);
        }
    }

    private static void cross(Graphics2D g, int cx, int cy, int p, Color color) {
        rect(g, cx - 2 * p, cy - p / 2, 5 * p, p + 1, color);
        rect(g, cx - p / 2, cy - 2 * p, p + 1, 5 * p, color);
    }

    private CoreCareArt() {}
}
