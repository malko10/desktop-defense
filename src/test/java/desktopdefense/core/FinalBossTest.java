package desktopdefense.core;

import desktopdefense.input.Controls;
import desktopdefense.platform.OperatingSystem;
import desktopdefense.save.SaveData.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.util.Map;
import java.util.Random;
import java.util.function.BooleanSupplier;

import static desktopdefense.core.FinalBoss.*;
import static desktopdefense.core.GameConfig.GROUND;
import static org.junit.jupiter.api.Assertions.*;

class FinalBossTest {
    static Game encounter(Kind kind, double x) {
        var game = new Game(GameConfig.load(), Wave.CAMPAIGN, new Random(17), kind);
        game.restore(new Checkpoint(Hero.IAN, Boundary.WAVE_START, 10, 11, 0, 100, 100, 19, 37,
                5, Map.of(), null, 0, new PlayerPosition(x, GROUND, 0, 1, 0, false)));
        game.step(Controls.NONE);
        for (int i = 0; i < Game.BOSS_INTRO_TICKS; i++) game.step(Controls.NONE);
        return game;
    }

    private static void until(Game g, BooleanSupplier condition) {
        for (int i = 0; i < 1600 && !condition.getAsBoolean() && g.mode() == Game.Mode.PLAYING; i++) g.step(Controls.NONE);
        assertTrue(condition.getAsBoolean(), () -> "wave " + g.waveNumber() + ", " + g.mode());
    }

    @Test void desktopDetectionAgreesWithCampaignAndHasAFallback() {
        assertEquals(Kind.WINDOWS, Kind.forSystem(OperatingSystem.identify("Windows 11")));
        assertEquals(Kind.MAC, Kind.forSystem(OperatingSystem.identify("Darwin")));
        assertEquals(Kind.MAC, Kind.forSystem(OperatingSystem.identify("Mac OS X")));
        assertEquals(Kind.LINUX, Kind.forSystem(OperatingSystem.identify("Linux")));
        assertEquals(Kind.GENERIC, Kind.forSystem(OperatingSystem.identify("FreeBSD")));
        var battle = new Game(GameConfig.load());
        battle.restore(encounter(Kind.GENERIC, 600).checkpoint());
        battle.step(Controls.NONE);
        assertEquals(Kind.forSystem(OperatingSystem.current()), battle.enemies().getFirst().finalBoss().kind);
    }

    @ParameterizedTest @EnumSource(Kind.class)
    void finalWavePaysOnceAndPreservesIconSequence(Kind kind) {
        var g = encounter(kind, 610);
        var e = g.enemies().getFirst();
        assertEquals(1, g.remaining());
        assertEquals(kind, e.finalBoss().kind);
        assertEquals(0, e.id());
        g.hit(e, e.maxHealth(), 0);
        g.step(Controls.NONE);
        assertEquals(0, g.remaining());
        assertEquals(Game.Mode.VICTORY, g.mode());
        assertEquals(295, g.waveCoins());
        assertEquals(306, g.checkpoint().coins());
        assertEquals(37, g.checkpoint().iconSequence());
        int kills = g.kills();
        g.restore(g.checkpoint());
        g.step(Controls.NONE);
        assertEquals(kills, g.kills());
        assertEquals(306, g.coins());
    }

    @Test void lockedPrismBeamCanBeJumpedAndDoesNotHitBeforeRelease() {
        for (boolean dodge : new boolean[]{false, true}) {
            var g = encounter(Kind.WINDOWS, 244);
            var b = g.enemies().getFirst().finalBoss();
            until(g, () -> b.warning() == Attack.LASER);
            double aim = b.targetY();
            for (int i = 0; i < WARNING_TICKS; i++) {
                assertEquals(100, g.heroHealth());
                assertEquals(aim, b.targetY());
                g.step(new Controls(false, false, dodge && i == WARNING_TICKS - 13, false));
            }
            assertEquals(dodge, g.heroHealth() == 100);
            assertTrue(g.effects().stream().anyMatch(f -> f.type() == Game.EffectType.PRISM_BEAM));
        }
    }

    @Test void popupsHaveNoBountyAndDisappearWithBoss() {
        var g = encounter(Kind.WINDOWS, 244);
        var e = g.enemies().getFirst();
        g.hit(e, e.maxHealth() / 2, 0);
        until(g, () -> g.remaining() == 3);
        assertEquals(2, e.finalBoss().phase());
        var popup = g.enemies().getLast();
        assertEquals(MonsterType.POPUP, popup.type());
        g.hit(popup, popup.maxHealth(), 0);
        g.step(Controls.NONE);
        assertEquals(2, g.remaining());
        assertEquals(11, g.coins());
        g.hit(e, e.maxHealth(), 0);
        g.step(Controls.NONE);
        assertTrue(g.ending());
        assertEquals(0, g.remaining());
        assertEquals(37, g.checkpoint().iconSequence());
    }

