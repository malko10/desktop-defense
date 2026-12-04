package desktopdefense.core;

import desktopdefense.input.Controls;
import desktopdefense.save.SaveData.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.util.List;
import static desktopdefense.core.MonsterType.*;
import static desktopdefense.core.Game.Mode.*;
import static org.junit.jupiter.api.Assertions.*;

class CampaignTest {
    private static final Controls FIGHT = new Controls(false, false, false, true);

    @Test void intermissionAllowsMovementAndStartsWaveAtEightSecondsEvenWithTheShopOpen() {
        var game = new Game(GameConfig.load());
        game.activate();
        for (int i = 0; i < 2400 && game.mode() == PLAYING; i++) game.step(FIGHT);
        assertEquals(WAVE_CLEAR, game.mode());
        int earned = game.coins();
        double battleEnd = game.time();
        game.step(CampaignPlay.SHOP);
        assertEquals(WAVE_CLEAR, game.mode());
        assertFalse(game.buy(Upgrade.JUMP));
        for (int i = 0; i < 60; i++) game.step(FIGHT);
        assertEquals(WAVE_CLEAR, game.mode());
        game.pause();
        for (int i = 0; i < 180; i++) game.step(FIGHT);
        assertEquals(PAUSED, game.mode());
        game.activate();
        assertEquals(WAVE_CLEAR, game.mode());
        CampaignPlay.visitShop(game);
        while (game.clearProgress() < 479 / 480.0) game.step(Controls.NONE);
        assertEquals(SHOP, game.mode());
        assertEquals(1, game.secondsToWave());
        game.step(Controls.NONE);
        assertEquals(SHOP, game.mode());
        assertFalse(game.intermission());
        assertEquals(2, game.waveNumber());
        assertEquals(earned, game.coins());
        assertEquals(battleEnd, game.time());
        game.step(Controls.NONE);
        assertFalse(game.enemies().isEmpty());
        assertTrue(game.buy(Upgrade.JUMP));
        game.step(CampaignPlay.SHOP);
        assertEquals(PLAYING, game.mode());
    }

    @Test void boosterHasAFullSecondArcNearTheFirstApexAndRearmsOnLanding() {
        var game = new Game(GameConfig.load());
        game.activate();
        finishWave(game);
        assertTrue(game.buy(Upgrade.JUMP));
        game.activate();
        var jump = new Controls(false, false, true, false);
        for (int landing = 0; landing < 2; landing++) {
            game.step(jump);
            for (int i = 0; i < 21; i++) game.step(Controls.NONE);
            double takeoff = game.footY();
            game.step(jump);
            for (int i = 0; i < 21; i++) game.step(Controls.NONE);
            double secondApex = game.footY();
            assertTrue(takeoff - secondApex > 65, () -> "Second jump rose " + (takeoff - secondApex));
            game.step(Controls.NONE);
            game.step(jump);
            assertTrue(game.footY() >= secondApex, "Only one air jump per landing");
            for (int i = 0; i < 60; i++) game.step(Controls.NONE);
            assertEquals(GameConfig.GROUND, game.footY());
        }
    }

    private void finishWave(Game game) {
        for (int i = 0; i < 18000 && game.mode() == PLAYING; i++) game.step(FIGHT);
        if (game.intermission()) CampaignPlay.visitShop(game);
        assertTrue(game.mode() == SHOP || game.mode() == VICTORY,
                () -> "Wave " + game.waveNumber() + " ended in " + game.mode());
    }

    @ParameterizedTest @EnumSource(Hero.class)
    void tenWavesArePlayableWithCoreUpgradesAndManualEarlyStarts(Hero hero) {
        var game = CampaignPlay.campaign(GameConfig.load());
        game.chooseHero(hero);
        game.activate();
        for (int wave = 1; wave <= 10; wave++) {
            int previous = game.coins();
            assertEquals(wave, game.waveNumber());
            assertFalse(game.buy(Upgrade.SHOT));
            CampaignPlay.defend(game);
            if (game.intermission()) CampaignPlay.visitShop(game);
            assertEquals(0, game.remaining());
            assertEquals(previous + game.waveCoins(), game.coins());
            if (wave == 1) assertEquals(50, game.coins());
            if (wave == 5) assertTrue(game.waveCoins() >= 170);
            if (wave != 10) {
                assertEquals(SHOP, game.mode());
                double frozen = game.time();
                for (int i = 0; i < 120; i++) game.step(FIGHT);
                assertEquals(frozen, game.time());
                if (game.canBuy(hero.weapon)) assertTrue(game.buy(hero.weapon));
                if (game.canBuy(Upgrade.RATE)) assertTrue(game.buy(Upgrade.RATE));
                CampaignPlay.resupply(game);
                game.activate();
            }
        }
        assertEquals(VICTORY, game.mode());
        assertFalse(game.buy(Upgrade.BLADE));
        game.activate();
        assertEquals(1, game.waveNumber());
        assertEquals(0, game.coins());
        assertEquals(0, game.level(Upgrade.SHOT));
    }

