package desktopdefense.ui;

import desktopdefense.core.*;
import desktopdefense.input.Controls;
import desktopdefense.rendering.GameRenderer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import javax.swing.SwingUtilities;
import java.awt.*;
import java.awt.image.BufferedImage;
import static org.junit.jupiter.api.Assertions.*;

class GameViewTest {
    @ParameterizedTest
    @CsvSource({"1080,540", "720,720", "1500,500", "1920,1032"})
    void windowedSkyAndCityCoverEvenTheViewportMargins(int width, int height) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var view = new GameView(new Game(GameConfig.load()));
            view.setSize(width, height);
            view.setDesktopMode(false, null);
            view.setBackground(Color.MAGENTA);
            var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            var g = image.createGraphics();
            try { view.paint(g); } finally { g.dispose(); }
            for (int x : new int[]{0, width / 2, width - 1}) {
                for (int y : new int[]{0, height / 2, height - 1})
                    assertNotEquals(Color.MAGENTA.getRGB(), image.getRGB(x, y));
            }
        });
    }

    @ParameterizedTest
    @CsvSource({"1080,540", "1920,1032", "2560,720", "720,540"})
    void bossHealthBarIsCentredOnTheMonitor(int width, int height) {
        var arena = new Game(GameConfig.load()).practiceArena();
        arena.spawnPractice(MonsterType.FINAL_BOSS, FinalBoss.Kind.MAC);
        for (int i = 0; i < Game.BOSS_INTRO_TICKS; i++) arena.step(Controls.NONE);
        var view = new GameView(arena);
        view.setSize(width, height);
        view.setDesktopMode(true, null);
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        try { view.paint(g); } finally { g.dispose(); }
        double unit = Math.min(1, Math.min(width / 1080.0, height / 540.0));
        int y = (int)(39 * Math.min(3 * unit, Math.min(width / 1080.0, height / 540.0))), first = width, last = -1;
        for (int x = 0; x < width; x++) if (image.getRGB(x, y) == 0xffcc344a) {
            first = Math.min(x, first);
            last = x;
        }
        assertEquals(width / 2.0, (first + last) / 2.0, 2);
        assertTrue(last - first > .60 * width && last - first < .65 * width);
    }

    @ParameterizedTest
    @CsvSource({"1080,540", "720,720", "1500,500", "810,405", "1920,1032", "900,1440"})
    void overlayClearsMovingSpritesAndAlignsBottomWithItsHitTargets(int width, int height) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var game = new Game(GameConfig.load());
            var view = new GameView(game);
            view.setSize(width, height);
            view.setDesktopMode(true, null);
            var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            var g = image.createGraphics();
            try {
                double scale = Math.min(width / 1080.0, height / 540.0);
                double left = (width - 1080 * scale) / 2, ground = height;
                double ui = Math.min(1, scale);
                var point = new Point((int)(width / 2.0 - 149 * ui), (int)(height / 2.0 + 22 * scale + 38 * ui));
                view.paint(g);
                assertTrue(GameRenderer.ACTION.contains(view.logical(point)));
                assertEquals(0xff91e7cc, image.getRGB(point.x, point.y));
                assertEquals(1, image.getRGB(1, point.y) >>> 24);
                game.activate();
                view.paint(g);
                assertEquals(1, image.getRGB(point.x, point.y) >>> 24);
                assertEquals(1, image.getRGB(width / 2, (int)(28 * ui)) >>> 24);
                int sole = (int)(left + (game.x() - 5) * scale);
                assertTrue((image.getRGB(sole, height - 1) >>> 24) > 1);
                assertEquals(1, image.getRGB((int)(left + 340 * scale), height - 1) >>> 24);
                int x = (int)(left + (game.x() - 24) * scale), y = (int)(ground - 48 * scale);
                int w = (int)(48 * scale), h = (int)(41 * scale);
                assertTrue(java.util.Arrays.stream(image.getRGB(x, y, w, h, null, 0, w)).anyMatch(rgb -> (rgb >>> 24) > 1));
                for (int i = 0; i < 50; i++) game.step(new Controls(false, true, false, false));
                view.paint(g);
                assertTrue(java.util.Arrays.stream(image.getRGB(x, y, w, h, null, 0, w)).allMatch(rgb -> (rgb >>> 24) == 1));
                view.setDesktopMode(false, null);
                view.paint(g);
                assertEquals(255, image.getRGB(width / 2, height / 2) >>> 24);
            } finally { g.dispose(); }
        });
    }

    @ParameterizedTest
    @CsvSource({"1080,540,391,332", "540,270,196,166", "640,380,232,227", "740,270,296,166"})
    void visibleStartButtonMatchesClickCoordinates(int width, int height, int buttonX, int buttonY) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            var game = new Game(GameConfig.load());
            var view = new GameView(game);
            view.setSize(width, height);
            var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            var g = image.createGraphics();
            try {
                view.paint(g);
                var point = new Point(buttonX, buttonY);
                assertTrue(GameRenderer.ACTION.contains(view.logical(point)));
                int buttonColor = image.getRGB(point.x, point.y);
                assertEquals(new Color(0x91e7cc).getRGB(), buttonColor);
                game.activate();
                view.paint(g);
                assertNotEquals(buttonColor, image.getRGB(point.x, point.y));
            } finally { g.dispose(); }
        });
    }
}
