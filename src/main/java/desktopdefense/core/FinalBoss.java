package desktopdefense.core;

import desktopdefense.platform.OperatingSystem;
import static desktopdefense.core.FinalBoss.Attack.*;

/** Fixed-tick attack director for the final encounter. Each warning locks its visible aim. */
public final class FinalBoss {
    public enum Attack { LASER, POPUPS, SHOCKWAVE, ICE, FREEZE, CODE, TERMINAL, WINDOW, MISSILE, ZOOM }

    public enum Kind {
        WINDOWS("청람 프리즘", new Attack[]{LASER}, new Attack[]{POPUPS, LASER}, new Attack[]{LASER, LASER, SHOCKWAVE, POPUPS}),
        LINUX("극지의 파수꾼", new Attack[]{ICE}, new Attack[]{FREEZE, CODE}, new Attack[]{TERMINAL, ICE, FREEZE, CODE}),
        MAC("쌍면 항해사", new Attack[]{WINDOW}, new Attack[]{MISSILE, WINDOW}, new Attack[]{ZOOM, MISSILE, WINDOW}),
        GENERIC("경계의 수호자", new Attack[]{WINDOW}, new Attack[]{LASER, WINDOW}, new Attack[]{ZOOM, LASER});

        public final String title;
        private final Attack[][] patterns;
        Kind(String title, Attack[]... patterns) { this.title = title; this.patterns = patterns; }

        public static Kind forSystem(OperatingSystem os) {
            return switch (os) {
                case WINDOWS -> WINDOWS;
                case LINUX -> LINUX;
                case MACOS -> MAC;
                case UNKNOWN -> GENERIC;
            };
        }
    }

    public static final int WARNING_TICKS = 46, SHOCK_RADIUS = 130, ZOOM_RADIUS = 53, FROST_RADIUS = 68;
    public final Kind kind;
    private int phase = 1, index, cooldown = 18, warningTicks, armorTicks;
    private Attack warning;
    private double originX, originY, targetX, targetY, frostX, terminalX;
    private int frostTicks, terminalTicks;

    FinalBoss(Kind kind) { this.kind = kind; }

    Attack step(int health, int maximum, double x, double y, double aimX, double aimY, boolean inRange) {
        if (armorTicks > 0) armorTicks--;
        if (frostTicks > 0) frostTicks--;
        if (terminalTicks > 0) terminalTicks--;
        int next = health * 3L > maximum * 2L ? 1 : health * 3L > maximum ? 2 : 3;
        if (phase != next) {
            phase = next;
            index = 0;
            warning = null;
            cooldown = 12;
            if (kind == Kind.WINDOWS && phase == 3) armorTicks = 120;
        }
        if (warning != null) {
            if (--warningTicks > 0) return null;
            Attack released = warning;
            warning = null;
            cooldown = phase == 1 ? 67 : phase == 2 ? 52 : 34;
            if (kind == Kind.WINDOWS && phase == 3 && released == LASER && index % 4 == 1) cooldown = 10;
            if (released == FREEZE) { frostX = targetX; frostTicks = 174; }
            if (released == TERMINAL) { terminalX = x; terminalTicks = 228; }
            return released;
        }
        if (!inRange || --cooldown > 0) return null;
        Attack[] cycle = kind.patterns[phase - 1];
        warning = cycle[index++ % cycle.length];
        warningTicks = WARNING_TICKS;
        originX = x;
        originY = y;
        targetX = aimX;
        targetY = aimY;
        return null;
    }

    public int phase() { return phase; }
    public Attack warning() { return warning; }
    public double windup() { return 1.0 - (double)warningTicks / WARNING_TICKS; }
    public double originX() { return originX; }
    public double originY() { return originY; }
    public double targetX() { return targetX; }
    public double targetY() { return targetY; }
    public double spread(Attack attack) {
        return switch (attack) {
            case CODE, MISSILE -> phase >= 2 ? .21 : 0;
            case ICE, WINDOW -> phase == 3 ? .16 : 0;
            default -> 0;
        };
    }
    public java.awt.geom.Point2D.Double aim(double angle) {
        double dx = targetX - originX, dy = targetY - originY;
        return new java.awt.geom.Point2D.Double(originX + dx * Math.cos(angle) - dy * Math.sin(angle),
                originY + dx * Math.sin(angle) + dy * Math.cos(angle));
    }
    public boolean armored() { return armorTicks > 0; }
    public boolean frostActive() { return frostTicks > 0; }
    public double frostX() { return frostX; }
    public boolean terminalActive() { return terminalTicks > 0; }
    public double terminalX() { return terminalX; }
    boolean terminalFires() { return terminalTicks > 0 && terminalTicks % 52 == 0; }
}
