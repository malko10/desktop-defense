package desktopdefense.core;

/** Hand and tip sockets are measured on the two sprite strips relative to the fighter's feet. */
public enum SwordStroke {
    DOWN(false, 3, 5, 0, 1, 2, 3, 4, 5, 6, 7),
    UP(false, 2, 4, 7, 6, 5, 4, 3, 3, 2, 0),
    ACROSS(true, 3, 6, 0, 1, 2, 3, 4, 5, 6, 7);

    private static final Pose[] OVERHEAD = {
            new Pose(1,-17,4,0), new Pose(-2,-11,-18,-2), new Pose(-8,-26,18,-49), new Pose(-10,-39,19,-61),
            new Pose(17,-16,35,-7), new Pose(7,-10,30,-1), new Pose(7,-10,22,-2), new Pose(0,-9,14,0)
    };
    private static final Pose[] SIDE = {
            new Pose(3,-17,3,-1), new Pose(-3,-13,-16,-2), new Pose(-9,-20,-18,-5), new Pose(-5,-30,-21,-33),
            new Pose(12,-18,34,-17), new Pose(14,-18,30,-19), new Pose(8,-14,29,-7), new Pose(6,-13,20,-2)
    };

    public record Pose(double handX, double handY, double tipX, double tipY) {
        Pose between(Pose next, double t) {
            return new Pose(handX + (next.handX - handX) * t, handY + (next.handY - handY) * t,
                    tipX + (next.tipX - tipX) * t, tipY + (next.tipY - tipY) * t);
        }
    }

    private final boolean side;
    private final int firstContact, lastContact;
    private final int[] frames;

    SwordStroke(boolean side, int firstContact, int lastContact, int... frames) {
        this.side = side;
        this.firstContact = firstContact;
        this.lastContact = lastContact;
        this.frames = frames;
    }

    public SwordStroke next() {
        return switch (this) { case DOWN -> UP; case UP -> ACROSS; case ACROSS -> DOWN; };
    }

    public int frame(double phase) {
        return frames[Math.clamp((int)(phase * frames.length), 0, frames.length - 1)];
    }

    public Pose pose(double phase) { return (side ? SIDE : OVERHEAD)[frame(phase)]; }

    public double contactStart() { return firstContact / (double)frames.length; }
    public double contactEnd() { return (lastContact + 1) / (double)frames.length; }

}
