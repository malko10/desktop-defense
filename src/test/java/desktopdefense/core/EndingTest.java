package desktopdefense.core;

import desktopdefense.input.Controls;
import desktopdefense.rendering.GameRenderer;
import desktopdefense.save.SaveData.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.Test;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class EndingTest {
    @ParameterizedTest @EnumSource(Hero.class)
    void coreDestructionEndsTheRunWhetherTheHeroIsStandingOrDown(Hero hero) {
        for (boolean standing : new boolean[]{false, true}) {
            var g = new Game(new GameConfig(.32, 48, 54, 240, 2, 100, 8));
            var start = new Checkpoint(hero, Boundary.WAVE_START, 1, 0, 0, standing ? 100 : 1,
                    1, 0, 0, 0, Map.of(), null, 0,
                    new PlayerPosition(standing ? 1045 : 150, GameConfig.GROUND, 0, -1, 0, false));
            g.restore(start);
            for (int i = 0; i < 2400 && !g.finished(); i++) g.step(Controls.NONE);
            assertEquals(Game.Mode.GAME_OVER, g.mode());
            assertEquals(0, g.coreHealth());
            assertEquals(!standing, g.downed());
            assertTrue(g.ending());
            var renderer = new GameRenderer(g.config());
            assertEquals(0, resultAlpha(g, renderer));
            for (int i = 0; i < 87; i++) g.step(Controls.NONE);
            int fading = resultAlpha(g, renderer);
            assertTrue(fading > 0 && fading < 255);
            for (int i = 87; i < 96; i++) g.step(Controls.NONE);
            assertFalse(g.ending());
            assertEquals(255, resultAlpha(g, renderer));
            assertEquals(start, g.checkpoint());
        }
    }

    private static int resultAlpha(Game g, GameRenderer renderer) {
        var image = new BufferedImage(GameConfig.WIDTH, GameConfig.HEIGHT, BufferedImage.TYPE_INT_ARGB);
        var graphics = image.createGraphics();
        try { renderer.drawInterface(graphics, g); }
        finally { graphics.dispose(); }
        return image.getRGB(47, 243) >>> 24;
    }

    @Test void victoryPlaysOnceAndSuspendsCombatBeforeShowingResults() {
        var game = new Game(GameConfig.load(), List.of(Wave.of("end", Wave.group(1, 1, MonsterType.NORMAL))));
        game.activate();
        game.step(Controls.NONE);
        game.hit(game.enemies().getFirst(), 500, 0);
        game.step(Controls.NONE);
        assertEquals(Game.Mode.VICTORY, game.mode());
        assertTrue(game.ending());
        double time = game.time(), x = game.x();
        for (int i = 0; i < 40; i++) game.step(new Controls(false, true, true, true));
        assertEquals(time, game.time());
        assertEquals(x, game.x());
        double progress = game.endingProgress();
        game.pause();
        game.step(Controls.NONE);
        assertEquals(progress, game.endingProgress());
        game.activate();
        for (int i = 40; i < 96; i++) game.step(Controls.NONE);
        assertFalse(game.ending());
        assertEquals(1.0, game.endingProgress());
        game.restore(game.checkpoint());
        assertFalse(game.ending());
        assertEquals(Game.Mode.VICTORY, game.mode());
    }
}
