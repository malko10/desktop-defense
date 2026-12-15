package desktopdefense.core;

import desktopdefense.audio.SoundCue;
import java.util.HashSet;
import java.util.Set;

import static desktopdefense.core.GameConfig.*;

/** Released projectiles keep their own position after the fighter recovers. */
public final class ActiveSkill {
    public static final int UNLOCK_RANK = 2;
    public static final int COOLDOWN = 8 * 60;
    public static final int FIRE_SWING = 23, FIRE_RELEASE = 29;
    public static final double FIRE_WAVE_SCALE = 1.65;
    public static final int DASH_START = 17, DASH_END = 28, FINISH_SLASH = 29;
    public static final int THROW = 17, BLAST_RADIUS = 78, FIELD_RADIUS = 68;
    public static final int BLAST_TICK = 8, FIELD_START = 12, FIELD_PERIOD = 14, FIELD_END = 54;

    private SkillPath path;
    private int age, direction, cooldown, landed = -1;
    private double x, y, vy, dashOrigin;
    private boolean poseInterrupted;
    private final Set<Game.Enemy> struck = new HashSet<>();

    public SkillPath path() { return path; }
    public int age() { return age; }
    public int direction() { return direction; }
    public int cooldown() { return cooldown; }
    public double x() { return x; }
    public double y() { return y; }
    public double dashOrigin() { return dashOrigin; }
    public int impactAge() { return landed < 0 ? -1 : age - landed; }
    public boolean explosiveGrenade() { return path == SkillPath.ROCKET; }
    boolean rushing() { return path == SkillPath.STORM && age >= DASH_START && age <= DASH_END; }

    public boolean posing() {
        if (path == null || poseInterrupted) return false;
        return age < switch (path) {
            case FIRE -> 43;
            case STORM -> 48;
            case LASER, ROCKET -> 33;
        };
    }

    boolean start(Game game) {
        if (!game.activeSkillUnlocked() || cooldown > 0) return false;
        path = game.path();
        age = 0;
        landed = -1;
        direction = game.facing();
        dashOrigin = game.x();
        poseInterrupted = false;
        cooldown = COOLDOWN;
        struck.clear();
        game.sound(switch (path) {
            case FIRE -> SoundCue.EMBER_CHARGE;
            case STORM -> SoundCue.STORM_CHARGE;
            case LASER, ROCKET -> SoundCue.GRENADE_PIN;
        });
        return true;
    }

    void reset() {
        path = null;
        cooldown = 0;
        struck.clear();
    }

    void interrupt() {
        if (!posing()) return;
        poseInterrupted = true;
        if (path == SkillPath.STORM || age < (path == SkillPath.FIRE ? FIRE_RELEASE : THROW)) path = null;
    }

    void step(Game game) {
        if (cooldown > 0) cooldown--;
        if (path == null) return;
        age++;
        switch (path) {
            case FIRE -> flame(game);
            case STORM -> storm(game);
            case LASER, ROCKET -> grenade(game);
        }
    }

    private void flame(Game game) {
        if (age == FIRE_SWING) {
            cut(game, game.x(), game.x() + direction * 54, game.footY() - 29, 29, game.bladeDamage() * 2);
            struck.clear(); // The released crescent can also strike enemies caught by the sword.
        }
        if (age < FIRE_RELEASE) return;
        if (age == FIRE_RELEASE) {
            game.sound(SoundCue.FLAME_WAVE);
            x = game.x() + direction * 34;
            y = game.footY() - 32;
        }
        double from = x;
        x += direction * 6;
        cut(game, from - direction * 8 * FIRE_WAVE_SCALE, x + direction * 14 * FIRE_WAVE_SCALE,
                y, 18 * FIRE_WAVE_SCALE, game.bladeDamage() * 2);
        if (age >= FIRE_RELEASE + 48 || x < -26 * FIRE_WAVE_SCALE || x > WIDTH + 26 * FIRE_WAVE_SCALE) {
            // Near an edge the projectile leaves the field before the recovery pose is over.
            if (!posing()) path = null;
        }
    }

    private void storm(Game game) {
        if (age >= DASH_START && age <= DASH_END) {
            double from = game.x();
            if (age == DASH_START) {
                dashOrigin = from;
                game.sound(SoundCue.STORM_DASH);
            }
            game.advanceStormDash(direction);
            cut(game, from - direction * 10, game.x() + direction * 10, game.footY() - 22, 22, game.bladeDamage() * 2);
        } else if (age == FINISH_SLASH) {
            struck.clear();
            cut(game, game.x(), game.x() + direction * 46, game.footY() - 22, 26, game.bladeDamage() * 2);
            x = game.x() + direction * 32;
            y = game.footY();
        }
        if (!posing()) path = null;
    }

    private void cut(Game game, double from, double to, double centerY, double halfHeight, int damage) {
        double left = Math.min(from, to), right = Math.max(from, to);
        for (var enemy : game.enemies()) {
            double half = enemy.size() / 2.0;
            if (enemy.health() > 0 && enemy.x() + half >= left && enemy.x() - half <= right
                    && enemy.footY() >= centerY - halfHeight && enemy.footY() - enemy.size() <= centerY + halfHeight
                    && struck.add(enemy)) game.hit(enemy, damage, 0);
        }
    }

    private void grenade(Game game) {
        if (age < THROW) return;
        if (age == THROW) {
            x = game.x() + direction * 17;
            y = game.footY() - 28;
            vy = -4.8;
            return;
        }
        if (landed < 0) {
            x = Math.clamp(x + direction * 5, 6, WIDTH - 6);
            vy += .25;
            y += vy;
            if (y >= GROUND - 2) {
                y = GROUND;
                landed = age;
            }
            return;
        }
        int t = impactAge();
        if (explosiveGrenade()) {
            if (t == BLAST_TICK) pulse(game, BLAST_RADIUS, game.shotDamage() * 5);
            if (t >= 34) path = null;
        } else {
            if (t >= FIELD_START && t <= FIELD_END && (t - FIELD_START) % FIELD_PERIOD == 0)
                pulse(game, FIELD_RADIUS, game.shotDamage() * 2);
            if (t >= 72) path = null;
        }
    }

    private void pulse(Game game, int radius, int damage) {
        game.sound(explosiveGrenade() ? SoundCue.BLAST : SoundCue.MAGNET_PULSE);
        for (var enemy : game.enemies()) {
            double dx = Math.max(0, Math.abs(enemy.x() - x) - enemy.size() / 2.0);
            double dy = Math.max(0, y - enemy.footY());
            if (enemy.health() > 0 && dx * dx + dy * dy <= radius * radius) {
                game.hit(enemy, damage, 0);
                if (!explosiveGrenade()) enemy.stun = Math.max(enemy.stun, .18);
            }
        }
    }
}

