package desktopdefense.rendering;

import desktopdefense.core.Game;
import desktopdefense.core.GameConfig;
import desktopdefense.input.Controls;
import java.awt.image.BufferedImage;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class HeroArtTest {
    @ParameterizedTest @ValueSource(ints = {-1, 1})
    void swordTipTracksTheCombatPoseThroughoutAllThreeCuts(int facing) {
        var game = new Game(GameConfig.load());
        game.activate();
        game.step(new Controls(facing < 0, facing > 0, false, false));
        var art = new HeroArt();
        var cuts = java.util.EnumSet.noneOf(desktopdefense.core.SwordStroke.class);
        for (int tick = 0; tick < 70; tick++) {
            game.step(new Controls(false, false, false, true));
            if (game.swing() <= 0) continue;
            cuts.add(game.stroke());
            var image = new BufferedImage(150, 110, BufferedImage.TYPE_INT_ARGB);
            var g = image.createGraphics();
            try {
                g.translate(75 - Math.round(game.x()), 90 - Math.round(game.footY()));
                art.fighter(g, game);
            } finally { g.dispose(); }
            var pose = game.swordPose();
            int tipX = 75 + (int)Math.round(facing * pose.tipX());
            int tipY = 90 + (int)Math.round(pose.tipY());
            int[] tip = image.getRGB(tipX - 2, tipY - 2, 5, 5, null, 0, 5);
            assertTrue(java.util.Arrays.stream(tip).anyMatch(pixel -> (pixel >>> 24) == 255),
                    () -> "Missing blade at " + game.stroke() + " phase " + game.swingPhase());
        }
        assertEquals(3, cuts.size());
    }
}
