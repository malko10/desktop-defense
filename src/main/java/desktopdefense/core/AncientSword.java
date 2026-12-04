package desktopdefense.core;

/** Ian's ultimate uses combat ticks for both the weapon and its independent cooldown. */
public final class AncientSword {
    public static final int FIRE_DURATION = 8 * 60;
    public static final int PLANT_TICKS = 42, IMPACT_TICK = 18, BLADE_LENGTH = 112;
    public static final int DRAW_TICKS = 14, DISSOLVE_TICKS = 24;
    private int fireTicks, plantTicks, direction;
    private double groundX;

    public int fireTicks() { return fireTicks; }
    public double fireForm() {
        double t = Math.min(1, Math.min((FIRE_DURATION - fireTicks) / (double)DRAW_TICKS,
                fireTicks / (double)DISSOLVE_TICKS));
        return t * t * (3 - 2 * t);
    }
    public boolean planting() { return plantTicks > 0; }
    public int plantAge() { return PLANT_TICKS - plantTicks; }
    public int direction() { return direction; }
    public double groundX() { return groundX; }

    void start(Game game) {
        if (game.path() == SkillPath.FIRE) fireTicks = FIRE_DURATION;
        else {
            direction = game.facing();
            groundX = Math.clamp(game.x() + direction * 18, 0, GameConfig.WIDTH);
            plantTicks = PLANT_TICKS;
        }
    }

    void step(Game game) {
        if (fireTicks > 0) fireTicks--;
        if (plantTicks == 0) return;
        plantTicks--;
        if (plantAge() != IMPACT_TICK) return;
        game.show(new Game.Effect(Game.EffectType.STORM_IMPACT, groundX, GameConfig.GROUND, game.effectTime()));
        for (var enemy : game.enemies()) {
            if (enemy.health() <= 0) continue;
            game.show(new Game.Effect(Game.EffectType.THUNDER_PILLAR, enemy.x(), enemy.footY(), game.effectTime()));
            game.hit(enemy, 8 * game.bladeDamage(), 0);
        }
    }

    SwordStroke.Pose enlarge(SwordStroke.Pose p) {
        double dx = p.tipX() - p.handX(), dy = p.tipY() - p.handY();
        double scale = 1 + (BLADE_LENGTH / Math.hypot(dx, dy) - 1) * fireForm();
        return new SwordStroke.Pose(p.handX(), p.handY(), p.handX() + dx * scale, p.handY() + dy * scale);
    }

    void cancelPlant() { plantTicks = 0; }
    void dismiss() { fireTicks = plantTicks = 0; }
}
