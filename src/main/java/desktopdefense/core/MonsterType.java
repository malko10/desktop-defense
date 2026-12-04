package desktopdefense.core;

/** Size, health and movement relative to a normal monster, followed by its Coin bounty. */
public enum MonsterType {
    NORMAL(1.0, 1.0, 1.0, 10),
    FAST(0.75, 0.62, 1.55, 15),
    TANK(1.35, 1.8, 0.70, 25),
    RANGED(1.0, .85, .9, 10),
    WINGED(.8, .68, 1.35, 15),
    FOLDER(2.24, 15.0, 0.48, 150),
    MINI(0.64, 0.42, 1.25, 5),
    FINAL_BOSS(2.60, 16.25, .68, 295),
    POPUP(.62, .45, 1.18, 0);

    final double size, health, speed;
    public final int bounty;
    MonsterType(double size, double health, double speed, int bounty) {
        this.bounty = bounty;
        this.size = size;
        this.health = health;
        this.speed = speed;
    }

}
