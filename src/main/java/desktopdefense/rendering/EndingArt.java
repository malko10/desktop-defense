package desktopdefense.rendering;

import desktopdefense.core.Game;
import desktopdefense.core.Hero;
import java.awt.Color;
import java.awt.Graphics2D;

import static desktopdefense.core.GameConfig.*;
import static desktopdefense.rendering.PixelUi.*;

/** End poses use the same foot anchors, facing and weapon palettes as combat. */
final class EndingArt {
    static void fighter(Graphics2D scene, Game game) {
        double t = game.endingProgress();
        if (game.downed()) t = Math.min(1, t + (Game.RESPAWN_TICKS - game.respawnTicks()) / 96.0);
        int dir = game.facing();
        int x = (int)Math.round(game.x());
        int foot = (int)Math.round(game.footY() + (GROUND - game.footY()) * ease(t / .30));
        boolean ian = game.hero() == Hero.IAN;
        Graphics2D g = (Graphics2D)scene.create();
        try {
            g.clipRect(0, 0, WIDTH, GROUND + 1);
            if (game.sceneMode() == Game.Mode.VICTORY && !game.downed()) {
                double hop = Math.sin(Math.PI * Math.clamp((t - .23) / .34, 0, 1));
                int y = foot - (int)Math.round(16 * hop);
                var strip = ian ? FighterSprite.DOWN : FighterSprite.RELOAD;
                int frame = t < .12 ? 0 : t < .23 ? 1 : t < .36 ? 2 : ian ? 3 : 2;
                if (t < .23) y += (int)(3 * Math.sin(Math.PI * t / .23));
                if (!ian && frame == 2) FighterSprite.raisedPistol(g, x, y, dir, game.path());
                else strip.draw(g, x, y, dir, frame, game.path());
                if (t > .31 && t < .93) celebration(g, x, foot - 33, (t - .31) / .62);
                return;
            }
            if (game.heroHealth() > 0) {
                // The fighter survives a broken core, lands and lowers their weapon.
                double kneel = ease((t - .1) / .44);
                g.translate(x, foot);
                g.scale(1, 1 - .32 * kneel);
                g.rotate(.13 * dir * kneel);
                (ian ? FighterSprite.DOWN : FighterSprite.SHOT).draw(g, 0, 0, dir, ian ? 7 : 0, game.path());
                return;
            }
            if (t >= 1) return;
            if (t > .78) g.setComposite(java.awt.AlphaComposite.SrcOver.derive((float)((1 - t) / .22)));
            double fall = ease((t - .16) / .42);
            int back = (int)Math.round(10 * ease(t / .45));
            double bounce = Math.sin(Math.PI * Math.clamp((t - .56) / .16, 0, 1));
            if (t > .53 && t < .81) {
                double puff = (t - .53) / .28;
                for (int i = 0; i < 5; i++)
                    rect(g, x - back * dir + (int)((i - 2) * (3 + 8 * puff)),
                            foot - 2 - (int)((4 + i % 2 * 4) * Math.sin(Math.PI * puff)), 3, 2, MUTED);
            }
            g.translate(Math.clamp(x - back * dir, 15 + (int)(dir > 0 ? 32 * fall : 0),
                    WIDTH - 15 - (int)(dir < 0 ? 32 * fall : 0)), foot - (int)(7 * fall + 3 * bounce));
            g.rotate(-dir * (1.46 * fall + .12 * Math.sin(Math.PI * Math.clamp(t / .18, 0, 1))));
            (ian ? FighterSprite.IAN_WALK : FighterSprite.LUA_WALK).draw(g, 0, 0, dir, 0, null);
        } finally { g.dispose(); }
    }

    private static void celebration(Graphics2D g, int x, int y, double t) {
        for (int i = 0; i < 11; i++) {
            double a = -Math.PI * (i + .5) / 11;
            double r = 12 + t * (35 + i % 3 * 8);
            int px = x + (int)(Math.cos(a) * r);
            int py = y + (int)(Math.sin(a) * r + 15 * t * t);
            if (t > .65 && (i + (int)(t * 20)) % 3 == 0) continue;
            Color c = i % 2 == 0 ? GOLD : MINT;
            rect(g, px - 2, py, 5, 1, c);
            rect(g, px, py - 2, 1, 5, c);
        }
    }

    static void shatteredCore(Graphics2D g, double t) {
        rect(g, CORE_X - 34, GROUND - 10, 68, 10, EDGE);
        rect(g, CORE_X - 25, GROUND - 15, 50, 5, MUTED);
        if (t < .16) {
            int x = CORE_X - 21 + (int)(2 * Math.sin(t * 110)), y = GROUND - 70;
            g.drawImage(Sprites.CORE, x, y, 42, 44, null);
            Color crack = t < .08 ? TEXT : EDGE;
            rect(g, x + 21, y + 5, 2, 11, crack);
            rect(g, x + 17, y + 15, 6, 2, crack);
            rect(g, x + 17, y + 16, 2, 9, crack);
            rect(g, x + 19, y + 25, 4, 2, crack);
            rect(g, x + 22, y + 27, 2, 9, crack);
            return;
        }
        t = (t - .16) / .84;
        for (int i = 0; i < 6; i++) {
            int dx = (int)((i - 2.5) * (3 + 11 * ease(t / .7)));
            int dy = (int)(39 * (1 - ease(t / .68)) + (14 + 4 * (i % 3)) * Math.sin(Math.PI * ease(t / .68)));
            rect(g, CORE_X + dx - 3, GROUND - 16 - dy, 7, 5, i % 2 == 0 ? MINT : MUTED);
        }
    }

    private static double ease(double t) {
        t = Math.clamp(t, 0, 1);
        return t * t * (3 - 2 * t);
    }

    private EndingArt() {}
}
