package desktopdefense.core;

import desktopdefense.audio.SoundCue;
import desktopdefense.input.Controls;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CombatSoundTest {
    private static final Controls K = new Controls(false,false,false,false,false,0,false,false,true);
    private static final Controls L = new Controls(false,false,false,false,false,0,false,false,false,true);

    private Game arena(SkillPath path, List<SoundCue> cues) {
        var source = new Game(GameConfig.load());
        source.chooseHero(path.hero);
        var game = source.practiceArena();
        game.openPracticeShop();
        for (int i = 0; i < 3; i++) {
            game.grantPracticePoint();
            assertTrue(game.learn(path));
        }
        game.activate();
        game.onSound(cues::add);
        return game;
    }

    private void advance(Game game, int ticks) {
        for (int i = 0; i < ticks; i++) game.step(Controls.NONE);
    }

    @Test void activeSkillSoundsFollowTheReleaseAndGrenadeContacts() {
        for (var path : SkillPath.values()) {
            var cues = new ArrayList<SoundCue>();
            var game = arena(path, cues);
            game.step(K);
            assertEquals(1, cues.size());
            advance(game, 180);
            var expected = switch (path) {
                case FIRE -> List.of(SoundCue.EMBER_CHARGE, SoundCue.FLAME_WAVE);
                case STORM -> List.of(SoundCue.STORM_CHARGE, SoundCue.STORM_DASH);
                case ROCKET -> List.of(SoundCue.GRENADE_PIN, SoundCue.BLAST);
                case LASER -> List.of(SoundCue.GRENADE_PIN, SoundCue.MAGNET_PULSE, SoundCue.MAGNET_PULSE,
                        SoundCue.MAGNET_PULSE, SoundCue.MAGNET_PULSE);
            };
            assertEquals(expected, cues);
        }
    }

    @Test void ultimatesFollowTheWeaponAnimationAndInterruptedCallsDoNotDispatch() {
        for (var path : SkillPath.values()) {
            var cues = new ArrayList<SoundCue>();
            var game = arena(path, cues);
            game.step(L);
            advance(game, LuaUltimate.WINDUP - 1);
            assertEquals(1, cues.size());
            advance(game, AncientSword.FIRE_DURATION);
            switch (path) {
                case FIRE -> assertEquals(List.of(SoundCue.FORGE, SoundCue.EMBER_FADE), cues);
                case STORM -> assertEquals(List.of(SoundCue.STORM_CHARGE, SoundCue.THUNDER), cues);
                case LASER -> {
                    assertEquals(SoundCue.LASER_CHARGE, cues.getFirst());
                    assertEquals(10, Collections.frequency(cues, SoundCue.BEAM));
                    assertEquals(11, cues.size());
                }
                case ROCKET -> {
                    assertEquals(List.of(SoundCue.RADIO, SoundCue.FLYBY), cues.subList(0, 2));
                    assertEquals(LuaUltimate.DROPS, Collections.frequency(cues, SoundCue.BOMB_IMPACT));
                    assertEquals(LuaUltimate.DROPS + 2, cues.size());
                }
            }
        }
        var cues = new ArrayList<SoundCue>();
        var game = arena(SkillPath.ROCKET, cues);
        game.step(L);
        game.openPracticeShop();
        advance(game, 250);
        assertEquals(List.of(SoundCue.RADIO), cues);
    }

    @Test void waveAndRewardSoundsFireOnlyOncePerTransition() {
        var g = new Game(GameConfig.load(), List.of(Wave.of("test", Wave.group(1, 1, MonsterType.NORMAL))));
        var cues = new ArrayList<SoundCue>();
        g.onSound(cues::add);
        g.activate();
        g.pause();
        g.activate();
        g.step(new Controls(false, false, false, true));
        var enemy = g.enemies().getFirst();
        g.hit(enemy, enemy.maxHealth(), 0);
        g.hit(enemy, 50, 0);
        g.step(Controls.NONE);
        for (int i = 0; i < 100; i++) g.step(Controls.NONE);
        assertEquals(List.of(SoundCue.WAVE,SoundCue.SLASH,SoundCue.DELETE,SoundCue.COIN,SoundCue.VICTORY), cues);
        g.restore(g.checkpoint());
        assertEquals(5, cues.size());
    }

    @Test void firearmSoundsAtReleaseAndBossIntroductionDoesNotRepeat() {
        var source = new Game(GameConfig.load());
        source.chooseHero(Hero.LUA);
        var cues = new ArrayList<SoundCue>();
        source.onSound(cues::add);
        var arena = source.practiceArena();
        arena.spawnPractice(MonsterType.FINAL_BOSS, FinalBoss.Kind.MAC);
        for (int i = 0; i < Game.BOSS_INTRO_TICKS; i++) arena.step(Controls.NONE);
        arena.step(new Controls(false,false,false,true));
        assertEquals(List.of(SoundCue.BOSS), cues);
        for (int i = 0; i < 4; i++) arena.step(Controls.NONE);
        assertEquals(List.of(SoundCue.BOSS,SoundCue.SHOT), cues);
        assertEquals(1, arena.bolts().size());
    }
}