    @ParameterizedTest @EnumSource(Kind.class)
    void recoilDoesNotMoveTheCasterAwayFromTheLockedWarning(Kind kind) {
        var g = encounter(kind, 325);
        var enemy = g.enemies().getFirst();
        until(g, enemy::telegraphing);
        double origin = enemy.x();
        g.hit(enemy, 10, 19);
        g.step(Controls.NONE);
        assertEquals(origin, enemy.x());
        assertEquals(origin, enemy.finalBoss().originX());
        assertTrue(enemy.health() < enemy.maxHealth());
        until(g, () -> !enemy.telegraphing());
        assertEquals(origin, enemy.x());
        g.hit(enemy, 10, 19);
        assertEquals(origin, enemy.x(), "Final bosses always resist recoil");
        g.step(Controls.NONE);
        assertTrue(enemy.x() > origin, "The boss resumes advancing after the cast");
    }

    @Test void latePrismTracksAgainForItsSecondBeamWithAFreshWarning() {
        var boss = new FinalBoss(Kind.WINDOWS);
        int ticks = 0;
        while (boss.warning() == null && ticks++ < 120) boss.step(25,100,100,450,310,465,true);
        assertEquals(Attack.LASER, boss.warning());
        for (int i = 1; i < WARNING_TICKS; i++) {
            assertNull(boss.step(25,100,100,450,380,465,true));
            assertEquals(310, boss.targetX());
        }
        assertEquals(Attack.LASER, boss.step(25,100,100,450,380,465,true));
        for (int i = 0; i < 10; i++) boss.step(25,100,100,450,380,465,true);
        assertEquals(Attack.LASER, boss.warning());
        assertEquals(380, boss.targetX());
        assertEquals(0.0, boss.windup());
    }

    @Test void updateArmorExpiresAndFinalPhaseReleasesShockwave() {
        var g = encounter(Kind.WINDOWS, 520);
        var e = g.enemies().getFirst();
        g.hit(e, e.maxHealth() * 3 / 4, 0);
        g.step(Controls.NONE);
        assertTrue(e.finalBoss().armored());
        int hp = e.health();
        g.hit(e, 40, 0);
        assertEquals(hp - 20, e.health());
        until(g, () -> !e.finalBoss().armored());
        g.hit(e, 40, 0);
        assertEquals(hp - 60, e.health());
        until(g, () -> g.effects().stream().anyMatch(f -> f.type() == Game.EffectType.BLUE_WAVE));
    }

    @Test void penguinIceAndGroundFieldSlowMovementAndTerminalFires() {
        var g = encounter(Kind.LINUX, 305);
        var e = g.enemies().getFirst();
        until(g, g::chilled);
        assertTrue(g.heroHealth() < 100);
        double x = g.x();
        g.step(new Controls(false, true, false, false));
        assertEquals(g.moveSpeed() * .64 * .62 * GameConfig.STEP, g.x() - x, .01);
        g.hit(e, e.maxHealth() / 2, 0);
        until(g, () -> e.finalBoss().frostActive());
        g.step(Controls.NONE);
        assertTrue(g.chilled());
        until(g, () -> g.enemyShots().stream().anyMatch(s -> s.kind == EnemyShot.Kind.CODE));
        g.hit(e, e.maxHealth() / 4, 0);
        until(g, () -> e.finalBoss().terminalActive());
        until(g, () -> g.enemyShots().stream().anyMatch(s -> s.kind == EnemyShot.Kind.CODE
                && Math.abs(s.x() - e.finalBoss().terminalX()) < 8));
    }

    @Test void navigatorChangesFromWindowToMissileToZoomAtHealthThresholds() {
        var g = encounter(Kind.MAC, 315);
        var e = g.enemies().getFirst();
        until(g, () -> g.enemyShots().stream().anyMatch(s -> s.kind == EnemyShot.Kind.WINDOW));
        g.hit(e, e.maxHealth() / 2, 0);
        until(g, () -> g.enemyShots().stream().anyMatch(s -> s.kind == EnemyShot.Kind.MISSILE));
        assertEquals(3, g.enemyShots().stream().filter(s -> s.kind == EnemyShot.Kind.MISSILE).count());
        g.hit(e, e.maxHealth() / 4, 0);
        until(g, () -> e.finalBoss().warning() == Attack.ZOOM);
        double locked = e.finalBoss().targetX();
        for (int i = 0; i < WARNING_TICKS; i++) g.step(new Controls(false, true, false, false));
        assertTrue(Math.abs(locked - g.x()) > ZOOM_RADIUS + Game.HERO_WIDTH / 2);
        assertTrue(g.effects().stream().anyMatch(f -> f.type() == Game.EffectType.ZOOM && f.x() == locked));
    }

    @ParameterizedTest @EnumSource(Kind.class)
    void eitherFighterCanClearTheEncounterWithCampaignUpgrades(Kind kind) {
        for (var hero : Hero.values()) {
            var g = new Game(GameConfig.load(), Wave.CAMPAIGN, new Random(2026), kind);
            g.restore(new Checkpoint(hero, Boundary.WAVE_START, 10, 100, 0, 175, 160, 80, 80, 0,
                    Map.of(hero.weapon, 4, Upgrade.RATE, 4, Upgrade.VITALITY, 3, Upgrade.ARMOR, 2),
                    null, 0, new PlayerPosition(945, GROUND, 0, -1, 0, false)));
            CampaignPlay.defend(g);
            assertEquals(Game.Mode.VICTORY, g.mode());
        }
    }
}
