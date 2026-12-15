package desktopdefense.rendering;

import desktopdefense.core.Game;
import desktopdefense.core.GameConfig;
import desktopdefense.core.LuaUltimate;
import desktopdefense.core.SkillPath;
import java.awt.Color;
import java.awt.Graphics2D;

final class LuaUltimateArt {
    private static final Color ICE = new Color(0xe2ffff), CYAN = new Color(0x50f6ff),
            BLUE = new Color(0x268bd1), GLOW = new Color(59, 198, 255, 85);
    private static final Color BEAM_EDGE = new Color(38, 139, 209, 142), BEAM_BODY = new Color(80, 246, 255, 165);
    private static final Color MARK = new Color(252, 192, 105, 210), SHADOW = new Color(40, 32, 46, 170);

    static void fighter(Graphics2D scene, Game game, int x, int foot) {
        var cast = game.luaUltimate();
        var g = (Graphics2D)scene.create();
        try {
            g.translate(x, foot);
            g.scale(cast.direction(), 1);
            if (cast.path() == SkillPath.ROCKET) {
                FighterSprite.LUA_WALK.draw(g, 0, 0, 1, 0, null);
                int lift = Math.min(5, cast.age());
                int y = -22 - lift;
                PixelUi.rect(g, 2, y + 3, 7, 6, PixelUi.EDGE);
                PixelUi.rect(g, 3, y + 3, 5, 4, new Color(0xa1a0b9));
                PixelUi.rect(g, 7, y - 4, 5, 9, PixelUi.EDGE);
                PixelUi.rect(g, 9, y - 7, 2, 4, PixelUi.EDGE);
                PixelUi.rect(g, 8, y - 2, 3, 2, CYAN);
                if (cast.age() >= 5) {
                    g.setColor(CYAN);
                    int radius = 4 + (cast.age() - 5) % 7;
                    g.drawArc(9 - radius, y - 6 - radius, radius * 2, radius * 2, 5, 70);
                }
                return;
            }
            FighterSprite.SHOT.draw(g, 0, 0, 1, 2, null);
            int age = cast.age(), muzzle = LuaUltimate.MUZZLE_OFFSET, cy = -LuaUltimate.MUZZLE_HEIGHT;
            int lift = Math.max(0, 6 - age);
            g.rotate(lift * .06, 3, -22);
            g.drawImage(Sprites.HEAVY_LASER, muzzle - 59, cy - 8, 59, 17, null);
            // The exposed coils light toward the muzzle as the charge builds.
            int cells = Math.min(5, 1 + age * 5 / LuaUltimate.WINDUP);
            for (int i = 0; i < cells; i++)
                PixelUi.rect(g, muzzle - 24 + i * 4, cy + 3, 2, 3, i == cells - 1 ? ICE : CYAN);
            if (age < LuaUltimate.WINDUP) {
                double t = age / (double)LuaUltimate.WINDUP;
                int radius = (int)(18 - t * 11);
                g.setColor(BLUE);
                g.drawOval(muzzle - radius, cy - radius, radius * 2, radius * 2);
                for (int i = 0; i < 6; i++) {
                    double theta = i * Math.PI / 3 + t * 2;
                    int sx = (int)(radius * Math.cos(theta)), sy = (int)(radius * Math.sin(theta));
                    PixelUi.rect(g, muzzle + sx, cy + sy, 3, 2, CYAN);
                }
                int core = 1 + (int)(4 * t);
                PixelUi.rect(g, muzzle - core, cy - core, core * 2, core * 2, ICE);
            }
        } finally { g.dispose(); }
    }

    static void field(Graphics2D scene, Game game) {
        var cast = game.luaUltimate();
        if (cast.path() == SkillPath.LASER && cast.age() >= LuaUltimate.WINDUP) {
            beam(scene, game, cast);
        } else if (cast.airborne()) {
            flight(scene, cast);
        }
    }

