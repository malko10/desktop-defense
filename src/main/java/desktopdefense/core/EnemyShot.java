package desktopdefense.core;

import java.awt.geom.Rectangle2D;
import static desktopdefense.core.GameConfig.STEP;

/** Aimed once at release. Only the hero, core and world limits consume this projectile. */
public final class EnemyShot {
    public enum Kind { NORMAL, ICE, CODE, WINDOW, MISSILE }
    public final Kind kind;
    private double x, y, life = 1.7;
    private final double angle, vx, vy;
    private int ticks;
    // A dodged bolt keeps travelling toward the core. It can collide again after passing the fighter.
    boolean passingHero;
    final int heroDamage, coreDamage;

    EnemyShot(double x, double y, double angle, int heroDamage, int coreDamage) {
        this(x, y, angle, heroDamage, coreDamage, Kind.NORMAL);
    }

    EnemyShot(double x, double y, double targetX, double targetY, int heroDamage, int coreDamage, Kind kind) {
        this(x, y, Math.atan2(targetY - y, targetX - x), heroDamage, coreDamage, kind);
    }

    private EnemyShot(double x, double y, double angle, int heroDamage, int coreDamage, Kind kind) {
        this.kind = kind;
        if (kind != Kind.NORMAL) life = 2.3;
        this.x = x;
        this.y = y;
        this.heroDamage = heroDamage;
        this.coreDamage = coreDamage;
        this.angle = angle;
        double speed = kind == Kind.MISSILE ? 272 : 208;
        vx = Math.cos(angle) * speed;
        vy = Math.sin(angle) * speed;
    }

    public double x() { return x; }
    public double y() { return y; }
    public double angle() { return angle; }
    public int ticks() { return ticks; }
    public double tailX() { return x - vx * .05; }
    public double tailY() { return y - vy * .05; }

    void advance() {
        ticks++;
        x += vx * STEP;
        y += vy * STEP;
        life -= STEP;
    }

    boolean expired() { return life <= 0; }
    boolean crosses(double left, double top, double width, double height) {
        return new Rectangle2D.Double(left - 3, top - 3, width + 6, height + 6)
                .intersectsLine(x - vx * STEP, y - vy * STEP, x, y);
    }
}
