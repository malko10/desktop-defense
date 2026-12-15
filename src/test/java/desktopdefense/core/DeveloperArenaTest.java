package desktopdefense.core;

import desktopdefense.input.Controls;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DeveloperArenaTest {
    @Test void trialLoadoutsRechargeBothKeysWithoutChangingTheCampaignOrClearingTargets() {
        for (Hero hero : Hero.values()) {
            var source = new Game(GameConfig.load());
            source.chooseHero(hero);
            source.activate();
            var save = source.checkpoint();
            var arena = source.practiceArena();
            arena.spawnPractice(MonsterType.TANK, null);
            for (var path : SkillPath.choices(hero)) {
                source.tryPracticePath(path);
                assertNull(source.path());
                assertSame(save, source.checkpoint());
                arena.tryPracticePath(path);
                assertEquals(path, arena.path());
                assertTrue(arena.ultimateUnlocked() && arena.activeSkillUnlocked());
                assertEquals(0, arena.ultimateCooldown());
                assertEquals(0, arena.activeSkill().cooldown());
                assertEquals(0, arena.skillPoints());
                arena.step(new Controls(false,false,false,false,false,0,false,false,false,true));
                assertTrue(arena.ultimateCooldown() > 0);
            }
            assertEquals(1, arena.remaining());
            assertNull(arena.checkpoint());
        }
    }

    @Test void bothHeroesCanBuyAndRespecializeInAnIndependentArena() {
        for (Hero hero : Hero.values()) {
            var source = new Game(GameConfig.load());
            source.chooseHero(hero);
            source.activate();
            source.step(new Controls(false, true, true, false));
            var save = source.checkpoint();
            var before = source.enemies().getFirst();
            double x = source.x(), foot = source.footY(), time = source.time();
            var arena = source.practiceArena();
            arena.grantPracticeCoins();
            for (int i = 0; i < 5; i++) arena.grantPracticePoint();
            assertEquals(3, arena.skillPoints());
            arena.openPracticeShop();
            assertTrue(arena.buy(hero.weapon));
            var paths = SkillPath.choices(hero);
            for (int i = 0; i < 3; i++) assertTrue(arena.learn(paths.getFirst()));
            assertFalse(arena.learn(paths.getFirst()));
            arena.refundPracticeSkills();
            assertEquals(3, arena.skillPoints());
            assertTrue(arena.learn(paths.getLast()));
            arena.restoreArena();
            for (var type : MonsterType.values())
                assertTrue(arena.spawnPractice(type, FinalBoss.Kind.GENERIC));
            assertEquals(MonsterType.values().length, arena.remaining());
            for (var kind : FinalBoss.Kind.values()) {
                assertTrue(arena.spawnPractice(MonsterType.FINAL_BOSS, kind));
                assertEquals(kind, arena.arrivingBoss().finalBoss().kind);
            }
            arena.restoreArena();
            for (int i = 0; i < 600; i++) arena.step(Controls.NONE);
            assertEquals(Game.Mode.PLAYING, arena.mode());
            assertEquals(0, arena.remaining());
            assertNull(arena.checkpoint());
            assertSame(save, source.checkpoint());
            assertSame(before, source.enemies().getFirst());
            assertEquals(0, source.coins());
            assertEquals(0, source.skillPoints());
            assertNull(source.path());
            assertEquals(x, source.x());
            assertEquals(foot, source.footY());
            assertEquals(time, source.time());
            source.grantPracticeCoins();
            assertEquals(0, source.coins());
            assertFalse(source.spawnPractice(MonsterType.FOLDER, null));
        }
    }

    @Test void introFreezesTheEntireFightAndPauseFreezesTheIntro() {
        var game = new Game(GameConfig.load()).practiceArena();
        game.spawnPractice(MonsterType.FOLDER, null);
        var boss = game.arrivingBoss();
        double bx = boss.x(), px = game.x(), time = game.time();
        var input = new Controls(true,false,true,true);
        for (int i = 0; i < 30; i++) game.step(input);
        double p = game.introProgress();
        game.pause();
        for (int i = 0; i < 20; i++) game.step(input);
        assertEquals(p, game.introProgress());
        game.activate();
        for (int i = 30; i < Game.BOSS_INTRO_TICKS; i++) game.step(input);
        assertNull(game.arrivingBoss());
        assertEquals(px, game.x());
        assertEquals(bx, boss.x());
        assertEquals(time, game.time());
        assertEquals(0, game.swing());
        assertEquals(game.heroMax(), game.heroHealth());
        game.step(input);
        assertTrue(game.time() > time);
        assertNotEquals(px, game.x());
    }
}
