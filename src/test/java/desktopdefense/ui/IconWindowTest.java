package desktopdefense.ui;

import desktopdefense.Main;
import desktopdefense.core.*;
import desktopdefense.filesystem.IconCatalog;
import desktopdefense.rendering.GameRenderer;
import desktopdefense.rendering.MenuArt;
import desktopdefense.rendering.ShopScreen;
import desktopdefense.rendering.SkillScreen;
import desktopdefense.save.SaveData;
import desktopdefense.save.SaveStore;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import javax.swing.*;
import javax.swing.filechooser.FileSystemView;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.Arrays;
import java.util.stream.Stream;
import static org.junit.jupiter.api.Assertions.*;

/** Run with desktopTest. Swing events target this game's components, regardless of foreground app. */
@Tag("desktop")
class IconWindowTest extends DesktopWindowFixture {
    @TempDir Path fixture;
    @Test void soundButtonAndMKeyPersistAcrossNativeRelaunch() throws Exception {
        JFrame first = openGame();
        try {
            var view = edt(() -> (GameView)first.getContentPane());
            edt(() -> {
                click(view, GameRenderer.MUSIC);
                click(view, GameRenderer.SOUND);
                return null;
            });
            await(() -> {
                try {
                    var settings = new SaveStore(saves).load();
                    return settings != null && settings.muted() && settings.music() ? true : null;
                } catch (java.io.IOException e) { throw new AssertionError(e); }
            });
        } finally { edt(() -> { first.dispose(); return null; }); }
        JFrame second = openGame();
        try {
            var view = edt(() -> (GameView)second.getContentPane());
            edt(() -> { view.getActionForKeyStroke(KeyStroke.getKeyStroke("released M")).actionPerformed(null); return null; });
            assertFalse(new SaveStore(saves).load().muted());
            assertTrue(new SaveStore(saves).load().music());
            edt(() -> { shortcut(view, "N"); return null; });
            assertFalse(new SaveStore(saves).load().music());
        } finally { edt(() -> { second.dispose(); return null; }); }
    }
    @Test void pOpensTestToolsAndReturnsToTheSameCampaignShop() throws Exception {
        var config = GameConfig.load();
        var run = new SaveData.Checkpoint(Hero.LUA, SaveData.Boundary.SHOP, 5, 85, 50,
                100,100,24,24,20,java.util.Map.of(),null,0);
        var store = new SaveStore(saves);
        var saved = new SaveData(SaveData.VERSION, config, new SaveData.Sources(java.util.List.of(), java.util.List.of()),run);
        store.write(saved);
        JFrame frame = openGame();
        try {
            var view = edt(() -> (GameView)frame.getContentPane());
            edt(() -> { click(view, GameRenderer.CONTINUE); return null; });
            var panel = openTestPanel(view);
            edt(() -> {
                toolButton(panel, "코인 +500").doClick();
                toolButton(panel, "스킬 포인트 +1").doClick();
                assertTrue(tree(panel).anyMatch(c -> c instanceof JLabel l && l.getText().contains("585 Coin")
                        && l.getText().contains("포인트 2")));
                toolButton(panel, "macOS · 쌍면 항해사").doClick();
                return null;
            });
            await(() -> logicalColor(view, 540, 39).equals(new Color(0xcc344a)) ? true : null);
            var again = openTestPanel(view);
            edt(() -> { toolButton(again, "일반 플레이로 복귀").doClick(); return null; });
            await(() -> logicalColor(view, ShopScreen.NEXT.x + 3, ShopScreen.NEXT.y + 3)
                    .equals(new Color(0x91e7cc)) ? true : null);
            assertEquals(saved, store.load());
        } finally { edt(() -> { frame.dispose(); return null; }); }
    }

    private static JButton toolButton(JDialog dialog, String name) {
        return tree(dialog).filter(c -> c instanceof JButton b && name.equals(b.getText()))
                .map(JButton.class::cast).findFirst().orElseThrow();
    }

