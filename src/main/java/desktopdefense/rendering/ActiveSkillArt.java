package desktopdefense.rendering;

import desktopdefense.core.ActiveSkill;
import desktopdefense.core.Game;
import desktopdefense.core.LuaUltimate;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

/** Foot-anchored fighter strips and independent, world-anchored projectile and impact strips. */
final class ActiveSkillArt {
    private static final Color CINDER = new Color(0xe85a24), GOLD = new Color(0xffb642), HOT = new Color(0xfff3b2);
    private static final Color ARC = new Color(0x9a80ff), ION = new Color(0x73daff);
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
        blast(g, x, y, LuaUltimate.BLAST_RADIUS, progress);
    }

    static void rocketBlast(Graphics2D g, int x, int y, int radius, double t) {
        if (t >= .78) return;
        double age = t / .78;
        int reach = (int)(radius * (1 - Math.pow(1 - age, 4)));
        g.setColor(new Color(255, 162, 72, (int)(192 * (1 - age))));
        g.drawOval(x - reach, y - reach, 2 * reach, 2 * reach);
        double scale = radius / 105.0;
        int foot = y + (int)(31 * scale);
        EffectStrip.BURST.draw(g, x, foot, 1, Math.min(5, (int)(age * 6)), scale);
    }

    private static void blast(Graphics2D g, int x, int y, int radius, double progress) {
        double t = Math.clamp(progress, 0, 1);
        int r = (int)(radius * (1 - (1 - t) * (1 - t)));
        g.setColor(new Color(255, 186, 85, (int)(205 * (1 - t))));
        g.drawOval(x - r, y - 7, r * 2, 8);
        // Chips fly up and fall back through the dissipating smoke.
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * (i + .5) / 8;
            int dx = (int)(Math.cos(angle) * r * (.68 + .1 * (i % 3)));
            int dy = (int)(Math.sin(angle) * radius * t - 32 * t * t);
            if (dy < 1 || t > .88) continue;
            g.setColor(t < .42 ? GOLD : CINDER);
            g.fillRect(x + dx, y - dy, t < .5 ? 3 : 2, 2);
        }
        EffectStrip.BURST.draw(g, x, y, 1, Math.min(5, (int)(t * 6)), radius / 55.0);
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
                    for (int i = 12; i < Math.min(length, 94); i += 9) {
                        int y = foot - 6 - (i / 9 % 3) * 2;
                        g.setColor(i < 45 ? ARC : new Color(150, 112, 249, 142));
                        g.drawLine(x - dir * (i - 8), y - 2, x - dir * i, y);
                    }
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
                if (age >= ActiveSkill.FIRE_RELEASE) {
                    int flight = age - ActiveSkill.FIRE_RELEASE;
                    for (int i = 0; i < 7; i++) {
                        int drift = (flight * 3 + i * 11) % 49;
                        if (drift > flight * 6) continue;
                        int x = (int)cast.x() - cast.direction() * (8 + drift);
                        int y = (int)cast.y() + (i * 17 % 44) - 21 - drift / 7;
                        g.setColor(drift < 18 ? GOLD : CINDER);
                        g.fillRect(x, y, drift < 27 ? 5 : 2, 2);
                    }
                    EffectStrip.WAVE.draw(g, cast, Math.min(4, (age - ActiveSkill.FIRE_RELEASE) / 10), ActiveSkill.FIRE_WAVE_SCALE);
                }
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
                    if (t < ActiveSkill.BLAST_TICK) {
                        EffectStrip.SHELL.draw(g, cast.x(), cast.y() - 4, cast.direction(), 3, 1);
                        int x = (int)cast.x(), y = (int)cast.y() - 6, light = 2 + t / 2;
                        g.setColor(HOT);
                        g.fillRect(x - light, y - 1, 2 * light + 1, 2);
                        g.fillRect(x - 1, y - light, 2, 2 * light + 1);
                    } else {
                        blast(g, (int)cast.x(), (int)cast.y(), ActiveSkill.BLAST_RADIUS, (t - ActiveSkill.BLAST_TICK) / 25.0);
                    }
                } else {
                    int frame = t < 5 ? 0 : t < 10 ? 1 : t < 15 ? 2 : t < 57 ? 3 + ((t - 15) / 7) % 2 : t < 65 ? 4 : 5;
                    EffectStrip.FIELD.draw(g, cast, frame, ActiveSkill.FIELD_RADIUS / 55.0);
                    if (t >= ActiveSkill.FIELD_START && t < ActiveSkill.FIELD_END + ActiveSkill.FIELD_PERIOD) {
                        int pulse = (t - ActiveSkill.FIELD_START) % ActiveSkill.FIELD_PERIOD;
                        if (pulse < 8) {
                            int radius = ActiveSkill.FIELD_RADIUS * (8 + pulse) / 15;
                            int x = (int)cast.x(), y = (int)cast.y() - 3;
                            g.setColor(new Color(115, 218, 255, 210 - 23 * pulse));
                            g.drawArc(x - radius, y - radius, radius * 2, radius * 2, 14, 62);
                            g.drawArc(x - radius, y - radius, radius * 2, radius * 2, 104, 62);
                            PixelUi.rect(g, x - radius, y, 2, 2, ION);
                            PixelUi.rect(g, x + radius - 2, y, 2, 2, ION);
                        }
                    }
                }
            }
        }
    }

    private ActiveSkillArt() {}
}

