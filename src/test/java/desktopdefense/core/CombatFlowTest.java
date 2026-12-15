package desktopdefense.core;

import desktopdefense.audio.SoundCue;
import desktopdefense.input.Controls;
import desktopdefense.save.SaveData.Boundary;
import desktopdefense.save.SaveData.Checkpoint;
import java.util.ArrayList;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static desktopdefense.core.GameConfig.*;
import static org.junit.jupiter.api.Assertions.*;

class CombatFlowTest {
    private static final Controls JUMP = new Controls(false, false, true, false);
    private static final Controls ATTACK = new Controls(false, false, false, true);
    private static final Controls SKILL = new Controls(false, false, false, false, false, 0, false, false, true);
    private static final Controls DASH = new Controls(true, false, false, false, false, -1);

    private static void advance(Game game, int ticks) {
        for (int n = 0; n < ticks; n++) game.step(Controls.NONE);
    }

    private static Game beforeWaveEight() {
        var game = new Game(GameConfig.load());
        game.restore(new Checkpoint(Hero.LUA, Boundary.INTERMISSION, 7, 150, 42,
                100, 100, 40, 40, 20, Map.of(), SkillPath.ROCKET, 2));
        return game;
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void changingWavesPreservesAttackClocksAndProjectiles(boolean skip) {
        var game = beforeWaveEight();
        assertEquals(Wave.CAMPAIGN.get(7).name(), game.nextWaveName());
        advance(game, skip ? 4 : 470);
        game.step(ATTACK);
        advance(game, 8);
        assertEquals(4, game.rounds());
        var rocket = game.bolts().getFirst();
        double previous = game.effectTime();
        game.step(SKILL);
        if (skip) game.activate();
        assertEquals(8, game.waveNumber());
        assertEquals(4, game.rounds());
        assertSame(rocket, game.bolts().getFirst());
        assertEquals(previous + STEP, game.effectTime(), 1e-7);
        assertEquals(ActiveSkill.COOLDOWN - 1, game.activeSkill().cooldown());
        assertEquals(SkillPath.ROCKET, game.activeSkill().path());
        advance(game, 75);
        assertEquals(2, game.effects().stream().filter(e -> e.type() == Game.EffectType.BLAST).count());
        advance(game, 40);
        assertNull(game.activeSkill().path());
        assertTrue(game.effects().isEmpty());
        assertEquals(ActiveSkill.COOLDOWN - 116, game.activeSkill().cooldown());
    }

    @Test void aMagazineBoughtWhileReloadingCannotSkipTheReload() {
        var game = beforeWaveEight();
        for (int n = 0; n < 200 && game.reload() == 0; n++) game.step(ATTACK);
        assertTrue(game.reload() > 0);
        game.step(CampaignPlay.SHOP);
        assertTrue(game.buy(Upgrade.MAGAZINE));
        game.activate();
        assertEquals(0, game.rounds());
        for (int n = 0; n < 50; n++) game.step(ATTACK);
        assertEquals(0, game.rounds());
        advance(game, 10);
        assertEquals(6, game.rounds());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void jumpPressedJustBeforeTouchdownIsUsedOnceUnlessPaused(boolean pause) {
        var game = new Game(GameConfig.load()).practiceArena();
        game.step(JUMP);
        for (int i = 0; i < 60 && (game.footY() < GROUND - 12 || game.verticalSpeed() < 0); i++)
            game.step(Controls.NONE);
        assertTrue(game.footY() < GROUND);
        game.step(JUMP);
        if (pause) {
            game.pause();
            game.activate();
        }
        advance(game, 5);
        assertEquals(!pause, game.footY() < GROUND);
        advance(game, 60);
        assertEquals(GROUND, game.footY());
    }

    @ParameterizedTest @ValueSource(booleans = {false, true})
    void onlyTheStartOfADashLetsABoltPassThroughToTheCore(boolean timed) {
        var game = new Game(GameConfig.load()).practiceArena();
        game.spawnPractice(MonsterType.RANGED, null);
        var sounds = new ArrayList<SoundCue>();
        game.onSound(sounds::add);
        for (int n = 0; n < 200 && game.enemyShots().isEmpty(); n++) game.step(Controls.NONE);
        var shot = game.enemyShots().getFirst();
        for (int i = 0; i < 80 && game.x() - shot.x() > (timed ? 55 : 110); i++) game.step(Controls.NONE);
        game.step(DASH);
        advance(game, 44);
        assertEquals(timed, sounds.contains(SoundCue.DODGE));
        assertEquals(timed, game.heroHealth() == game.heroMax());
        assertEquals(timed, game.coreHealth() < game.coreMax());
        assertTrue(game.enemyShots().isEmpty());
    }

    @Test void folderShockStaysWhereItWasTelegraphedEvenWhenHit() {
        var game = new Game(GameConfig.load()).practiceArena();
        game.spawnPractice(MonsterType.FOLDER, null);
        var folder = game.enemies().getFirst();
        for (int i = 0; i < 600 && !folder.windingUp(); i++) game.step(Controls.NONE);
        assertTrue(folder.windingUp());
        double target = folder.x();
        game.hit(folder, 24, -19);
        game.hit(folder, 7, -19);
        assertEquals(target, folder.x());
        assertEquals(31, folder.recentDamage());
        assertEquals(folder.maxHealth(), folder.trailingHealth());
        for (int i = 0; i < 60 && folder.windingUp(); i++) game.step(Controls.NONE);
        assertEquals(folder.health(), folder.trailingHealth());
        assertTrue(game.effects().stream().anyMatch(e -> e.type() == Game.EffectType.SHOCK && e.x() == target));
    }
}
