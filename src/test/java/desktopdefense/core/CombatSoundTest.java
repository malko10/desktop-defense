package desktopdefense.core;

import desktopdefense.audio.SoundCue;
import desktopdefense.input.Controls;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CombatSoundTest {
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
