package desktopdefense.rendering;

import desktopdefense.core.ActiveSkill;
import desktopdefense.core.Game;
import desktopdefense.core.LuaUltimate;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Foot-anchored fighter strips and independent, world-anchored projectile and impact strips. */
final class ActiveSkillArt {
    private enum EffectStrip {
        WAVE("ian-fire-wave", 5, 26, 23), SPARK("ian-storm-spark", 2, 26, 51),
        SHELL("lua-flight-blast", 4, 13, 13), COIL("lua-flight-magnet", 4, 13, 13),
        BURST("lua-impact-blast", 6, 64, 104), FIELD("lua-impact-magnet", 6, 64, 104);

        final BufferedImage strip;
        final int width, anchorX, anchorY;

        EffectStrip(String name, int frames, int anchorX, int anchorY) {
            strip = FighterSprite.load(name);
            width = strip.getWidth() / frames;
            this.anchorX = anchorX;
            this.anchorY = anchorY;
        }

        void draw(Graphics2D g, ActiveSkill cast, int frame, double scale) {
            draw(g, cast.x(), cast.y(), cast.direction(), frame, scale);
        }

        void draw(Graphics2D g, double x, double y, int dir, int frame, double scale) {
            int left = (int)Math.round(x - dir * anchorX * scale);
            int top = (int)Math.round(y - anchorY * scale);
            int height = strip.getHeight();
            g.drawImage(strip, left, top, left + dir * (int)Math.round(width * scale), top + (int)Math.round(height * scale),
                    frame * width, 0, (frame + 1) * width, height, null);
        }
    }

    static void airstrike(Graphics2D g, int x, int y, double progress) {
        double t = Math.clamp(progress, 0, 1);
        int r = (int)(LuaUltimate.BLAST_RADIUS * Math.sqrt(t));
        g.setColor(new Color(255, 176, 69, (int)(195 * (1 - t))));
        g.drawOval(x - r, y - 6, r * 2, 9);
        EffectStrip.BURST.draw(g, x, y, 1, Math.min(5, (int)(t * 6)), LuaUltimate.BLAST_RADIUS / 55.0);
    }

    static void fighter(Graphics2D g, Game game, int x, int foot) {
        ActiveSkill cast = game.activeSkill();
        int age = cast.age(), dir = cast.direction();
        switch (cast.path()) {
            case FIRE -> {
                int frame = age < 6 ? 0 : age < 11 ? 1 : age < 16 ? 2 : age < ActiveSkill.FIRE_SWING ? 3 :
                        age < ActiveSkill.FIRE_RELEASE ? 4 : age < 37 ? 5 : 6;
                FighterSprite.FIRE_CAST.draw(g, x, foot, dir, frame, null);
            }
            case STORM -> {
                int frame;
                if (age < ActiveSkill.DASH_START) frame = Math.min(3, (age - 1) / 4);
                else if (age <= ActiveSkill.DASH_END) {
                    int length = (int)Math.abs(x - cast.dashOrigin());
                    for (int offset = 48; offset >= 24; offset -= 24)
                        if (length >= offset) FighterSprite.STORM_TRAIL.draw(g, x - dir * offset, foot, dir, 0, null);
                    frame = age < 24 ? 4 : 5;
                } else frame = age < 35 ? 6 : age < 43 ? 7 : 8;
                FighterSprite.STORM_CAST.draw(g, x, foot, dir, frame, null);
            }
            case LASER, ROCKET -> {
                var strip = cast.explosiveGrenade() ? FighterSprite.THROW_BLAST : FighterSprite.THROW_MAGNET;
                strip.draw(g, x, foot, dir, Math.clamp((age - 1) / 4, 0, 7), null);
            }
        }
    }

    static void effect(Graphics2D g, ActiveSkill cast) {
        if (cast.path() == null) return;
        int age = cast.age();
        switch (cast.path()) {
            case FIRE -> {
                if (age >= ActiveSkill.FIRE_RELEASE)
                    EffectStrip.WAVE.draw(g, cast, Math.min(4, (age - ActiveSkill.FIRE_RELEASE) / 10), ActiveSkill.FIRE_WAVE_SCALE);
            }
            case STORM -> {
                if (age >= 34 && age < 45) EffectStrip.SPARK.draw(g, cast, age < 40 ? 0 : 1, 1);
            }
            case LASER, ROCKET -> {
                if (age < ActiveSkill.THROW) return;
                boolean explosive = cast.explosiveGrenade();
                int t = cast.impactAge();
                if (t < 0) {
                    (explosive ? EffectStrip.SHELL : EffectStrip.COIL).draw(g, cast, ((age - ActiveSkill.THROW) / 3) % 4, 1);
                } else if (explosive) {
                    EffectStrip.BURST.draw(g, cast, Math.min(5, t / 5), ActiveSkill.BLAST_RADIUS / 55.0);
                } else {
                    int frame = t < 5 ? 0 : t < 10 ? 1 : t < 15 ? 2 : t < 57 ? 3 + ((t - 15) / 7) % 2 : t < 65 ? 4 : 5;
                    EffectStrip.FIELD.draw(g, cast, frame, ActiveSkill.FIELD_RADIUS / 55.0);
                }
            }
        }
    }

    private ActiveSkillArt() {}
}

