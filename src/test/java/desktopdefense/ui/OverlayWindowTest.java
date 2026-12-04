package desktopdefense.ui;

import desktopdefense.Main;
import desktopdefense.core.Game;
import desktopdefense.core.GameConfig;
import desktopdefense.core.Hero;
import desktopdefense.core.Upgrade;
import desktopdefense.platform.DesktopPlatform;
import desktopdefense.rendering.GameRenderer;
import desktopdefense.rendering.ShopScreen;
import desktopdefense.save.SaveData;
import desktopdefense.save.SaveStore;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import static org.junit.jupiter.api.Assertions.*;

@Tag("desktop")
class OverlayWindowTest extends DesktopWindowFixture {
    private static final String TITLE = "Desktop Defense", RETURN = "Desktop Defense · 게임 복귀";

    private static JFrame showing(String title) {
        return Arrays.stream(Frame.getFrames()).filter(f -> f instanceof JFrame && f.isShowing() && title.equals(f.getTitle()))
                .map(JFrame.class::cast).findFirst().orElse(null);
    }

    private static boolean backgroundVisible(Robot robot, Point sample, Color expected) {
        Color visible = robot.getPixelColor(sample.x, sample.y);
        return Math.abs(expected.getRed() - visible.getRed()) <= 1
                && Math.abs(expected.getGreen() - visible.getGreen()) <= 1
                && Math.abs(expected.getBlue() - visible.getBlue()) <= 1;
    }

    private static Point location(Rectangle area, int x, int y) {
        double worldScale = Math.min(area.width / 1080.0, area.height / 540.0);
        double scale = Math.min(1, worldScale);
        return new Point(area.x + (int)(area.width / 2.0 + (x - 209) * scale),
                area.y + (int)(area.height / 2.0 + 22 * worldScale + (y - 275) * scale));
    }

    private static void key(GameView view, String stroke) {
        view.getActionMap().get(KeyStroke.getKeyStroke(stroke)).actionPerformed(null);
    }

    private static void clickButton(GameView view, Rectangle button) {
        double scale = view.uiScale();
        Point screen = new Point((int)(view.uiLeft() + button.getCenterX() * scale),
                (int)(view.uiTop() + button.getCenterY() * scale));
        view.dispatchEvent(new MouseEvent(view, MouseEvent.MOUSE_PRESSED, System.currentTimeMillis(), 0,
                screen.x, screen.y, 1, false, MouseEvent.BUTTON1));
    }

    private static int[] scene(GameView view) {
        var image = new BufferedImage(540, 270, BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        try {
            g.scale(540.0 / view.getWidth(), 270.0 / view.getHeight());
            view.paint(g);
        } finally { g.dispose(); }
        return image.getRGB(0, 0, 540, 270, null, 0, 540);
    }

    private static void clickReturn(JFrame window, String text) {
        var actions = (JPanel) ((JPanel)window.getContentPane()).getComponent(1);
        Arrays.stream(actions.getComponents()).filter(c -> c instanceof JButton b && b.getText().equals(text))
                .map(JButton.class::cast).findFirst().orElseThrow().doClick();
    }

    private static void disposeGames() {
        for (Window w : Window.getWindows()) {
            if (w instanceof JFrame f && (TITLE.equals(f.getTitle()) || RETURN.equals(f.getTitle()))) f.dispose();
        }
    }

    @Test void defaultLaunchMatchesCapabilityAndExplicitWindowIsAlwaysDecorated() throws Exception {
        try {
            boolean capable = DesktopPlatform.detect().configuration() != null;
            Main.main(new String[0]);
            var automatic = await(() -> showing(TITLE));
            assertEquals(capable, edt(automatic::isUndecorated));
            edt(() -> { automatic.dispose(); return null; });
            Main.main(new String[]{"--windowed"});
            var regular = await(() -> showing(TITLE));
            assertFalse(edt(regular::isUndecorated));
            assertFalse(edt(regular::isAlwaysOnTop));
            assertTrue(edt(() -> regular.getContentPane().isOpaque()));
        } finally { edt(() -> { disposeGames(); return null; }); }
    }

    @Test void iconSelectionStaysWithTheOverlayAndCancelReturnsToTheMenu() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(DesktopPlatform.detect().configuration() != null);
        try {
            Main.main(new String[0]);
            var frame = await(() -> showing(TITLE));
            var view = edt(() -> (GameView)frame.getContentPane());
            SwingUtilities.invokeLater(() -> clickButton(view, GameRenderer.SOURCES));
            var dialog = await(() -> Arrays.stream(frame.getOwnedWindows())
                    .filter(w -> w instanceof IconSetup && w.isShowing()).findFirst().orElse(null));
            assertTrue(edt(frame::isShowing));
            assertNull(edt(() -> showing(RETURN)));
            edt(() -> { dialog.dispatchEvent(new WindowEvent(dialog, WindowEvent.WINDOW_CLOSING)); return null; });
            await(() -> !dialog.isDisplayable() && frame.isFocused() ? true : null);
            edt(() -> { clickButton(view, GameRenderer.DISPLAY); return null; });
            var regular = await(() -> showing(TITLE));
            assertFalse(edt(regular::isUndecorated));
            assertSame(view, edt(regular::getContentPane));
        } finally { edt(() -> { disposeGames(); return null; }); }
    }