    @Test void quickTrialAndMixedGroupNeverReplaceSavedCampaign() throws Exception {
        var store = new SaveStore(saves);
        var saved = new SaveData(SaveData.VERSION, GameConfig.load(), null,
                new SaveData.Checkpoint(Hero.IAN, SaveData.Boundary.WAVE_START, 2, 35, 0, 100, 100,
                        5, 5, 12, java.util.Map.of(), null, 0), true, false);
        store.write(saved);
        JFrame frame = openGame();
        try {
            var view = edt(() -> (GameView)frame.getContentPane());
            var tools = openTestPanel(view);
            edt(() -> {
                toolButton(tools, "화염검  ·  고대화염검").doClick();
                assertTrue(tree(tools).anyMatch(c -> c instanceof JLabel l && l.getText().contains("화염검 3단계")));
                toolButton(tools, "혼합 무리").doClick();
                return null;
            });
            edt(() -> { shortcut(view, "N"); return null; });
            var again = openTestPanel(view);
            edt(() -> {
                assertTrue(tree(again).anyMatch(c -> c instanceof JLabel l && l.getText().contains("남은 적 4")));
                toolButton(again, "일반 플레이로 복귀").doClick();
                return null;
            });
            edt(() -> null);
            assertEquals(saved, store.load());
        } finally { edt(() -> { frame.dispose(); return null; }); }
    }

    private static DeveloperTools openTestPanel(GameView view) throws Exception {
        SwingUtilities.invokeLater(() -> view.getActionForKeyStroke(KeyStroke.getKeyStroke("released P")).actionPerformed(null));
        return await(() -> Arrays.stream(Window.getWindows()).filter(w -> w instanceof DeveloperTools && w.isShowing())
                .map(DeveloperTools.class::cast).findFirst().orElse(null));
    }

    @Test void packagedGameRestoresRankTwoAndShowsCooldownAfterTappingK() throws Exception {
        var start = new SaveData.Checkpoint(Hero.LUA, SaveData.Boundary.WAVE_START, 8, 0, 0, 100, 100,
                0, 0, 0, java.util.Map.of(), SkillPath.ROCKET, 2);
        new SaveStore(saves).write(new SaveData(SaveData.VERSION, GameConfig.load(), null, start));
        JFrame frame = openGame();
        try {
            var view = edt(() -> (GameView)frame.getContentPane());
            edt(() -> { click(view, GameRenderer.CONTINUE); return null; });
            // The dock is now above the combat lane, leaving the hero visible at centre.
            var chip = new Rectangle(520, 351, 40, 52);
            await(() -> Arrays.stream(regionPixels(view, chip)).anyMatch(rgb -> rgb == 0xff91e7cc) ? true : null);
            edt(() -> {
                view.getActionForKeyStroke(KeyStroke.getKeyStroke("pressed K")).actionPerformed(null);
                view.getActionForKeyStroke(KeyStroke.getKeyStroke("released K")).actionPerformed(null);
                return null;
            });
            await(() -> Arrays.stream(regionPixels(view, chip)).anyMatch(rgb -> rgb == 0xffb1c2d1) ? true : null);
        } finally { edt(() -> { frame.dispose(); return null; }); }
    }

    @Test void packagedGameFinishesCoreCollapseBeforeAcceptingResultInput() throws Exception {
        var config = new GameConfig(.32, 48, 54, 320, 2, 100, 8);
        var start = new SaveData.Checkpoint(Hero.IAN, SaveData.Boundary.WAVE_START, 1, 0, 0, 100, 1, 0, 0,
                0, java.util.Map.of(), null, 0, new SaveData.PlayerPosition(1045, GameConfig.GROUND, 0, -1, 0, false));
        new SaveStore(saves).write(new SaveData(SaveData.VERSION, config,
                new SaveData.Sources(java.util.List.of(), java.util.List.of()), start));
        JFrame frame = openGame();
        try {
            var view = edt(() -> (GameView)frame.getContentPane());
            edt(() -> { click(view, GameRenderer.CONTINUE); return null; });
            Color hud = new Color(0x1d283d), defeatTrim = new Color(0xff998d);
            await(() -> logicalColor(view, 15, 14).equals(hud) ? true : null);
            await(() -> logicalColor(view, 15, 14).equals(hud) ? null : true);
            edt(() -> {
                assertNotEquals(defeatTrim, logicalColor(view, 63, 185));
                click(view, GameRenderer.ACTION);
                view.getActionMap().get(KeyStroke.getKeyStroke("pressed ENTER")).actionPerformed(null);
                view.getActionMap().get(KeyStroke.getKeyStroke("released ENTER")).actionPerformed(null);
                return null;
            });
            await(() -> logicalColor(view, 63, 185).equals(defeatTrim) ? true : null);
            edt(() -> { click(view, GameRenderer.ACTION); return null; });
            assertEquals(new Color(0x91e7cc), edt(() -> logicalColor(view, 57, 301)));
        } finally { edt(() -> { frame.dispose(); return null; }); }
    }

