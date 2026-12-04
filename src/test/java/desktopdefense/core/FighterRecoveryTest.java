package desktopdefense.core;

import desktopdefense.input.Controls;
import desktopdefense.save.SaveData.*;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import static desktopdefense.core.GameConfig.*;
import static org.junit.jupiter.api.Assertions.*;

class FighterRecoveryTest {
    private static final Controls ATTACK = new Controls(false, false, false, true);
    private static final Controls HEAL = new Controls(false, false, false, false, false, 0, false, true);
    private static final Controls BOTH = new Controls(false, false, false, true, false, 0, false, true);

    private Game encounter(Hero hero, int hp, double x) {
        var wave = Wave.of("test", Wave.group(1, 1, MonsterType.RANGED));
        var g = new Game(GameConfig.load(), List.of(wave, wave));
        g.restore(new Checkpoint(hero, Boundary.WAVE_START, 1, 0, 0, hp, 100, 0, 0, 0, Map.of(), null, 0,
                new PlayerPosition(x, GROUND, 0, -1, 0, false)));
        return g;
    }

    @ParameterizedTest @EnumSource(Hero.class)
    void channelCancelsAnAttackInPreparationAndReleasingHealEnablesTheWeapon(Hero hero) {
        var g = encounter(hero, 50, CORE_X - 40);
        g.step(ATTACK);
        assertTrue(g.swing() > 0 || g.pistolFrame() >= 0);
        for (int i = 0; i < 40; i++) {
            g.step(BOTH);
            assertTrue(g.healing());
            assertEquals(0, g.swing());
            assertEquals(-1, g.pistolFrame());
            assertTrue(g.bolts().isEmpty());
            assertEquals(g.magazineSize(), g.rounds());
        }
        assertEquals(56, g.heroHealth());
        g.step(ATTACK);
        assertTrue(g.swing() > 0 || g.pistolFrame() >= 0);
    }

    @Test void aHitRequiresOneSecondBeforeChannelingCanRestart() {
        var g = encounter(Hero.LUA, 60, CORE_X - 50);
        for (int i = 0; i < 1400 && !g.healLocked(); i++) g.step(Controls.NONE);
        assertEquals(53, g.heroHealth());
        for (int i = 0; i < 59; i++) {
            g.step(HEAL);
            assertTrue(g.healLocked());
            assertFalse(g.healing());
            assertEquals(53, g.heroHealth());
        }
        g.step(HEAL);
        assertFalse(g.healLocked());
        assertTrue(g.healing());
        for (int i = 0; i < 14; i++) g.step(HEAL);
        assertEquals(56, g.heroHealth());
    }

    @ParameterizedTest @EnumSource(Hero.class)
    void enemiesFightOnAndTheHeroRespawnsAtTheCoreAfterExactlyTenSeconds(Hero hero) {
        var g = encounter(hero, 1, CORE_X - 50);
        for (int i = 0; i < 1400 && !g.downed(); i++) g.step(Controls.NONE);
        assertEquals(600, g.respawnTicks());
        assertEquals(Game.Mode.PLAYING, g.mode());
        double fallX = g.x();
        g.pause();
        for (int i = 0; i < 90; i++) g.step(ATTACK);
        assertEquals(600, g.respawnTicks());
        g.activate();
        var input = new Controls(true, false, true, true, false, -1, true, true);
        for (int i = 0; i < 599; i++) {
            g.step(input);
            assertTrue(g.downed());
            assertEquals(Game.Mode.PLAYING, g.mode());
            assertEquals(fallX, g.x());
            assertEquals(0, g.swing());
            assertTrue(g.bolts().isEmpty());
        }
        assertTrue(g.coreHealth() < 100 && g.coreHealth() > 0);
        g.step(input);
        assertEquals(g.heroMax(), g.heroHealth());
        assertEquals(CORE_X, g.x());
        assertEquals(GROUND, g.footY());
        g.step(new Controls(true, false, false, true));
        assertTrue(g.x() < CORE_X);
        assertTrue(g.swing() > 0 || g.pistolFrame() >= 0);
    }

    @Test void aBoundaryCheckpointRestoresTheRemainingRespawnThroughAnAutomaticWaveStart() {
        var g = encounter(Hero.IAN, 1, 410);
        for (int i = 0; i < 1100 && !g.downed(); i++) g.step(Controls.NONE);
        assertTrue(g.downed());
        g.hit(g.enemies().getFirst(), 999, 0);
        g.step(Controls.NONE);
        assertTrue(g.intermission());
        assertEquals(599, g.checkpoint().respawnTicks());
        g.restore(g.checkpoint());
        for (int i = 0; i < 480; i++) g.step(Controls.NONE);
        assertEquals(2, g.waveNumber());
        assertEquals(119, g.respawnTicks());
        g.restore(g.checkpoint());
        for (int i = 0; i < 119; i++) g.step(Controls.NONE);
        assertEquals(CORE_X, g.x());
        assertEquals(g.heroMax(), g.heroHealth());
    }

    @Test void aShotQueuedAsTheWaveClearsReleasesAndReturnsToTheWalkCycle() {
        var g = encounter(Hero.LUA, 100, 660);
        g.step(ATTACK);
        g.hit(g.enemies().getFirst(), 999, 0);
        g.step(Controls.NONE);
        assertTrue(g.intermission());
        assertTrue(g.pistolFrame() >= 0);
        var walk = new Controls(true, false, false, false);
        for (int i = 0; i < 3; i++) g.step(walk);
        assertEquals(1, g.bolts().size());
        double firstX = g.bolts().getFirst().x();
        for (int i = 0; i < 12; i++) g.step(walk);
        assertTrue(g.bolts().getFirst().x() < firstX);
        assertEquals(-1, g.pistolFrame());
        assertEquals(Game.Motion.WALK, g.gait());
    }

    @Test void reloadAndMovementContinueWhenTheLastEnemyFalls() {
        var g = encounter(Hero.LUA, 100, 660);
        for (int i = 0; i < 180 && g.reload() == 0; i++) g.step(ATTACK);
        assertTrue(g.reload() > 0);
        g.hit(g.enemies().getFirst(), 999, 0);
        g.step(Controls.NONE);
        assertTrue(g.intermission());
        assertTrue(g.reload() > 0);
        double x = g.x();
        for (int i = 0; i < 70; i++) g.step(new Controls(false, true, false, false));
        assertTrue(g.x() > x && g.stride() > 0);
        assertEquals(g.magazineSize(), g.rounds());
        assertEquals(0, g.reload());
        g.step(new Controls(false, false, true, true));
        assertTrue(g.footY() < GROUND);
        for (int i = 0; i < 4; i++) g.step(Controls.NONE);
        assertEquals(1, g.bolts().size());
    }
}
