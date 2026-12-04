package desktopdefense.core;

import desktopdefense.input.Controls;
import org.junit.jupiter.api.Test;
import static desktopdefense.core.GameConfig.*;
import static org.junit.jupiter.api.Assertions.*;

class GameTest {
    private static final Controls LEFT = new Controls(true, false, false, false);
    private static final Controls RIGHT = new Controls(false, true, false, false);
    private static final Controls JUMP = new Controls(false, false, true, false);
    private static final Controls SLASH = new Controls(false, false, false, true);
    private static final Controls SHOOT = new Controls(false, false, false, true);

    private Game singleEnemy() { return singleEnemy(Hero.IAN); }

    private Game singleEnemy(Hero hero) {
        var game = new Game(new GameConfig(.32, 37, 54, 59, 120, 100, 8));
        game.chooseHero(hero);
        game.activate();
        return game;
    }

    private void advance(Game game, int frames, Controls input) {
        for (int i = 0; i < frames; i++) game.step(input);
    }

    private Game.Enemy approach(Game game, double distance) {
        game.step(Controls.NONE);
        var enemy = game.enemies().getFirst();
        for (int i = 0; i < 1500 && enemy.x() < game.x() - distance; i++) game.step(Controls.NONE);
        assertTrue(enemy.x() >= game.x() - distance);
        return enemy;
    }

    @Test void onlyActiveGamesSimulate() {
        var game = new Game(GameConfig.load());
        advance(game, 60, RIGHT);
        assertEquals(Game.Mode.READY, game.mode());
        assertEquals(0, game.time());
        game.chooseHero(Hero.LUA);
        game.activate();
        advance(game, 30, SHOOT);
        game.pause();
        double time = game.time(), x = game.x(), enemy = game.enemies().getFirst().x();
        double bolt = game.bolts().getFirst().x();
        advance(game, 120, LEFT);
        assertEquals(time, game.time());
        assertEquals(enemy, game.enemies().getFirst().x());
        assertEquals(x, game.x());
        assertEquals(bolt, game.bolts().getFirst().x());
        game.activate();
        game.step(Controls.NONE);
        assertTrue(game.time() > time);
        assertTrue(game.enemies().getFirst().x() > enemy);
    }

    @Test void movementFacesBothWaysAndStopsAtBounds() {
        var game = singleEnemy();
        double start = game.x();
        game.step(LEFT);
        assertTrue(game.x() < start);
        assertEquals(-1, game.facing());
        game.step(RIGHT);
        assertEquals(start, game.x(), 0.001);
        assertEquals(1, game.facing());
        advance(game, 300, RIGHT);
        assertEquals(WIDTH - Game.HERO_WIDTH / 2, game.x());
        advance(game, 420, LEFT);
        assertEquals(Game.HERO_WIDTH / 2, game.x());
    }

    @Test void jumpStaysInsideBattleLaneAndLandsWithoutDoubleJump() {
        var game = singleEnemy();
        double lowestY = GROUND;
        for (int i = 0; i < 55; i++) {
            game.step(i == 0 || i == 20 ? JUMP : Controls.NONE);
            lowestY = Math.min(game.footY(), lowestY);
            assertTrue(game.footY() - Game.HERO_HEIGHT >= game.config().laneTop());
        }
        assertTrue(lowestY < GROUND - 45);
        assertEquals(GROUND, game.footY());
        game.step(JUMP);
        assertTrue(game.footY() < GROUND);
    }

    @Test void monstersEnterFromLeftAndKeepSpawning() {
        var game = new Game(GameConfig.load());
        game.activate();
        game.step(Controls.NONE);
        var enemy = game.enemies().getFirst();
        assertTrue(enemy.x() < 0);
        advance(game, 180, Controls.NONE);
        assertTrue(enemy.x() > 0);
        assertTrue(game.enemies().size() > 1);
    }

    @Test void swordOnlyHitsInFrontAndKnocksBackOncePerSwing() {
        var game = singleEnemy();
        var enemy = approach(game, 62);
        game.step(RIGHT);
        game.step(SLASH);
        assertEquals(54, enemy.health());
        game.step(LEFT);
        advance(game, 24, Controls.NONE);
        double previous = enemy.x();
        game.step(SLASH);
        assertEquals(54, enemy.health(), "Raising the sword does not deal damage");
        for (int i = 0; i < 12 && enemy.health() == 54; i++) game.step(Controls.NONE);
        assertEquals(18, enemy.health());
        assertTrue(enemy.x() < previous && enemy.flashing());
        advance(game, 10, SLASH);
        assertEquals(18, enemy.health());
        advance(game, 20, SLASH);
        assertEquals(1, game.kills());
        assertTrue(game.enemies().isEmpty());
        assertTrue(game.effects().stream().anyMatch(e -> e.type() == Game.EffectType.DELETE));
    }