    @Test void packagedGameCanBuyAndKeepShoppingIntoTheSecondWave() throws Exception {
        JFrame frame = openGame();
        try {
            var view = edt(() -> (GameView) frame.getContentPane());
            edt(() -> { click(view, MenuArt.choice(Hero.LUA)); return null; });
            edt(() -> { click(view, GameRenderer.ACTION); return null; });
            var setup = await(IconWindowTest::dialog);
            edt(() -> {
                tree(setup).filter(c -> c instanceof JButton b && b.getText().equals("기본 아이콘 사용"))
                        .map(JButton.class::cast).findFirst().orElseThrow().doClick();
                return null;
            });
            // The modal chooser can dispose before the start action clears input and starts the clock.
            await(() -> !setup.isDisplayable() && view.isFocusOwner()
                    && logicalColor(view, 15, 14).equals(new Color(0x1d283d)) ? true : null);
            edt(() -> {
                assertNotNull(view.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(KeyStroke.getKeyStroke("pressed K")));
                view.getActionMap().get(KeyStroke.getKeyStroke("pressed J")).actionPerformed(null);
                return null;
            });
            var next = ShopScreen.NEXT;
            var mint = new Color(0x91e7cc);
            await(() -> logicalColor(view, ShopScreen.SKIP.x + 3, ShopScreen.SKIP.y + 3)
                    .equals(new Color(0x303e56)) ? true : null, 550);
            var cleared = new SaveStore(saves).load().run();
            assertEquals(SaveData.Boundary.INTERMISSION, cleared.boundary());
            assertEquals(Hero.LUA, cleared.hero());
            assertEquals(50, cleared.coins());
            assertNotEquals(mint, edt(() -> logicalColor(view, next.x + 3, next.y + 3)));
            edt(() -> {
                view.getActionMap().get(KeyStroke.getKeyStroke("pressed D")).actionPerformed(null);
                return null;
            });
            await(() -> {
                if (logicalColor(view, next.x + 3, next.y + 3).equals(mint)) return true;
                view.getActionMap().get(KeyStroke.getKeyStroke("pressed B")).actionPerformed(null);
                view.getActionMap().get(KeyStroke.getKeyStroke("released B")).actionPerformed(null);
                return null;
            });
            edt(() -> { view.getActionMap().get(KeyStroke.getKeyStroke("released D")).actionPerformed(null); return null; });
            var booster = ShopScreen.item(Upgrade.JUMP);
            var before = edt(() -> regionPixels(view, booster));
            edt(() -> { click(view, booster); return null; });
            await(() -> Arrays.equals(before, regionPixels(view, booster)) ? null : true);
            var purchased = new SaveStore(saves).load().run();
            assertEquals(1, purchased.level(Upgrade.JUMP));
            assertEquals(5, purchased.coins());
            edt(() -> { frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING)); return null; });
        } finally { edt(() -> { frame.dispose(); return null; }); }

        JFrame reopened = openGame();
        try {
            var view = edt(() -> (GameView) reopened.getContentPane());
            var next = ShopScreen.NEXT;
            var mint = new Color(0x91e7cc);
            edt(() -> { click(view, GameRenderer.CONTINUE); return null; });
            await(() -> logicalColor(view, next.x + 3, next.y + 3).equals(mint) ? true : null);
            await(() -> {
                try { return new SaveStore(saves).load().run().wave() == 2 ? true : null; }
                catch (java.io.IOException ex) { throw new java.io.UncheckedIOException(ex); }
            }, 360);
            assertEquals(mint, edt(() -> logicalColor(view, next.x + 3, next.y + 3)));
            edt(() -> { click(view, next); return null; });
            await(() -> logicalColor(view, next.x + 3, next.y + 3).equals(mint) ? null : true);
            var wave = new SaveStore(saves).load().run();
            assertEquals(SaveData.Boundary.WAVE_START, wave.boundary());
            assertEquals(2, wave.wave());
            assertEquals(Hero.LUA, wave.hero());
            assertEquals(5, wave.coins());
            int[] start = edt(() -> spawnLane(view));
            await(() -> Arrays.equals(start, spawnLane(view)) ? null : true);
            edt(() -> { tapSpace(view); return null; });
            await(() -> heroAbove(view, (int)wave.position().x(), 387) ? true : null);
            edt(() -> { tapSpace(view); return null; });
            await(() -> heroAbove(view, (int)wave.position().x(), 332) ? true : null);
        } finally { edt(() -> { reopened.dispose(); return null; }); }
    }

    private static void tapSpace(GameView view) {
        view.getActionMap().get(KeyStroke.getKeyStroke("pressed SPACE")).actionPerformed(null);
        view.getActionMap().get(KeyStroke.getKeyStroke("released SPACE")).actionPerformed(null);
    }

    private static boolean heroAbove(GameView view, int x, int threshold) {
        // Sample Lua's blond hair at her starting x, in logical scene coordinates.
        return Arrays.stream(worldPixels(view, new Rectangle(x - 25, 280, 50, threshold - 280)))
                .anyMatch(pixel -> pixel == 0xfffde48c);
    }

    private static int[] regionPixels(GameView view, Rectangle rect) {
        double scale = Math.min(view.getWidth() / 1080.0, view.getHeight() / 540.0);
        int x = (int) (view.uiLeft() + rect.x * scale);
        int y = (int) (view.uiTop() + rect.y * scale);
        int w = (int) (rect.width * scale), h = (int) (rect.height * scale);
        return paint(view).getRGB(x, y, w, h, null, 0, w);
    }

    private static Color logicalColor(GameView view, int x, int y) {
        double scale = Math.min(view.getWidth() / 1080.0, view.getHeight() / 540.0);
        int px = (int) (view.uiLeft() + (x + .5) * scale);
        int py = (int) (view.uiTop() + (y + .5) * scale);
        if (!view.contains(px, py)) return Color.BLACK;
        return new Color(paint(view).getRGB(px, py));
    }

    private static Stream<Component> tree(Component c) {
        return c instanceof Container box ? Stream.concat(Stream.of(c),
                Arrays.stream(box.getComponents()).flatMap(IconWindowTest::tree)) : Stream.of(c);
    }

    private static IconSetup dialog() {
        return Arrays.stream(Window.getWindows()).filter(w -> w instanceof IconSetup && w.isShowing())
                .map(IconSetup.class::cast).findFirst().orElse(null);
    }

    private static JFrame openGame() throws Exception {
        Main.main(new String[]{"--windowed"});
        return await(() -> Arrays.stream(Frame.getFrames())
                .filter(f -> f.isShowing() && f.getTitle().equals("Desktop Defense")).map(JFrame.class::cast)
                .findFirst().orElse(null));
    }

    @ParameterizedTest
    @EnumSource(Hero.class)
    void damagePurchaseMovesFromPortraitToFormerSpeedSlot(Hero hero) throws Exception {
        var config = GameConfig.load();
        var saved = new SaveData.Checkpoint(hero, SaveData.Boundary.SHOP, 1, 90, 50, 100,
                config.coreHealth(), 5, 5, 20, java.util.Map.of(Upgrade.SPEED, 1), null, 0);
        var store = new SaveStore(saves);
        store.write(new SaveData(SaveData.VERSION, config, new SaveData.Sources(java.util.List.of(), java.util.List.of()), saved));
        JFrame frame = openGame();
        try {
            var view = edt(() -> (GameView)frame.getContentPane());
            edt(() -> {
                click(view, GameRenderer.CONTINUE);
                click(view, new Rectangle(115, hero == Hero.IAN ? 355 : 263, 220, 34));
                return null;
            });
            assertEquals(90, edt(() -> store.load().run().coins()));
            edt(() -> { click(view, new Rectangle(360, 229, 303, 84)); return null; });
            var bought = edt(() -> store.load().run());
            assertEquals(90 - hero.weapon.cost(0), bought.coins());
            assertEquals(1, bought.level(hero.weapon));
            var game = new Game(config);
            game.restore(bought);
            assertFalse(game.buy(Upgrade.SPEED));
            assertEquals(276, game.moveSpeed());
        } finally { edt(() -> { frame.dispose(); return null; }); }
    }

    @Test void bossShopOffersSkillsAndPersistsTheSelectedNodeThroughNextWave() throws Exception {
        var saved = new SaveData.Checkpoint(Hero.LUA, SaveData.Boundary.SHOP, 5, 25, 50, 100, 100, 12, 12, 30,
                java.util.Map.of(), null, 0);
        new SaveStore(saves).write(new SaveData(SaveData.VERSION, GameConfig.load(),
                new SaveData.Sources(java.util.List.of(), java.util.List.of()), saved));
        JFrame frame = openGame();
        try {
            var view = edt(() -> (GameView)frame.getContentPane());
            edt(() -> { click(view, GameRenderer.CONTINUE); return null; });
            edt(() -> { click(view, SkillScreen.node(SkillPath.ROCKET, 1)); return null; });
            edt(() -> null);
            var learned = new SaveStore(saves).load().run();
            assertEquals(SkillPath.ROCKET, learned.path());
            assertEquals(1, learned.skillRank());
            assertEquals(25, learned.coins());
            edt(() -> { click(view, SkillScreen.TAB); return null; });
            edt(() -> { click(view, ShopScreen.NEXT); return null; });
            edt(() -> null);
            var next = new SaveStore(saves).load().run();
            assertEquals(6, next.wave());
            assertEquals(SkillPath.ROCKET, next.path());
        } finally { edt(() -> { frame.dispose(); return null; }); }
    }

    @Test void shopKeysSelectOnePathAndKeepOnlyPaidPurchasesAfterRelaunch() throws Exception {
        var saved = new SaveData.Checkpoint(Hero.LUA, SaveData.Boundary.SHOP, 7, 70, 50, 100, 100, 12, 12, 30,
                java.util.Map.of(), null, 0);
        var store = new SaveStore(saves);
        store.write(new SaveData(SaveData.VERSION, GameConfig.load(),
                new SaveData.Sources(java.util.List.of(), java.util.List.of()), saved));
        JFrame frame = openGame();
        try {
            var view = edt(() -> (GameView)frame.getContentPane());
            edt(() -> { click(view, GameRenderer.CONTINUE); return null; });
            edt(() -> {
                assertTrue(view.skillsVisible());
                shortcut(view, "2");
                shortcut(view, "1"); // Cannot spend the other point on the excluded path.
                assertEquals(1, store.load().run().skillRank());
                shortcut(view, "2");
                shortcut(view, "V");
                assertFalse(view.skillsVisible());
                shortcut(view, "7");
                shortcut(view, "7"); // Second magazine is unaffordable.
                shortcut(view, "3");
                return null;
            });
            var bought = store.load().run();
            assertEquals(SkillPath.ROCKET, bought.path());
            assertEquals(2, bought.skillRank());
            assertEquals(1, bought.level(Upgrade.MAGAZINE));
            assertEquals(1, bought.level(Upgrade.SHOT));
            assertEquals(0, bought.coins());
        } finally { edt(() -> { frame.dispose(); return null; }); }

        JFrame reopened = openGame();
        try {
            var view = edt(() -> (GameView)reopened.getContentPane());
            edt(() -> { click(view, GameRenderer.CONTINUE); return null; });
            edt(() -> {
                assertFalse(view.skillsVisible());
                click(view, ShopScreen.NEXT);
                return null;
            });
            edt(() -> null);
            var next = store.load().run();
            assertEquals(8, next.wave());
            assertEquals(2, next.skillRank());
            assertEquals(1, next.level(Upgrade.MAGAZINE));
            assertEquals(1, next.level(Upgrade.SHOT));
        } finally { edt(() -> { reopened.dispose(); return null; }); }
    }

    private static void shortcut(GameView view, String key) {
        view.getActionForKeyStroke(KeyStroke.getKeyStroke("released " + key)).actionPerformed(null);
    }

    @Test void newGameRequiresConfirmationBeforeReplacingSavedProgress() throws Exception {
        var stored = new SaveData(SaveData.VERSION, GameConfig.load(), new SaveData.Sources(java.util.List.of(), java.util.List.of()),
                new SaveData.Checkpoint(Hero.IAN, SaveData.Boundary.WAVE_START, 2, 5, 0, 80, 70, 5, 5, 35,
                        java.util.Map.of(Upgrade.JUMP, 1), null, 0));
        new SaveStore(saves).write(stored);
        JFrame frame = openGame();
        try {
            var view = edt(() -> (GameView) frame.getContentPane());
            for (String choice : new String[]{"취소", "새 게임 시작"}) {
                edt(() -> { click(view, GameRenderer.ACTION); return null; });
                var button = await(() -> Arrays.stream(Window.getWindows())
                        .filter(w -> w instanceof JDialog d && d.isShowing() && d.getTitle().equals("새 게임"))
                        .flatMap(IconWindowTest::tree).filter(c -> c instanceof JButton b && choice.equals(b.getText()))
                        .map(JButton.class::cast).findFirst().orElse(null));
                edt(() -> { button.doClick(); return null; });
                edt(() -> null); // Let the modal event loop return to the original action.
                var data = new SaveStore(saves).load();
                if (choice.equals("취소")) assertEquals(stored, data);
                else {
                    assertEquals(1, data.run().wave());
                    assertEquals(0, data.run().coins());
                    assertEquals(0, data.run().level(Upgrade.JUMP));
                    assertEquals(stored.sources(), data.sources());
                }
            }
        } finally { edt(() -> { frame.dispose(); return null; }); }
    }

    @Test void firstStartCanCancelAndThenPlayWithoutSelectingFiles() throws Exception {
        JFrame frame = openGame();
        try {
            var view = edt(() -> (GameView) frame.getContentPane());
            edt(() -> { click(view, GameRenderer.ACTION); return null; });
            var first = await(IconWindowTest::dialog);
            edt(() -> { first.dispose(); return null; });
            edt(() -> { click(view, GameRenderer.ACTION); return null; });
            var second = await(IconWindowTest::dialog);
            edt(() -> {
                tree(second).filter(c -> c instanceof JButton b && b.getText().equals("기본 아이콘 사용"))
                        .map(JButton.class::cast).findFirst().orElseThrow().doClick();
                return null;
            });
            await(() -> !second.isDisplayable() ? true : null);
            int[] start = edt(() -> spawnLane(view));
            await(() -> Arrays.equals(start, spawnLane(view)) ? null : true);
        } finally { edt(() -> { frame.dispose(); return null; }); }
    }

    private static void click(GameView view, Rectangle logical) {
        SwingUtilities.invokeLater(() -> {
            double scale = view.uiScale();
            int x = (int)(view.uiLeft() + logical.getCenterX() * scale);
            int y = (int)(view.uiTop() + logical.getCenterY() * scale);
            view.dispatchEvent(new MouseEvent(view, MouseEvent.MOUSE_PRESSED,
                    System.currentTimeMillis(), 0, x, y, 1, false, MouseEvent.BUTTON1));
        });
    }

    private static BufferedImage paint(GameView view) {
        var image = new BufferedImage(view.getWidth(), view.getHeight(), BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        try { view.paint(g); } finally { g.dispose(); }
        return image;
    }

    private static int[] spawnLane(GameView view) {
        return worldPixels(view, new Rectangle(0, 428, 300, 52));
    }

    private static int[] worldPixels(GameView view, Rectangle rect) {
        double scale = Math.min(view.getWidth() / 1080.0, view.getHeight() / 540.0);
        int x = (int)((view.getWidth() - 1080 * scale) / 2 + rect.x * scale);
        int y = (int)(view.getHeight() - (GameConfig.GROUND - rect.y) * scale);
        int w = (int)(rect.width * scale), h = (int)(rect.height * scale);
        return paint(view).getRGB(x, y, w, h, null, 0, w);
    }

    @Test void selectedShellIconReachesStartPreviewAndCombat() throws Exception {
        Path file = Files.writeString(fixture.resolve("sample.txt"), "icon fixture");
        var shell = FileSystemView.getFileSystemView().getSystemIcon(file.toFile(), 64, 64);
        assertNotNull(shell);
        assertTrue(shell.getIconWidth() > 0 && shell.getIconHeight() > 0);
        var icons = IconCatalog.scan(java.util.List.of(fixture));
        assertEquals(64, Math.max(icons.forMonster(1).getWidth(), icons.forMonster(1).getHeight()));
        JFrame frame = openGame();
        try {
            GameView view = edt(() -> (GameView) frame.getContentPane());
            edt(() -> { click(view, GameRenderer.SOURCES); return null; });
            var setup = await(IconWindowTest::dialog);
            var custom = await(() -> tree(setup).filter(c -> c instanceof JTextField f && f.isEditable() && f.isEnabled())
                    .map(JTextField.class::cast).findFirst().orElse(null));
            edt(() -> {
                custom.setText(fixture.toString());
                setup.getRootPane().getDefaultButton().doClick();
                return null;
            });
            await(() -> !setup.isDisplayable() ? true : null);
            var settings = new SaveStore(saves).load();
            assertEquals(java.util.List.of(fixture), settings.sources().paths());
            assertNull(settings.run());
            edt(() -> {
                var expected = new GameView(new Game(GameConfig.load()));
                expected.setSize(view.getSize());
                expected.setBackground(view.getBackground());
                expected.setIcons(icons);
                assertArrayEquals(spawnLane(expected), spawnLane(view));
                assertArrayEquals(regionPixels(expected, GameRenderer.SOURCES), regionPixels(view, GameRenderer.SOURCES));
                click(view, GameRenderer.ACTION);
                return null;
            });
            // The mint start button vanishes once the loop begins.
            await(() -> {
                double scale = Math.min(view.getWidth() / 1080.0, view.getHeight() / 540.0);
                int x = (int) (view.uiLeft() + 60 * scale);
                int y = (int) (view.uiTop() + 315 * scale);
                return paint(view).getRGB(x, y) != new Color(0x91e7cc).getRGB() ? true : null;
            });
            // In combat only the moving body in the spawn lane should change when its image is swapped.
            int[] firstFrame = edt(() -> spawnLane(view));
            await(() -> Arrays.equals(firstFrame, spawnLane(view)) ? null : true);
            edt(() -> {
                int[] live = spawnLane(view);
                view.setIcons(IconCatalog.EMPTY);
                assertFalse(Arrays.equals(live, spawnLane(view)));
                return null;
            });
            assertEquals("icon fixture", Files.readString(file));
        } finally { edt(() -> { frame.dispose(); return null; }); }

        JFrame reopened = openGame();
        try {
            var view = edt(() -> (GameView) reopened.getContentPane());
            int[] preview = edt(() -> {
                var expected = new GameView(new Game(GameConfig.load()));
                expected.setSize(view.getSize());
                expected.setIcons(icons);
                return spawnLane(expected);
            });
            await(() -> Arrays.equals(preview, spawnLane(view)) ? true : null);
        } finally { edt(() -> { reopened.dispose(); return null; }); }
    }
}
