package desktopdefense.core;

import desktopdefense.input.Controls;
import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class HeroTest {
    private static final Controls ATTACK = new Controls(false, false, false, true);

    @Test void attackUsesOnlyTheSelectedWeaponAndSelectionLocksDuringCombat() {
        for (var hero : Hero.values()) {
            var game = new Game(GameConfig.load());
            game.chooseHero(hero);
            game.activate();
            game.chooseHero(hero == Hero.LUA ? Hero.IAN : Hero.LUA);
            game.step(ATTACK);
            for (int i = 0; i < 4; i++) game.step(Controls.NONE);
            assertEquals(hero, game.hero());
            assertEquals(hero == Hero.IAN, game.swing() > 0);
            assertEquals(hero == Hero.LUA ? 1 : 0, game.bolts().size());
            assertEquals(hero == Hero.LUA, game.flash() > 0);
        }
    }

    @Test void sustainedAttacksCycleThreeRigidCutsAndANewChainStartsDownward() {
        var game = new Game(GameConfig.load());
        game.activate();
        var seen = new java.util.ArrayList<SwordStroke>();
        double previous = 0;
        for (int i = 0; i < 86; i++) {
            game.step(ATTACK);
            if (game.swing() > previous) seen.add(game.stroke());
            previous = game.swing();
        }
        assertEquals(List.of(SwordStroke.DOWN, SwordStroke.UP, SwordStroke.ACROSS, SwordStroke.DOWN), seen);
        assertTrue(SwordStroke.DOWN.pose(.375).tipY() < -Game.HERO_HEIGHT);
        assertTrue(SwordStroke.DOWN.pose(.625).tipY() > -3);
        assertTrue(SwordStroke.UP.pose(.25).tipY() > SwordStroke.UP.pose(.5).tipY());
        assertEquals(Game.MELEE_RANGE - 1, SwordStroke.ACROSS.pose(.5).tipX());
        for (int i = 0; i < 55; i++) game.step(Controls.NONE);
        game.step(ATTACK);
        assertEquals(SwordStroke.DOWN, game.stroke());
    }

    @Test void shiftChangesGaitAndTheChoiceSurvivesAStopTurnOrPause() {
        for (var hero : Hero.values()) {
            var game = new Game(GameConfig.load());
            game.chooseHero(hero);
            game.activate();
            var right = new Controls(false, true, false, false);
            double x = game.x();
            game.step(right);
            double walkStep = game.x() - x;
            assertEquals(Game.Motion.WALK, game.gait());
            for (int i = 0; i < 19; i++) game.step(right);
            assertEquals(Game.Motion.WALK, game.gait());
            game.step(new Controls(false, true, false, false, true, 0));
            assertEquals(Game.Motion.RUN, game.gait());
            x = game.x();
            game.step(right);
            assertTrue(game.x() - x > walkStep);
            double stride = game.stride();
            game.pause();
            game.step(right);
            assertEquals(stride, game.stride());
            game.activate();
            game.step(Controls.NONE);
            game.step(new Controls(true, false, false, false));
            assertEquals(Game.Motion.RUN, game.gait());
            game.step(new Controls(true, false, false, false, true, 0));
            assertEquals(Game.Motion.WALK, game.gait());
            game.step(Controls.NONE);
            assertEquals(Game.Motion.IDLE, game.gait());
        }
    }

    @Test void dashCompletesAfterReleaseAndRespectsCooldownPauseAndBounds() {
        for (var hero : Hero.values()) {
            for (int direction : new int[]{-1, 1}) {
                var game = new Game(GameConfig.load());
                game.chooseHero(hero);
                game.activate();
                var dash = new Controls(false, false, false, false, false, direction);
                double start = game.x();
                game.step(dash);
                assertTrue(game.dashing());
                assertEquals(direction, game.facing());
                double first = game.x();
                game.pause();
                for (int i = 0; i < 20; i++) game.step(Controls.NONE);
                assertEquals(first, game.x());
                game.activate();
                for (int i = 0; i < 7; i++) game.step(Controls.NONE);
                assertEquals(84, direction * (game.x() - start), .001);
                game.step(dash);
                assertFalse(game.dashing());
                assertEquals(Game.Motion.IDLE, game.gait());
                for (int i = 0; i < 40; i++) game.step(Controls.NONE);
                game.step(dash);
                assertTrue(game.dashing());
                var walk = new Controls(direction < 0, direction > 0, false, false);
                for (int i = 0; i < 310; i++) game.step(walk);
                game.step(dash);
                assertFalse(game.dashing());
                assertEquals(direction < 0 ? Game.HERO_WIDTH / 2 : GameConfig.WIDTH - Game.HERO_WIDTH / 2, game.x());
            }
        }
    }

    @Test void pistolExposuresIncludeAimFlashRecoveryAndEveryReloadFrame() {
        var game = new Game(GameConfig.load());
        game.chooseHero(Hero.LUA);
        game.activate();
        var shots = new java.util.TreeSet<Integer>();
        var reloads = new java.util.TreeSet<Integer>();
        for (int i = 0; i < 220; i++) {
            game.step(ATTACK);
            int frame = game.pistolFrame();
            if (frame >= 0) shots.add(frame);
            else if (game.reload() > 0) reloads.add(game.reloadFrame());
        }
        assertEquals(java.util.Set.of(0,1,2,3,4,5), shots);
        assertEquals(java.util.Set.of(0,1,2,3,4,5,6,7), reloads);

        var tap = new Game(GameConfig.load());
        tap.chooseHero(Hero.LUA);
        tap.activate();
        tap.step(ATTACK);
        for (int i = 0; i < 3; i++) {
            tap.step(new Controls(false, true, false, false));
            assertTrue(tap.bolts().isEmpty());
        }
        tap.step(Controls.NONE);
        assertEquals(3, tap.pistolFrame());
        assertEquals(-1, tap.bolts().getFirst().direction());
        assertEquals(tap.muzzleY(), tap.bolts().getFirst().y());
    }

    @Test void expandedMagazineRestoresAndReloadsToCapacityWhileRecoilSettles() {
        var config = GameConfig.load();
        var game = new Game(config);
        game.restore(new desktopdefense.save.SaveData.Checkpoint(Hero.LUA, desktopdefense.save.SaveData.Boundary.SHOP,
                1, 300, 50, 100, config.coreHealth(), 5, 5, 20, java.util.Map.of(), null, 0));
        for (int i = 0; i < 3; i++) assertTrue(game.buy(Upgrade.MAGAZINE));
        assertFalse(game.buy(Upgrade.MAGAZINE));
        game.activate();
        var restored = new Game(config);
        restored.restore(game.checkpoint());
        assertEquals(8, restored.magazineSize());
        assertEquals(8, restored.rounds());
        double originalX = restored.muzzleX(), originalY = restored.muzzleY();
        restored.step(ATTACK);
        for (int i = 0; i < 4; i++) restored.step(Controls.NONE);
        assertEquals(7, restored.rounds());
        assertTrue(restored.muzzleX() > originalX && restored.muzzleY() < originalY);
        for (int i = 0; i < 10; i++) restored.step(Controls.NONE);
        assertEquals(originalX, restored.muzzleX(), .001);
        assertEquals(originalY, restored.muzzleY(), .001);
        for (int i = 0; i < 220 && restored.reload() == 0; i++) restored.step(ATTACK);
        assertEquals(0, restored.rounds());
        for (int i = 0; i < 70; i++) restored.step(Controls.NONE);
        assertEquals(8, restored.rounds());
    }

    @Test void distanceReducesActualBulletDamageBeyondTheFullPowerRange() {
        int near = damageFromOneRound(160), far = damageFromOneRound(355);
        assertEquals(20, near);
        assertTrue(far >= 12 && far < near, "Long-range hit damage: " + far);
    }

    private int damageFromOneRound(int distance) {
        var game = new Game(GameConfig.load());
        game.chooseHero(Hero.LUA);
        game.activate();
        game.step(Controls.NONE);
        var target = game.enemies().getFirst();
        for (int i = 0; i < 1000 && target.x() < game.x() - distance; i++) game.step(Controls.NONE);
        game.step(ATTACK);
        for (int i = 0; i < 50; i++) game.step(Controls.NONE);
        return target.maxHealth() - target.health();
    }

    @Test void fifthRoundStartsAnUnskippableReloadThatFreezesOnPause() {
        var game = new Game(GameConfig.load());
        game.chooseHero(Hero.LUA);
        game.activate();
        for (int i = 0; i < 150 && game.reload() == 0; i++) game.step(ATTACK);
        assertEquals(0, game.rounds());
        assertEquals(Game.RELOAD_TIME, game.reload());
        game.pause();
        for (int i = 0; i < 120; i++) game.step(ATTACK);
        assertEquals(Game.RELOAD_TIME, game.reload());
        game.activate();
        for (int i = 0; i < 59; i++) game.step(ATTACK);
        assertEquals(0, game.rounds());
        assertEquals(0, game.flash());
        game.step(Controls.NONE);
        assertEquals(Game.MAGAZINE, game.rounds());
        game.step(ATTACK);
        for (int i = 0; i < 4; i++) game.step(Controls.NONE);
        assertEquals(Game.MAGAZINE - 1, game.rounds());
    }

    @Test void bulletsExpireAtTheirRangeAndOnlyStrikeTheFirstEnemyWhileBladeCleaves() {
        var config = new GameConfig(.32, 48, 54, 60, .1, 100, 8);
        var pair = Wave.of("쌍", Wave.group(2, .1, MonsterType.NORMAL));
        for (var hero : Hero.values()) {
            var game = new Game(config, List.of(pair));
            game.chooseHero(hero);
            game.activate();
            game.step(ATTACK);
            for (int i = 0; i < 55; i++) game.step(Controls.NONE);
            assertTrue(game.bolts().isEmpty());
            assertTrue(game.enemies().stream().allMatch(e -> e.health() == e.maxHealth()));
            for (int i = 0; i < 1200 && game.enemies().getLast().x() < game.x() - Game.MELEE_RANGE + 4; i++)
                game.step(Controls.NONE);
            game.step(ATTACK);
            for (int i = 0; i < 14; i++) game.step(Controls.NONE);
            assertEquals(hero == Hero.IAN ? 2 : 1, game.enemies().stream().filter(e -> e.health() < e.maxHealth()).count());
        }
    }
}