    @Test void swordCannotHitDistantTarget() {
        var game = singleEnemy();
        var enemy = approach(game, 99);
        game.step(SLASH);
        advance(game, 15, Controls.NONE);
        assertEquals(54, enemy.health());
    }

    @Test void energyBoltsTravelInFacingDirectionAndExpire() {
        var game = singleEnemy(Hero.LUA);
        game.step(SHOOT);
        advance(game, 4, Controls.NONE);
        double original = game.bolts().getFirst().x();
        game.step(Controls.NONE);
        assertTrue(game.bolts().getFirst().x() < original);
        advance(game, 80, Controls.NONE);
        assertTrue(game.bolts().isEmpty());
        game.step(RIGHT);
        game.step(SHOOT);
        advance(game, 4, Controls.NONE);
        assertEquals(1, game.bolts().getFirst().direction());
        advance(game, 50, Controls.NONE);
        assertTrue(game.bolts().isEmpty());
    }

    @Test void energyBoltsHitAndCanKillWithoutMelee() {
        var game = singleEnemy(Hero.LUA);
        var enemy = approach(game, 260);
        game.step(SHOOT);
        advance(game, 28, Controls.NONE);
        assertEquals(34, enemy.health());
        assertTrue(game.bolts().isEmpty());
        advance(game, 66, SHOOT);
        assertEquals(1, game.kills());
        assertTrue(game.enemies().isEmpty());
    }

    @Test void airborneShotMissesGroundEnemy() {
        var game = singleEnemy(Hero.LUA);
        var enemy = approach(game, 130);
        game.step(JUMP);
        advance(game, 17, Controls.NONE);
        game.step(SHOOT);
        advance(game, 30, Controls.NONE);
        assertEquals(54, enemy.health());
    }

    @Test void monsterContactKnocksPlayerBack() {
        var game = singleEnemy();
        approach(game, 36);
        double x = game.x();
        advance(game, 8, Controls.NONE);
        assertTrue(game.x() > x);
        assertTrue(game.recoiling());
    }

    @Test void tenSimulatedMinutesOfDefenseKeepEntityListsBounded() {
        var game = stressGame(GameConfig.load());
        game.chooseHero(Hero.LUA);
        game.activate();
        for (int i = 0; i < 60 * 60 * 10; i++) {
            game.step(SHOOT);
            assertTrue(game.bolts().size() <= 5 && game.effects().size() <= 10 && game.enemies().size() <= 5);
        }
        assertEquals(Game.Mode.PLAYING, game.mode());
        assertEquals(600, game.time(), 0.001);
        assertTrue(game.kills() > 200);
    }

    @Test void denseSpawnsStillAdvanceAndCanBeHit() {
        var game = stressGame(new GameConfig(.32, 37, 54, 8, .1, 100, 8));
        game.chooseHero(Hero.LUA);
        game.activate();
        advance(game, 90, LEFT);
        advance(game, 1200, Controls.NONE);
        assertTrue(game.enemies().size() >= 190);
        advance(game, 240, SHOOT);
        assertTrue(game.kills() > 0 || game.enemies().stream().anyMatch(enemy -> enemy.health() < enemy.maxHealth()));
    }

    private Game stressGame(GameConfig config) {
        return new Game(config, java.util.List.of(Wave.of("부하 검사",
                Wave.group(500, 1, MonsterType.NORMAL, MonsterType.FAST, MonsterType.NORMAL, MonsterType.TANK))));
    }

    @Test void coreTakesRepeatedDamageThenGameStopsAndRestartsCleanly() {
        var game = new Game(GameConfig.load());
        game.activate();
        advance(game, 100, RIGHT);
        boolean damaged = false;
        for (int i = 0; i < 3600; i++) {
            game.step(Controls.NONE);
            if (game.coreHealth() > 0 && game.coreHealth() < game.config().coreHealth()) damaged = true;
        }
        assertTrue(damaged);
        assertEquals(0, game.coreHealth());
        assertEquals(Game.Mode.GAME_OVER, game.mode());
        double end = game.time();
        advance(game, 60, SHOOT);
        assertEquals(end, game.time());
        game.activate();
        assertEquals(Game.Mode.PLAYING, game.mode());
        assertEquals(game.config().coreHealth(), game.coreHealth());
        assertEquals(0, game.time());
        assertEquals(0, game.kills());
        assertTrue(game.enemies().isEmpty() && game.effects().isEmpty() && game.bolts().isEmpty());
    }
}
