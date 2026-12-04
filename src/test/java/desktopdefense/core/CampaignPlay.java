package desktopdefense.core;

import desktopdefense.input.Controls;
import static desktopdefense.core.GameConfig.CORE_X;
import static org.junit.jupiter.api.Assertions.*;

final class CampaignPlay {
    static final Controls SHOP = new Controls(false, false, false, false, false, 0, true, false);

    static Game campaign(GameConfig config) {
        return new Game(config, Wave.CAMPAIGN, new java.util.Random(2026));
    }

    static void resupply(Game game) {
        var heal = new Controls(false, false, false, false, false, 0, false, true);
        for (int i = 0; i < 240 && game.heroHealth() < game.heroMax(); i++) game.step(heal);
        while (game.buy(Upgrade.REPAIR)) { /* Repair the core before the next wave. */ }
        game.buy(Upgrade.MAGAZINE);
        game.buy(Upgrade.ARMOR);
        game.buy(Upgrade.VITALITY);
    }

    static void visitShop(Game game) {
        int ticks = 0;
        while (!game.nearCore() && ticks++ < 450) {
            game.step(new Controls(game.x() > CORE_X, game.x() < CORE_X, false, false));
        }
        assertTrue(game.nearCore());
        game.step(SHOP);
        assertEquals(Game.Mode.SHOP, game.mode());
    }

    static void defend(Game game) {
        boolean relocating = true;
        for (int i = 0; i < 14000 && game.mode() == Game.Mode.PLAYING; i++) {
            var front = game.enemies().stream().max(java.util.Comparator.comparingDouble(Game.Enemy::x)).orElse(null);
            double guard = game.hero() == Hero.LUA ? CORE_X - 265 : CORE_X - 55;
            boolean closingOnGunner = front != null && game.hero() == Hero.IAN && front.firingStance();
            if (closingOnGunner) guard = front.x() + front.size() / 2.0 + 22;
            if (front != null && front.finalBoss() != null && game.hero() == Hero.IAN)
                guard = front.x() + front.size() / 2.0 + 21;
            if (front != null && game.hero() == Hero.IAN && front.x() > guard - 10) guard = front.x() + front.size() / 2.0 + 17;
            double offset = game.x() - guard;
            if (Math.abs(offset) > (closingOnGunner ? 6 : 22)) relocating = true;
            if (Math.abs(offset) < 4) relocating = false;
            boolean left = relocating && offset > 0, right = relocating && offset < 0;
            if (!left && !right && front != null && (front.x() - game.x()) * game.facing() < 0) {
                left = front.x() < game.x();
                right = !left;
            }
            boolean inRange = front != null && Math.abs(front.x() - game.x()) <
                    (game.hero() == Hero.LUA ? 310 : front.size() / 2.0 + Game.MELEE_RANGE);
            boolean jump = game.hero() == Hero.LUA && inRange && front.type() == MonsterType.WINGED
                    && front.footY() < GameConfig.GROUND - 28 && game.footY() == GameConfig.GROUND;
            if (front != null && front.finalBoss() != null && front.finalBoss().windup() > .69
                    && game.footY() == GameConfig.GROUND) {
                var pattern = front.finalBoss().warning();
                jump |= pattern == FinalBoss.Attack.LASER || pattern == FinalBoss.Attack.SHOCKWAVE;
            }
            boolean canRest = front == null || Math.abs(front.x() - game.x()) > 150;
            game.step(new Controls(left, right, jump, inRange, false, 0, false, canRest && !inRange));
        }
        assertTrue(game.intermission() || game.mode() == Game.Mode.VICTORY,
                () -> "Wave " + game.waveNumber() + ": " + game.mode() + ", HP " + game.heroHealth() + ", core " + game.coreHealth());
    }
    private CampaignPlay() {}
}
