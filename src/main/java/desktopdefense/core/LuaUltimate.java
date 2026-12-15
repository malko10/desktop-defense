package desktopdefense.core;

import desktopdefense.audio.SoundCue;

import static desktopdefense.core.GameConfig.GROUND;
import static desktopdefense.core.GameConfig.WIDTH;

/** The radio call belongs to Lua. Once dispatched, the aircraft has its own flight clock. */
public final class LuaUltimate {
    public static final int WINDUP = 18, BEAM_TICKS = 120, PULSE_TICKS = 6;
    public static final int BEAM_HALF_HEIGHT = 20, MUZZLE_OFFSET = 47, MUZZLE_HEIGHT = 26;
    public static final int DROPS = 10, FALL_TICKS = 32, BLAST_RADIUS = 84;
    private static final int FIRST_DROP = 12, DROP_INTERVAL = 18;
    private SkillPath path;
    private int age, direction;

    public SkillPath path() { return path; }
    public int age() { return age; }
    public int direction() { return direction; }
    public boolean posing() { return path == SkillPath.LASER || (path == SkillPath.ROCKET && age < WINDUP); }
    public boolean airborne() { return path == SkillPath.ROCKET && age >= WINDUP; }

    void start(Game game) {
        path = game.path();
        direction = game.facing();
        age = 0;
        game.sound(path == SkillPath.LASER ? SoundCue.LASER_CHARGE : SoundCue.RADIO);
    }

    public double muzzleX(Game game) { return game.x() + direction * MUZZLE_OFFSET; }
    public double muzzleY(Game game) { return game.footY() - MUZZLE_HEIGHT; }
    private static int planeX(int flightTick) { return WIDTH + 36 - 6 * flightTick; }
    private static int planeY(int flightTick) { return GROUND - 196 + (int)Math.round(3 * Math.sin(flightTick * .06)); }
    public int planeX() { return planeX(age - WINDUP); }
    public int planeY() { return planeY(age - WINDUP); }
    private static int releaseTick(int drop) { return FIRST_DROP + drop * DROP_INTERVAL; }
    public int bombAge(int drop) { return age - WINDUP - releaseTick(drop); }
    private static double bombX(int drop, int ticksSinceRelease) { return planeX(releaseTick(drop)) - .75 * ticksSinceRelease; }
    public double bombX(int drop) { return bombX(drop, bombAge(drop)); }
    public double bombImpactX(int drop) { return bombX(drop, FALL_TICKS); }
    public double bombY(int drop) {
        int start = planeY(releaseTick(drop)) + 12;
        double t = bombAge(drop) / (double)FALL_TICKS;
        return start + (GROUND - start) * t * t;
    }

    void step(Game game) {
        if (path == null) return;
        age++;
        if (path == SkillPath.LASER) {
            int firing = age - WINDUP;
            if (firing >= BEAM_TICKS) dismiss();
            else if (firing >= 0 && firing % PULSE_TICKS == 0) {
                if (firing % (2 * PULSE_TICKS) == 0) game.sound(SoundCue.BEAM);
                pulse(game);
            }
            return;
        }
        if (age == WINDUP) game.sound(SoundCue.FLYBY);
        for (int drop = 0; drop < DROPS; drop++) {
            if (bombAge(drop) == FALL_TICKS) impact(game, bombImpactX(drop));
        }
        if (bombAge(DROPS - 1) > FALL_TICKS && planeX() < -50) dismiss();
    }

    private void pulse(Game game) {
        double start = muzzleX(game), end = direction > 0 ? WIDTH : 0, y = muzzleY(game);
        if ((end - start) * direction <= 0) return;
        for (var foe : game.enemies()) {
            double half = foe.size() / 2.0;
            if (foe.health() > 0 && foe.x() + half >= Math.min(start, end) && foe.x() - half <= Math.max(start, end)
                    && foe.footY() >= y - BEAM_HALF_HEIGHT && foe.footY() - foe.size() <= y + BEAM_HALF_HEIGHT)
                game.hit(foe, game.shotDamage(), 0);
        }
    }

    private void impact(Game game, double x) {
        game.sound(SoundCue.BOMB_IMPACT);
        game.show(new Game.Effect(Game.EffectType.AIRSTRIKE, x, GROUND, game.effectTime()));
        for (var foe : game.enemies()) {
            double dx = Math.max(0, Math.abs(foe.x() - x) - foe.size() / 2.0);
            double dy = GROUND - foe.footY();
            if (foe.health() > 0 && dx * dx + dy * dy <= BLAST_RADIUS * BLAST_RADIUS)
                game.hit(foe, game.shotDamage() * 7, 0);
        }
    }

    void interrupt() { if (posing()) dismiss(); }
    void dismiss() { path = null; age = 0; }
}