    @ParameterizedTest @EnumSource(Hero.class)
    void shopChargesOnceAndAppliesEveryUpgradeAtPurchase(Hero hero) {
        var rich = Wave.of("준비", Wave.group(40, .4, TANK));
        var game = new Game(new GameConfig(.32, 48, 1, 55, .5, 1000, 3), List.of(rich, rich));
        game.chooseHero(hero);
        game.activate();
        finishWave(game);
        assertEquals(1000, game.coins());
        assertFalse(game.buy(Upgrade.REPAIR));
        int before = game.coins();
        int startingHP = game.heroHealth(), startingCore = game.coreHealth();
        for (var up : Upgrade.values()) {
            if (up == Upgrade.REPAIR) continue;
            if (!hero.uses(up)) { assertFalse(game.buy(up)); continue; }
            assertTrue(game.buy(up));
            before -= up.cost(0);
            assertEquals(before, game.coins());
            assertEquals(1, game.level(up));
        }
        assertEquals(hero == Hero.IAN ? 48 : 36, game.bladeDamage());
        assertEquals(hero == Hero.LUA ? 27 : 20, game.shotDamage());
        assertEquals(1.12, game.attackRate(), .0001);
        assertEquals(252, game.moveSpeed());
        assertEquals(125, game.heroMax());
        assertEquals(startingHP + 25, game.heroHealth());
        assertEquals(startingCore + 30, game.coreHealth());
        assertFalse(game.buy(Upgrade.JUMP));
        assertEquals(before, game.coins());
        game.activate();
        var jump = new Controls(false, false, true, false);
        game.step(jump);
        for (int i = 0; i < 36; i++) game.step(Controls.NONE);
        double inAir = game.footY();
        game.step(jump);
        assertTrue(game.footY() < inAir);
    }

    @Test void repairClampsToMaximumAndInsufficientFundsPreserveBalance() {
        var wave = Wave.of("연습", Wave.group(3, .3, NORMAL));
        var game = new Game(new GameConfig(.32, 48, 1, 160, .3, 100, 2), List.of(wave, wave));
        game.activate();
        var right = new Controls(false, true, false, false);
        for (int i = 0; i < 550 && game.coreHealth() == 100; i++) game.step(right);
        assertTrue(game.coreHealth() < 100);
        // Close from the far edge to sword range after letting the enemies damage the core.
        var left = new Controls(true, false, false, false);
        for (int i = 0; i < 90 && game.x() - game.enemies().getFirst().x() > Game.MELEE_RANGE - 3; i++)
            game.step(left);
        finishWave(game);
        assertEquals(30, game.coins());
        assertFalse(game.buy(Upgrade.RATE));
        assertTrue(game.buy(Upgrade.REPAIR));
        assertEquals(100, game.coreHealth());
        assertEquals(10, game.coins());
        assertFalse(game.buy(Upgrade.REPAIR));
        assertFalse(game.buy(Upgrade.SHOT));
        assertEquals(10, game.coins());
    }

    @Test void folderSummonsAndTelegraphsBeforeGroundShock() {
        var wave = Wave.of("보스", Wave.group(1, 1, FOLDER));
        var game = new Game(new GameConfig(.32, 48, 54, 240, 1, 500, 1), List.of(wave));
        game.activate();
        boolean warned = false, summoned = false, shock = false;
        for (int i = 0; i < 400; i++) {
            game.step(Controls.NONE);
            var boss = game.enemies().getFirst();
            warned |= boss.windingUp();
            summoned |= game.remaining() == 3 && game.enemies().stream().filter(e -> e.type() == MINI).count() == 2;
            shock |= game.effects().stream().anyMatch(e -> e.type() == Game.EffectType.SHOCK);
        }
        assertTrue(warned && summoned && shock);
        assertEquals(0, game.coins());
    }

    @Test void jumpingDuringTheWarningAvoidsTheShockDamage() {
        assertEquals(18, firstShockDamage(false));
        assertEquals(0, firstShockDamage(true));
    }

    private int firstShockDamage(boolean jump) {
        var game = new Game(new GameConfig(.32, 48, 54, 1, 1, 500, 1),
                List.of(Wave.of("충격파", Wave.group(1, 1, FOLDER))));
        game.restore(new Checkpoint(Hero.IAN, Boundary.WAVE_START,
                1, 0, 0, 100, 500, 0, 0, 0, java.util.Map.of(), null, 0,
                new PlayerPosition(795, GameConfig.GROUND, 0, -1, 0, false)));
        game.step(Controls.NONE);
        var boss = game.enemies().getFirst();
        // Start inside the shock radius but outside contact range for both trials.
        game.hit(boss, 0, (int)Math.round(game.x() - 90 - boss.x()));
        int warningTicks = 0;
        for (int i = 0; i < 500; i++) {
            if (!game.enemies().isEmpty() && game.enemies().getFirst().windingUp()) warningTicks++;
            int previous = game.heroHealth();
            game.step(new Controls(false, false, jump && warningTicks == 32, false));
            if (game.effects().stream().anyMatch(e -> e.type() == Game.EffectType.SHOCK))
                return previous - game.heroHealth();
        }
        throw new AssertionError("Boss did not emit a shock");
    }
}