    private static void beam(Graphics2D scene, Game game, LuaUltimate cast) {
        int x = (int)Math.round(cast.muzzleX(game)), y = (int)Math.round(cast.muzzleY(game));
        int dir = cast.direction(), width = dir < 0 ? x : GameConfig.WIDTH - x;
        if (width <= 0) return;
        int age = cast.age() - LuaUltimate.WINDUP;
        var g = (Graphics2D)scene.create();
        try {
            g.translate(x, y);
            g.scale(dir, 1);
            g.clipRect(-9, -32, width + 9, 64);
            int h = LuaUltimate.BEAM_HALF_HEIGHT;
            g.setColor(GLOW);
            g.fillRect(3, -h - 3, width, 2 * h + 6);
            g.setColor(BEAM_EDGE);
            g.fillPolygon(new int[]{0,14,width,width,14}, new int[]{0,-h,-h,h,h}, 5);
            g.setColor(BEAM_BODY);
            g.fillPolygon(new int[]{0,16,width,width,16}, new int[]{0,-h+4,-h+4,h-4,h-4}, 5);
            int remaining = LuaUltimate.BEAM_TICKS - age;
            int core = Math.min(remaining, 4 + Math.max(0, 3 - age / 2));
            PixelUi.rect(g, 4, -core, width, 2 * core, ICE);
            // Short stepped ribbons move outwards from the muzzle along both edges of the beam.
            for (int start = age * 5 % 98 - 98; start < width; start += 98) {
                for (int j = 0; j < 6; j++) {
                    int at = start + j * 6;
                    if (at < 10) continue;
                    int offset = 9 + Math.abs(j - 3) * 2;
                    PixelUi.rect(g, at, -offset, 7, 2, ICE);
                    PixelUi.rect(g, at + 16, offset, 7, 2, BLUE);
                }
            }
            for (int i = (age * 8 % 67) - 62; i < width; i += 67) {
                if (i < 15) continue;
                PixelUi.rect(g, i, -h + 1, 25, 2, CYAN);
                PixelUi.rect(g, i + 9, core + 2, 36, 2, ICE);
                PixelUi.rect(g, i + 23, h + 3, 12, 2, BLUE);
            }
            int pulse = age % LuaUltimate.PULSE_TICKS;
            int flare = 16 - pulse;
            g.setColor(CYAN);
            g.fillPolygon(new int[]{-5,0,6,10,21,10,5,0}, new int[]{0,-4,-flare,-5,0,6,flare,4}, 8);
            PixelUi.rect(g, -2, -2, 16, 5, ICE);
            int ring = 7 + 3 * pulse;
            g.setColor(ICE);
            g.drawArc(ring, -h + pulse, 5 + pulse, 2 * (h - pulse), -72, 144);
        } finally { g.dispose(); }
    }

    private static void flight(Graphics2D g, LuaUltimate cast) {
        int x = cast.planeX(), y = cast.planeY();
        int prop = 5 + cast.age() % 4 * 3;
        for (int i = 0; i < 3; i++) {
            int drift = (cast.age() + 7 * i) % 22;
            PixelUi.rect(g, x + 35 + drift, y + i - drift / 6, 6, 2, new Color(167, 182, 178, 130 - 4 * drift));
        }
        g.drawImage(Sprites.SUPPORT_PLANE, x - 41, y - 18, 84, 32, null);
        PixelUi.rect(g, x - 41, y + 3 - prop, 2, prop * 2, new Color(0xb1cbbe));
        PixelUi.rect(g, x - 43, y + 1, 6, 4, PixelUi.GOLD);
        for (int i = 0; i < LuaUltimate.DROPS; i++) {
            int age = cast.bombAge(i);
            if (age < 0 || age >= LuaUltimate.FALL_TICKS) continue;
            int bx = (int)cast.bombX(i), by = (int)cast.bombY(i);
            int groundX = (int)Math.round(cast.bombImpactX(i));
            int gap = 4 + (LuaUltimate.FALL_TICKS - age) / 2;
            int groundY = GameConfig.GROUND - 2;
            PixelUi.rect(g, groundX - gap - 5, groundY - 2, 6, 3, SHADOW);
            PixelUi.rect(g, groundX + gap - 1, groundY - 2, 6, 3, SHADOW);
            PixelUi.rect(g, groundX - gap - 4, groundY - 1, 4, 1, MARK);
            PixelUi.rect(g, groundX + gap, groundY - 1, 4, 1, MARK);
            g.setColor(MARK);
            g.drawLine(groundX - 3, groundY - 6, groundX, groundY - 3);
            g.drawLine(groundX, groundY - 3, groundX + 3, groundY - 6);
            int streak = 3 + age / 3;
            PixelUi.rect(g, bx + 2, by - 8 - streak, 2, streak, new Color(221, 216, 159, 155));
            var bomb = (Graphics2D)g.create();
            try {
                bomb.translate(bx, by);
                bomb.rotate(.65 * (1 - age / (double)LuaUltimate.FALL_TICKS));
                bomb.drawImage(Sprites.SUPPORT_BOMB, -7, -8, 14, 16, null);
            } finally { bomb.dispose(); }
        }
    }

    private LuaUltimateArt() {}
}