    @Test void switchingDisplayAndReturningToTheShopKeepsPurchasesAndWave() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(DesktopPlatform.detect().configuration() != null);
        var config = GameConfig.load();
        var shop = new SaveData.Checkpoint(Hero.LUA, SaveData.Boundary.SHOP, 1, 90, 50, 100,
                config.coreHealth(), 5, 5, 20, Map.of(), null, 0);
        var store = new SaveStore(saves);
        store.write(new SaveData(SaveData.VERSION, config, new SaveData.Sources(List.of(), List.of()), shop));
        try {
            Main.main(new String[]{"--windowed"});
            var regular = await(() -> showing(TITLE));
            var view = edt(() -> (GameView)regular.getContentPane());
            edt(() -> { clickButton(view, GameRenderer.DISPLAY); return null; });
            var overlay = await(() -> showing(TITLE));
            assertTrue(edt(overlay::isUndecorated));
            assertSame(view, edt(overlay::getContentPane));
            var before = edt(() -> {
                clickButton(view, GameRenderer.CONTINUE);
                clickButton(view, ShopScreen.item(Upgrade.JUMP));
                clickButton(view, ShopScreen.item(Upgrade.MAGAZINE));
                var shopScene = scene(view);
                key(view, "pressed ESCAPE");
                return shopScene;
            });
            var recovery = await(() -> showing(RETURN));
            assertEquals(1, store.load().run().level(Upgrade.JUMP));
            assertEquals(1, store.load().run().level(Upgrade.MAGAZINE));
            assertEquals(5, store.load().run().coins());
            edt(() -> { clickReturn(recovery, "게임 복귀"); return null; });
            await(() -> overlay.isShowing() ? true : null);
            assertArrayEquals(before, edt(() -> scene(view)));
            edt(() -> { clickButton(view, ShopScreen.NEXT); return null; });
            var wave = store.load().run();
            assertEquals(SaveData.Boundary.WAVE_START, wave.boundary());
            assertEquals(2, wave.wave());
            assertEquals(1, wave.level(Upgrade.JUMP));
            assertEquals(1, wave.level(Upgrade.MAGAZINE));
            assertEquals(5, wave.coins());
        } finally { edt(() -> { disposeGames(); return null; }); }
    }

    @Test @EnabledOnOs(OS.WINDOWS)
    void compositorShowsLiveBackgroundAndEscReturnsNativeInput() throws Exception {
        var platform = DesktopPlatform.detect();
        org.junit.jupiter.api.Assumptions.assumeTrue(platform.configuration() != null, "No composited display");
        var area = DesktopPlatform.workArea(platform.configuration());
        Point sample = new Point(area.x + 40, area.y + area.height / 2);
        Point startButton = location(area, 60, 313);
        Color first = new Color(0x64439a), second = new Color(0x287e96);
        var clicks = new AtomicInteger();
        var game = new Game(GameConfig.load());
        game.activate();
        new SaveStore(saves).write(new SaveData(SaveData.VERSION, game.config(), SaveData.Sources.of(List.of(), List.of()), game.checkpoint()));
        var robot = new Robot(platform.configuration().getDevice());
        var continuation = location(area, 90, GameRenderer.CONTINUE.y + 12);
        var pointer = MouseInfo.getPointerInfo().getLocation();
        JFrame behind = edt(() -> {
            var f = new JFrame("Desktop Defense · 합성 검사");
            f.setUndecorated(true);
            f.setAlwaysOnTop(true);
            f.getContentPane().setBackground(first);
            f.getContentPane().addMouseListener(new MouseAdapter() {
                @Override public void mousePressed(MouseEvent e) { clicks.incrementAndGet(); }
            });
            f.setBounds(sample.x - 40, sample.y - 30, 80, 60);
            f.setVisible(true);
            f.toFront();
            f.requestFocus();
            return f;
        });
        try {
            await(() -> behind.isFocused() && first.equals(robot.getPixelColor(sample.x, sample.y)) ? true : null);
            robot.setAutoDelay(80);
            robot.mouseMove(sample.x, sample.y);
            robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
            robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
            await(() -> clicks.get() == 1 ? true : null);
            clicks.set(0);
            edt(() -> { behind.setAlwaysOnTop(false); return null; });
            Main.main(new String[0]);
            var frame = await(() -> showing(TITLE));
            var view = edt(() -> (GameView)frame.getContentPane());
            assertTrue(edt(frame::isAlwaysOnTop));
            assertEquals(area, edt(frame::getBounds));
            assertEquals(0, edt(() -> frame.getBackground().getAlpha()));
            await(() -> new Color(0x91e7cc).equals(robot.getPixelColor(startButton.x, startButton.y)) ? true : null);
            robot.mouseMove(continuation.x, continuation.y);
            robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
            robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
            try { await(() -> backgroundVisible(robot, sample, first) ? true : null); }
            catch (AssertionError ex) {
                throw new AssertionError("Background after Continue: " + robot.getPixelColor(sample.x, sample.y)
                        + ", focus=" + edt(view::isFocusOwner) + ", showing=" + edt(frame::isShowing)
                        + ", menu point maps to " + edt(() -> view.logical(new Point(continuation.x-area.x, continuation.y-area.y))), ex);
            }
            double worldScale = Math.min(area.width / 1080.0, area.height / 540.0);
            int bootX = area.x + (int)((area.width - 1080 * worldScale) / 2 + (game.x() + 5) * worldScale);
            await(() -> {
                var sole = robot.getPixelColor(bootX, area.y + area.height - 1);
                return sole.getRed() >= 60 && sole.getRed() <= 75 && sole.getGreen() >= 29
                        && sole.getGreen() <= 40 && sole.getBlue() <= 26 ? true : null;
            });
            edt(() -> { behind.getContentPane().setBackground(second); behind.repaint(); return null; });
            await(() -> backgroundVisible(robot, sample, second) ? true : null);
            // The same background spot must accept clicks only after pausing.
            robot.mouseMove(sample.x, sample.y);
            robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
            robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
            robot.waitForIdle();
            assertEquals(0, clicks.get(), "A combat click reached the desktop");
            await(() -> view.isFocusOwner() ? true : null);
            robot.keyPress(KeyEvent.VK_ESCAPE);
            robot.keyRelease(KeyEvent.VK_ESCAPE);
            var recovery = await(() -> showing(RETURN));
            assertFalse(edt(frame::isShowing));
            assertFalse(edt(recovery::isAlwaysOnTop));
            assertEquals(second, robot.getPixelColor(sample.x, sample.y));
            var frozen = edt(() -> scene(view));
            robot.mouseMove(sample.x, sample.y);
            robot.mousePress(InputEvent.BUTTON1_DOWN_MASK);
            robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK);
            await(() -> clicks.get() == 1 ? true : null);
            assertFalse(edt(frame::isShowing));
            assertArrayEquals(frozen, edt(() -> scene(view)));
            edt(() -> { clickReturn(recovery, "게임 복귀"); return null; });
            await(() -> frame.isShowing() && !recovery.isShowing() && frame.isFocused() ? true : null);
            // A resumed battle has no pause card at the sampled button position.
            await(() -> backgroundVisible(robot, sample, second) ? true : null);
            edt(() -> { key(view, "pressed ESCAPE"); key(view, "released ESCAPE"); return null; });
            await(() -> showing(RETURN));
            edt(() -> { clickReturn(recovery, "일반 창으로 복귀"); return null; });
            var regular = await(() -> showing(TITLE));
            assertFalse(edt(regular::isUndecorated));
            assertSame(view, edt(regular::getContentPane));
            assertFalse(edt(frame::isDisplayable));
            edt(() -> { regular.dispatchEvent(new WindowEvent(regular, WindowEvent.WINDOW_CLOSING)); return null; });
            await(() -> !regular.isDisplayable() && !recovery.isDisplayable() ? true : null);
        } finally {
            edt(() -> { disposeGames(); behind.dispose(); return null; });
            var end = MouseInfo.getPointerInfo().getLocation();
            if (end.equals(sample) || end.equals(continuation)) robot.mouseMove(pointer.x, pointer.y);
        }
    }
}
