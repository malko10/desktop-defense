package desktopdefense.core;

public enum Hero {
    IAN("이안", Upgrade.BLADE), LUA("루아", Upgrade.SHOT);

    public final String nameKo;
    public final Upgrade weapon;

    Hero(String nameKo, Upgrade weapon) {
        this.nameKo = nameKo;
        this.weapon = weapon;
    }

    public boolean uses(Upgrade upgrade) {
        if (upgrade == Upgrade.SPEED) return false; // Existing purchases still apply to saved characters.
        if (upgrade == Upgrade.MAGAZINE) return this == LUA;
        return upgrade == weapon || (upgrade != Upgrade.BLADE && upgrade != Upgrade.SHOT);
    }
}
