package desktopdefense.core;

import desktopdefense.input.Controls;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MonsterTest {
    @Test void respawningAfterGameOverContinuesTheIconCycle() {
        var game = new Game(new GameConfig(.32, 48, 54, 200, .5, 1, 1));
        game.activate();
        int expected = 1;
        for (int round = 0; round < 8; round++) {
            for (int i = 0; i < 600 && game.mode() == Game.Mode.PLAYING; i++) game.step(Controls.NONE);
            assertEquals(Game.Mode.GAME_OVER, game.mode());
            for (var enemy : game.enemies()) assertEquals(expected++, enemy.id());
            game.activate();
        }
        assertTrue(expected > 32);
    }

    @Test void sameTypeSizeVariesAndLargeTanksFitTheBattleLane() {
        var config = GameConfig.load();
        var small = new Game.Enemy(1, MonsterType.NORMAL, config, .85, 1);
        var large = new Game.Enemy(1, MonsterType.NORMAL, config, 1.15, 1);
        assertTrue(small.size() < large.size());
        assertEquals(-small.size() / 2.0, small.x());
        assertEquals(-large.size() / 2.0, large.x());
        var narrow = new GameConfig(.25, 64, 54, 59, 2, 100, 8);
        assertTrue(GameConfig.GROUND - new Game.Enemy(4, MonsterType.TANK, narrow, 1.15, 1).size() >= narrow.laneTop());
    }

    @Test void lineupScalesBodyHealthSpeedAndGait() {
        var game = new Game(new GameConfig(.32, 48, 54, 59, .1, 100, 8),
                java.util.List.of(Wave.of("혼합", Wave.group(4, 1, MonsterType.NORMAL, MonsterType.FAST,
                        MonsterType.NORMAL, MonsterType.TANK))));
        game.activate();
        for (int i = 0; i < 26; i++) game.step(Controls.NONE);
        var first = game.enemies().get(0);
        var fast = game.enemies().get(1);
        var tank = game.enemies().get(3);
        assertEquals(MonsterType.NORMAL, first.type());
        assertEquals(MonsterType.FAST, fast.type());
        assertEquals(MonsterType.TANK, tank.type());
        assertEquals(Game.Motion.WALK, tank.motion());
        assertEquals(Game.Motion.RUN, fast.motion());
        assertTrue(fast.size() < first.size() && first.size() < tank.size());
        assertTrue(fast.maxHealth() < first.maxHealth() && first.maxHealth() < tank.maxHealth());
        double a = first.x(), b = fast.x(), c = tank.x();
        double walk = first.stride(), run = fast.stride();
        game.step(Controls.NONE);
        assertTrue(fast.x() - b > first.x() - a && first.x() - a > tank.x() - c);
        assertTrue(fast.stride() - run > first.stride() - walk);
    }

    @Test void coreAttackHasWindDownAndDeathLeavesOnlyAFadingBody() {
        var game = new Game(new GameConfig(.32, 48, 20, 160, 120, 100, 8));
        game.chooseHero(Hero.LUA);
        game.activate();
        var right = new Controls(false, true, false, false);
        for (int i = 0; i < 75; i++) game.step(right);
        for (int i = 0; i < 600 && game.coreHealth() == 100; i++) game.step(Controls.NONE);
        var enemy = game.enemies().getFirst();
        assertEquals(Game.Motion.ATTACK, enemy.motion());
        for (int i = 0; i < 30; i++) game.step(Controls.NONE);
        assertEquals(Game.Motion.IDLE, enemy.motion());
        game.step(new Controls(true, false, false, false));
        game.step(new Controls(false, false, false, true));
        for (int i = 0; i < 20; i++) game.step(Controls.NONE);
        assertEquals(1, game.kills());
        assertTrue(game.enemies().isEmpty());
        assertSame(enemy, game.effects().stream().filter(e -> e.fallen() != null).findFirst().orElseThrow().fallen());
        assertEquals(Game.Motion.DEATH, enemy.motion());
        for (int i = 0; i < 30; i++) game.step(Controls.NONE);
        assertTrue(game.effects().isEmpty());
    }
}
