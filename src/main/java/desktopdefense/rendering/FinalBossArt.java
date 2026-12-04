package desktopdefense.rendering;

import desktopdefense.core.EnemyShot;
import desktopdefense.core.FinalBoss;
import desktopdefense.core.Game;
import desktopdefense.core.MonsterType;
import java.awt.*;
import static desktopdefense.core.GameConfig.*;
import static desktopdefense.rendering.PixelUi.*;

final class FinalBossArt {
    private static final Color BLUE = new Color(0x427dc9), ICE = new Color(0x8ce8ff),
            NAVY = new Color(0x263956), IVORY = new Color(0xf3f6ea), PURPLE = new Color(0xaf99ef);

    static void actor(Graphics2D scene, Game.Enemy e, double time, double death) {
        actorAt(scene, e, time, death, (int)Math.round(e.x()), (int)Math.round(e.footY()), e.size());
    }

    static void actorAt(Graphics2D scene, Game.Enemy e, double time, double death, int x, int foot, int size) {
        var g = (Graphics2D)scene.create();
        try {
            g.translate(x, foot);
            if (death > 0) {
                g.setComposite(AlphaComposite.SrcOver.derive((float)Math.clamp(1 - death, 0, 1)));
                g.scale(1 + .18 * death, 1 - .55 * death);
            }
            if (e.type() == MonsterType.POPUP) {
                g.scale(size / 32.0, size / 32.0);
                g.translate(-16, -32);
                window(g, 1, 5, 30, 24, BLUE);
                label(g, "!", 13, 24, 12, IVORY);
            } else {
                var b = e.finalBoss();
                boolean glow = e.flashing() || b.armored() || b.warning() != null && (int)(time * 12) % 2 == 0;
                g.drawImage(BossSprites.frame(b.kind, time, glow), -size / 2, -size, size, size, null);
            }
        } finally { g.dispose(); }
    }

    static void hazards(Graphics2D g, Game.Enemy e) {
        FinalBoss b = e.finalBoss();
        if (b.frostActive()) {
            int cx = (int)b.frostX();
            rect(g, cx - FinalBoss.FROST_RADIUS, GROUND - 3, 2 * FinalBoss.FROST_RADIUS, 3, BLUE);
            for (int x = cx - 64; x < cx + 64; x += 11) rect(g, x, GROUND - 5, 5, 3, ICE);
        }
        if (b.terminalActive()) {
            int x = (int)b.terminalX() - 17;
            window(g, x, GROUND - 31, 34, 29, EDGE);
            label(g, ">_", x + 5, GROUND - 10, 12, MINT);
        }
        if (b.warning() == null) return;
        int sx = (int)b.originX(), sy = (int)b.originY(), tx = (int)b.targetX(), ty = (int)b.targetY();
        Color c = b.windup() > .70 ? IVORY : ICE;
        switch (b.warning()) {
            case SHOCKWAVE -> groundWarning(g, sx, FinalBoss.SHOCK_RADIUS, 18, c);
            case FREEZE -> groundWarning(g, tx, FinalBoss.FROST_RADIUS, 9, c);
            case ZOOM -> groundWarning(g, tx, FinalBoss.ZOOM_RADIUS, 50, PURPLE);
            case TERMINAL, POPUPS -> {
                int reach = (int)(14 + 12 * b.windup());
                g.setColor(c);
                g.drawRect(sx - reach, sy - reach, 2 * reach, 2 * reach);
            }
            default -> {
                double spread = b.spread(b.warning());
                if (spread > 0) for (int side : new int[]{-1, 1}) {
                    var tip = b.aim(side * spread);
                    for (int i = 1; i <= 12; i++) {
                        double t = i / 12.0;
                        rect(g, (int)(sx + (tip.x - sx) * t), (int)(sy + (tip.y - sy) * t), 2, 1, c);
                    }
                }
                for (int i = 1; i <= 24; i++) {
                    double t = i / 24.0;
                    rect(g, (int)(sx + (tx - sx) * t), (int)(sy + (ty - sy) * t), 3, 1, c);
                }
                g.setColor(c);
                g.drawRect(tx - 4, ty - 4, 8, 8);
            }
        }
    }

    private static void groundWarning(Graphics2D g, int cx, int radius, int height, Color c) {
        int y = GROUND - height;
        rect(g, cx - radius, y, 2, height, c);
        rect(g, cx + radius - 2, y, 2, height, c);
        for (int x = cx - radius; x < cx + radius; x += 9) rect(g, x, y, 4, 2, c);
    }

    static void shot(Graphics2D g, EnemyShot shot) {
        int x = (int)shot.x(), y = (int)shot.y();
        switch (shot.kind) {
            case ICE -> {
                rect(g, x - 7, y - 2, 14, 4, BLUE);
                rect(g, x - 4, y - 4, 8, 8, ICE);
                rect(g, x - 1, y - 6, 2, 12, IVORY);
            }
            case CODE -> {
                rect(g, x - 12, y - 7, 24, 13, EDGE);
                label(g, "ls", x - 6, y + 3, 10, MINT);
            }
            case WINDOW -> window(g, x - 10, y - 7, 20, 14, BLUE);
            case MISSILE -> {
                rect(g, (int)shot.tailX() - 3, (int)shot.tailY() - 2, 8, 4, GOLD);
                rect(g, x - 6, y - 6, 12, 12, EDGE);
                rect(g, x - 5, y - 5, 10, 10, PURPLE);
                rect(g, x - 2, y - 1, 5, 3, IVORY);
            }
            case NORMAL -> throw new IllegalArgumentException("Normal shot uses the icon monster palette");
        }
    }

    static void impact(Graphics2D g, Game.Effect e, double p) {
        int x = (int)e.x(), y = (int)e.y();
        if (e.type() == Game.EffectType.PRISM_BEAM) {
            if (p > .55) return;
            Stroke old = g.getStroke();
            g.setColor(BLUE);
            g.setStroke(new BasicStroke(2 * e.radius() + 1, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.drawLine(x, y, (int)e.endX(), (int)e.endY());
            g.setStroke(old);
            g.setColor(IVORY);
            g.drawLine(x, y, (int)e.endX(), (int)e.endY());
        } else if (e.type() == Game.EffectType.BLUE_WAVE) {
            int reach = (int)(e.radius() * Math.min(1, p * 3));
            for (int sign : new int[]{-1, 1}) {
                rect(g, x + sign * reach - 4, GROUND - 15, 8, 15, BLUE);
                rect(g, x + sign * reach - 2, GROUND - 18, 4, 15, ICE);
            }
        } else {
            int w = (int)(e.radius() * Math.min(1, .2 + p * 3));
            window(g, x - w, GROUND - w, 2 * w, w, PURPLE);
        }
    }

    private static void window(Graphics2D g, int x, int y, int w, int h, Color color) {
        rect(g, x, y, w, h, EDGE);
        rect(g, x + 2, y + 2, w - 4, h - 4, color);
        rect(g, x + 2, y + 2, w - 4, 3, ICE);
        rect(g, x + 4, y + 2, 2, 2, BLUE);
    }

    private FinalBossArt() {}
}
