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
        double charge = b.windup();
        Color c = charge > .77 ? IVORY : RED;
        String action = switch (b.warning()) {
            case LASER -> "프리즘 빔";
            case SHOCKWAVE -> "충격파";
            case FREEZE -> "빙결 지대";
            case ZOOM -> "화면 압축";
            case ICE -> "얼음 결정";
            case WINDOW -> "창 투척";
            case CODE -> "코드 난사";
            case TERMINAL -> "터미널";
            case POPUPS -> "팝업 소환";
            case MISSILE -> "미사일";
        };
        castBar(g, e, charge, action, c);
        switch (b.warning()) {
            case SHOCKWAVE -> groundWarning(g, sx, FinalBoss.SHOCK_RADIUS, 18, charge, c);
            case FREEZE -> groundWarning(g, tx, FinalBoss.FROST_RADIUS, 10, charge, ICE);
            case ZOOM -> groundWarning(g, tx, FinalBoss.ZOOM_RADIUS, 50, charge, PURPLE);
            case TERMINAL, POPUPS -> {
                int reach = (int)(e.size() * .6 + 10 * (1 - charge));
                brackets(g, sx, sy, reach, c);
            }
            default -> {
                double spread = b.spread(b.warning());
                if (spread > 0) for (int side = -1; side <= 1; side += 2) {
                    var tip = b.aim(side * spread);
                    aimLine(g, sx, sy, (int)tip.x, (int)tip.y, charge, c, 13);
                }
                aimLine(g, sx, sy, tx, ty, charge, c, 8);
            }
        }
    }

    static void folderWarning(Graphics2D g, Game.Enemy e) {
        double charge = e.shockCharge();
        Color c = charge < .77 ? GOLD : IVORY;
        castBar(g, e, charge, "충격파", c);
        groundWarning(g, (int)e.x(), Game.SHOCK_RANGE, 22, charge, c);
    }

    // Only the corners overlay the player. The centre remains clear during the entire windup.
    static void target(Graphics2D g, FinalBoss boss) {
        if (boss.warning() == null) return;
        switch (boss.warning()) {
            case LASER, ICE, WINDOW, CODE, MISSILE -> {
                int radius = 9 + (int)(12 * (1 - boss.windup()));
                brackets(g, (int)boss.targetX(), (int)boss.targetY(), radius, boss.windup() > .77 ? IVORY : RED);
            }
            default -> { }
        }
    }

    private static void castBar(Graphics2D g, Game.Enemy e, double charge, String name, Color c) {
        int x = Math.clamp((int)e.x() - 38, 2, WIDTH - 78), y = (int)e.footY() - e.size() - 48;
        rect(g, x, y, 76, 22, EDGE);
        rect(g, x + 1, y + 1, 2, 20, c);
        g.setFont(BODY.deriveFont(12f));
        label(g, name, x + (76 - g.getFontMetrics().stringWidth(name)) / 2, y + 14, 12, c);
        rect(g, x + 5, y + 17, 67, 3, LIGHT);
        rect(g, x + 5, y + 17, (int)(67 * charge), 3, c);
    }

    private static void aimLine(Graphics2D g, int sx, int sy, int tx, int ty, double t, Color c, int gap) {
        int segments = Math.max(1, (int)Math.hypot(tx - sx, ty - sy) / gap);
        for (int i = 0; i < segments; i++) {
            double fraction = (i + (t * 4) % 1) / segments;
            int x = (int)(sx + (tx - sx) * fraction), y = (int)(sy + (ty - sy) * fraction);
            rect(g, x - 2, y - 1, 5, 4, EDGE);
            rect(g, x - 1, y, 3, 2, fraction < t ? IVORY : c);
        }
    }

    private static void brackets(Graphics2D g, int x, int y, int radius, Color c) {
        for (int dx = -1; dx <= 1; dx += 2) for (int dy = -1; dy <= 1; dy += 2) {
            int px = x + radius * dx, py = y + radius * dy;
            int left = px - (dx > 0 ? 5 : 0), top = py - (dy > 0 ? 5 : 0);
            rect(g, left - 1, py - 1, 9, 4, EDGE);
            rect(g, px - 1, top - 1, 4, 9, EDGE);
            rect(g, left, py, 7, 2, c);
            rect(g, px, top, 2, 7, c);
        }
    }

    private static void groundWarning(Graphics2D g, int cx, int radius, int height, double t, Color c) {
        int y = GROUND - height;
        rect(g, cx - radius, y, radius * 2, height, new Color(221, 74, 84, 48 + (int)(t * 54)));
        rect(g, cx - radius, GROUND - 4, 2 * radius, 4, EDGE);
        int fill = (int)(radius * t);
        rect(g, cx - fill, GROUND - 3, fill * 2, 2, c);
        for (int x = cx - radius; x < cx + radius - 5; x += 9) {
            rect(g, x, y - 1, 6, 3, EDGE);
            rect(g, x + 1, y, 4, 1, c);
        }
        for (int dir = -1; dir <= 1; dir += 2) {
            int x = cx + dir * radius;
            rect(g, x - 2, y - 3, 5, height + 3, EDGE);
            rect(g, x - 1, y - 2, 3, height, c);
            int arrow = y - 8 - (int)(4 * Math.sin(t * Math.PI * 4));
            for (int j = 0; j < 3; j++) rect(g, x - 4 + j * 2, arrow + 2 * j, 9 - 4 * j, 2, c);
        }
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
