package desktopdefense.core;

/** The folder alternates opening to release files and slamming the ground. Clock uses combat time. */
final class FolderBoss {
    enum Action { NONE, SUMMON, SHOCK }
    private double untilAction = 2.2;
    private Action next = Action.SUMMON;
    private boolean followup;

    boolean windingUp() { return next == Action.SHOCK && untilAction < .85; }

    Action step(boolean enraged) {
        untilAction -= GameConfig.STEP;
        if (untilAction > 0) return Action.NONE;
        Action triggered = next;
        if (triggered == Action.SHOCK && enraged && !followup) {
            followup = true;
            untilAction = .95;
            return triggered;
        }
        followup = false;
        next = next == Action.SHOCK ? Action.SUMMON : Action.SHOCK;
        untilAction = next == Action.SHOCK ? 2.6 : 3.8;
        return triggered;
    }
}
