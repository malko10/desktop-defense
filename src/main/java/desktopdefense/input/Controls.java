package desktopdefense.input;

/** Held controls and one-shot events sampled for a single simulation step. */
public record Controls(boolean left, boolean right, boolean jump, boolean attack,
                       boolean toggleRun, int dashDirection, boolean shop, boolean heal, boolean skill, boolean ultimate) {
    public Controls(boolean left, boolean right, boolean jump, boolean attack, boolean toggleRun,
                    int dashDirection, boolean shop, boolean heal, boolean skill) {
        this(left, right, jump, attack, toggleRun, dashDirection, shop, heal, skill, false);
    }
    public Controls(boolean left, boolean right, boolean jump, boolean attack,
                    boolean toggleRun, int dashDirection, boolean shop, boolean heal) {
        this(left, right, jump, attack, toggleRun, dashDirection, shop, heal, false);
    }
    public Controls(boolean left, boolean right, boolean jump, boolean attack, boolean toggleRun, int dashDirection) {
        this(left, right, jump, attack, toggleRun, dashDirection, false, false);
    }

    public Controls(boolean left, boolean right, boolean jump, boolean attack) {
        this(left, right, jump, attack, false, 0);
    }

    public static final Controls NONE = new Controls(false, false, false, false);
}
