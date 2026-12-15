package desktopdefense.ui;

import desktopdefense.core.*;
import desktopdefense.audio.GameAudio;
import desktopdefense.audio.SoundCue;
import desktopdefense.input.InputManager;
import desktopdefense.rendering.GameRenderer;
import desktopdefense.rendering.MenuArt;
import desktopdefense.rendering.ShopScreen;
import desktopdefense.rendering.SkillScreen;
import desktopdefense.filesystem.IconCatalog;
import desktopdefense.save.SaveData;
import desktopdefense.save.SaveStore;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.util.List;
import java.io.IOException;
import java.util.concurrent.ExecutionException;

public final class GameWindow {
    private final DisplayHost display;
    private final Game campaign;
    private Game game;
    private final GameAudio audio;
    private boolean muted, campaignMuted;
    private boolean music, campaignMusic;
    private Boolean campaignSkillsTab;
    private final InputManager input = new InputManager();
    private final GameView view;
    private final GameLoop loop;
    private final SaveStore store = SaveStore.forUser();
    private SaveData.Sources sources;
    private SaveData.Checkpoint resume;
    private SwingWorker<IconCatalog, Void> iconLoad;
    private String warning = "";
    private boolean protectOriginal, dirty;

    public GameWindow() {
        SaveData saved = null;
        try { saved = store.load(); }
        catch (IOException ex) {
            protectOriginal = true;
            warning = "이어하기 불가 · " + ex.getMessage();
        }
        campaign = new Game(saved == null ? GameConfig.load() : saved.config());
        game = campaign;
        muted = campaignMuted = saved != null && saved.muted();
        music = campaignMusic = saved != null && saved.music();
        audio = new GameAudio(muted);
        campaign.onSound(audio::play);
        view = new GameView(game);
        view.setMuted(muted);
        view.setMusic(music);
        loop = new GameLoop(this::tick, view::repaint);
        display = new DisplayHost(view, frameEvents(), this::resumeFromDesktop, this::closeGame);
        if (saved != null) {
            sources = saved.sources();
            resume = saved.run();
            if (resume != null) game.chooseHero(resume.hero());
        }
        updateMenu();
    }

    private void updateMenu() { view.setSaveStatus(resume, warning); }

    private void select(Hero hero) {
        game.chooseHero(hero);
        view.repaint();
    }

    private void buy(Upgrade upgrade) {
        int before = game.coreHealth();
        boolean bought = game.buy(upgrade);
        String name = upgrade == game.hero().weapon ? "공격력 강화" : upgrade.title;
        if (!bought) {
            view.receipt(name + "  ·  " + ShopScreen.unavailable(game, upgrade), false);
            return;
        }
        commitProgress();
        String gain = upgrade == Upgrade.REPAIR ? "코어 체력 +" + (game.coreHealth() - before)
                : game.level(upgrade) + "단계 강화";
        view.receipt(name + "  ·  " + gain + "  ·  잔액 " + game.coins() + " 코인", true);
    }

    private void learn(SkillPath path, int rank) {
        boolean learned = rank == game.skillRank() + 1 && game.learn(path);
        if (learned) {
            view.skillsTab(true);
            commitProgress();
        }
        String result = learned ? switch (rank) {
            case ActiveSkill.UNLOCK_RANK -> "[K] " + path.activeName + " 해금";
            case 3 -> "[L] " + path.nodes.get(2) + " 해금";
            default -> path.nodes.get(0) + " 습득";
        } : SkillScreen.requirement(game, path, rank);
        view.receipt(path.title + "  ·  " + result, learned);
    }

    private void chooseNumber(int number) {
        if (game.mode() == Game.Mode.READY) {
            if (number == 1) select(Hero.IAN);
            if (number == 2) select(Hero.LUA);
        } else if (game.mode() == Game.Mode.SHOP) {
            if (view.skillsVisible()) {
                var paths = SkillPath.choices(game.hero());
                if (number <= paths.size()) learn(paths.get(number - 1), Math.min(3, game.skillRank() + 1));
            } else {
                var stock = ShopScreen.stock(game.hero());
                if (number <= stock.size()) buy(stock.get(number - 1));
            }
        }
    }

    private void save() {
        dirty = true;
        if (protectOriginal) return;
        try {
            store.write(new SaveData(SaveData.VERSION, campaign.config(), sources, resume, campaignMuted, campaignMusic));
            dirty = false;
            warning = "";
        } catch (IOException ex) { warning = "자동 저장 실패 · " + ex.getMessage(); }
        updateMenu();
    }

    private void commitProgress() {
        if (game != campaign || game.checkpoint() == null || game.checkpoint() == resume) return;
        resume = game.checkpoint();
        save();
    }

    private void loadSavedIcons() {
        var requested = sources;
        if (requested == null || requested.roots().isEmpty()) return;
        iconLoad = new SwingWorker<>() {
            @Override protected IconCatalog doInBackground() {
                return IconCatalog.scan(requested.paths(), requested.desktopPaths());
            }
            @Override protected void done() {
                if (isCancelled() || sources != requested || !display.isOpen()) return;
                try { view.setIcons(get()); }
                catch (InterruptedException | ExecutionException ex) { view.setIcons(IconCatalog.EMPTY); }
            }
        };
        iconLoad.execute();
    }

    private boolean configureIcons() {
        var dialog = new IconSetup(display.owner(), sources == null ? List.of() : sources.paths());
        var chosen = dialog.choose();
        input.clear();
        if (chosen == null) return false;
        if (iconLoad != null) iconLoad.cancel(true);
        sources = chosen.sources();
        view.setIcons(chosen.icons());
        save();
        return true;
    }

    private void tick() {
        var before = game.mode();
        game.step(input.sample());
        arrangeMusic();
        if (before != game.mode()) view.hover(null);
        if (before != Game.Mode.SHOP && game.mode() == Game.Mode.SHOP) view.skillsTab(null);
        commitProgress();
        if (!game.ticking() && !game.ending()) {
            loop.stop();
        }
    }

    private boolean atMenu() {
        return game.mode() == Game.Mode.READY || game.mode() == Game.Mode.GAME_OVER || game.mode() == Game.Mode.VICTORY;
    }

    private void primaryAction() {
        if (game.ending()) return;
        if (game.practice() && game.finished()) { developerTools(); return; }
        if (atMenu() && resume != null && game.mode() != Game.Mode.VICTORY) continueGame();
        else activate();
    }

    private void continueGame() {
        if (resume == null || !atMenu() || game.mode() == Game.Mode.VICTORY) return;
        input.clear();
        view.skillsTab(null);
        game.restore(resume);
        if (game.ticking()) loop.start();
        view.repaint();
    }

    private void activate() {
        if (game.practice() && game.finished()) { developerTools(); return; }
        if (game.mode() == Game.Mode.PLAYING) return;
        if (game.mode() == Game.Mode.GAME_OVER || game.mode() == Game.Mode.VICTORY) {
            game.returnToTitle();
            input.clear();
            view.repaint();
            return;
        }
        if (atMenu()) {
            if (resume != null || protectOriginal) {
                String[] choices = {"새 게임 시작", "취소"};
                if (JOptionPane.showOptionDialog(display.owner(), "새 게임을 시작해 기존 진행을 교체할까요?", "새 게임",
                        JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE, null, choices, choices[1]) != 0) return;
            }
            if (sources == null && !configureIcons()) return;
            protectOriginal = false;
        }
        if (!game.intermission()) input.clear();
        if (game.mode() != Game.Mode.PAUSED) view.skillsTab(null);
        game.activate();
        commitProgress();
        loop.start();
    }

    private void closeGame() {
        if (dirty && !protectOriginal) {
            save();
            if (dirty && JOptionPane.showConfirmDialog(display.owner(), warning + "\n저장하지 않고 종료할까요?",
                    "저장 실패", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        }
        dispose();
    }

    private void dispose() {
        loop.stop();
        audio.close();
        input.clear();
        if (iconLoad != null) iconLoad.cancel(true);
        display.dispose();
    }

    private void resumeFromDesktop() {
        input.clear();
        if (game.mode() == Game.Mode.PAUSED) activate();
        else view.repaint();
    }

    private void pause(boolean explicit) {
        audio.silence();
        input.clear();
        if (game.ticking() || game.ending()) {
            game.pause();
            loop.stop();
            view.repaint();
        }
        if (display.isOverlay()) display.release();
        else if (explicit) display.minimizeWindow();
    }

    private void developerTools() {
        loop.stop();
        audio.silence();
        input.clear();
        if (!game.practice()) {
            campaignSkillsTab = game.mode() == Game.Mode.SHOP ? view.skillsVisible() : null;
            game = campaign.practiceArena();
            view.setGame(game);
        } else if (game.finished()) game.restoreArena();
        else if (game.mode() == Game.Mode.PAUSED) game.activate();
        var dialog = new DeveloperTools(display.owner(), game);
        dialog.setVisible(true);
        if (!display.isOpen()) return;
        if (dialog.returnToGame()) {
            muted = campaignMuted;
            music = campaignMusic;
            audio.setMuted(muted);
            view.setMuted(muted);
            view.setMusic(music);
            game = campaign;
            view.setGame(game);
            view.skillsTab(campaignSkillsTab);
        } else if (game.mode() == Game.Mode.SHOP) view.skillsTab(null);
        input.clear();
        view.requestFocusInWindow();
        if (game.ticking() || game.ending()) loop.start();
        view.repaint();
    }

    private void toggleSound() {
        muted = !muted;
        audio.setMuted(muted);
        view.setMuted(muted);
        if (!muted) audio.play(SoundCue.COIN);
        if (!game.practice()) {
            campaignMuted = muted;
            if (!protectOriginal) save();
        }
    }

    private void toggleMusic() {
        music = !music;
        view.setMusic(music);
        arrangeMusic();
        if (!game.practice()) {
            campaignMusic = music;
            if (!protectOriginal) save();
        }
    }

    private void arrangeMusic() {
        var track = GameAudio.Music.OFF;
        if (music && !muted && game.ticking()) {
            track = game.intermission() ? GameAudio.Music.BREAK : GameAudio.Music.WAVE;
            for (var enemy : game.enemies()) {
                if (enemy.isBoss()) {
                    track = GameAudio.Music.BOSS;
                    break;
                }
            }
        }
        audio.arrange(track);
    }

    private record Button(Rectangle area, Runnable action) {}

    // Use the same logical bounds for mouse feedback and the actual action, at every display scale.
    private Button buttonAt(Point p) {
        if (game.ending()) return null;
        var mode = game.mode();
        if (game.practice() && game.finished() && mode != Game.Mode.PAUSED)
            return GameRenderer.ACTION.contains(p) ? new Button(GameRenderer.ACTION, this::developerTools) : null;
        if (mode == Game.Mode.READY || mode == Game.Mode.PAUSED) {
            if (GameRenderer.SOUND.contains(p)) return new Button(GameRenderer.SOUND, this::toggleSound);
            if (GameRenderer.MUSIC.contains(p)) return new Button(GameRenderer.MUSIC, this::toggleMusic);
            if (GameRenderer.DISPLAY.contains(p)) return new Button(GameRenderer.DISPLAY, () -> {
                input.clear();
                display.toggle();
            });
        }
        var pauseButton = GameRenderer.pauseButton(mode);
        if (pauseButton != null && pauseButton.contains(p)) return new Button(pauseButton, () -> pause(true));
        if (mode == Game.Mode.READY) {
            for (var hero : Hero.values()) {
                var area = MenuArt.choice(hero);
                if (area.contains(p)) return new Button(area, () -> select(hero));
            }
        }
        if (mode == Game.Mode.SHOP) {
            if (ShopScreen.NEXT.contains(p)) return new Button(ShopScreen.NEXT, this::activate);
            if (SkillScreen.TAB.contains(p)) return new Button(SkillScreen.TAB, () -> view.skillsTab(!view.skillsVisible()));
            if (view.skillsVisible()) {
                for (var path : SkillPath.choices(game.hero())) {
                    for (int rank = 1; rank <= path.nodes.size(); rank++) {
                        var area = SkillScreen.node(path, rank);
                        int selected = rank;
                        if (area.contains(p)) return new Button(area, () -> learn(path, selected));
                    }
                }
            } else {
                for (var up : ShopScreen.stock(game.hero())) {
                    var area = ShopScreen.item(up);
                    if (area.contains(p)) return new Button(area, () -> buy(up));
                }
            }
        } else if (game.intermission()) {
            if (ShopScreen.SKIP.contains(p)) return new Button(ShopScreen.SKIP, this::activate);
        } else if (mode != Game.Mode.PLAYING) {
            if (GameRenderer.ACTION.contains(p)) return new Button(GameRenderer.ACTION, this::activate);
            if (atMenu()) {
                if (GameRenderer.CONTINUE.contains(p) && resume != null && mode != Game.Mode.VICTORY)
                    return new Button(GameRenderer.CONTINUE, this::continueGame);
                if (GameRenderer.QUIT.contains(p)) return new Button(GameRenderer.QUIT, this::closeGame);
                if (GameRenderer.SOURCES.contains(p)) return new Button(GameRenderer.SOURCES, this::configureIcons);
            }
        }
        return null;
    }

    public void open(boolean windowed) {
        view.setBackground(new Color(0x161e2e));
        input.bind(view, this::primaryAction, () -> pause(true));
        view.registerKeyboardAction(e -> toggleSound(), KeyStroke.getKeyStroke(KeyEvent.VK_M, 0, true),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        view.registerKeyboardAction(e -> toggleMusic(), KeyStroke.getKeyStroke(KeyEvent.VK_N, 0, true),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        view.registerKeyboardAction(e -> developerTools(), KeyStroke.getKeyStroke(KeyEvent.VK_P, 0, true),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        // A key release buys exactly once, even if the operating system repeats key-down events.
        for (int number = 1; number <= 7; number++) {
            final int shortcut = number;
            view.registerKeyboardAction(e -> chooseNumber(shortcut), KeyStroke.getKeyStroke(KeyEvent.VK_0 + number, 0, true),
                    JComponent.WHEN_IN_FOCUSED_WINDOW);
        }
        view.registerKeyboardAction(e -> {
            if (game.mode() == Game.Mode.SHOP) view.skillsTab(!view.skillsVisible());
        }, KeyStroke.getKeyStroke(KeyEvent.VK_V, 0, true), JComponent.WHEN_IN_FOCUSED_WINDOW);
        var pointer = new MouseAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                Button button = buttonAt(view.logical(e.getPoint()));
                view.hover(button == null ? null : button.area());
            }
            @Override public void mouseExited(MouseEvent e) { view.hover(null); }
            @Override public void mousePressed(MouseEvent e) {
                if (game.ending() || !SwingUtilities.isLeftMouseButton(e)) return;
                view.hover(null);
                Button button = buttonAt(view.logical(e.getPoint()));
                if (button != null) button.action().run();
            }
        };
        view.addMouseListener(pointer);
        view.addMouseMotionListener(pointer);
        display.showMode(!windowed);
        loadSavedIcons();
    }

    private WindowAdapter frameEvents() {
        return new WindowAdapter() {
            @Override public void windowGainedFocus(WindowEvent e) {
                if (display.isCurrent(e.getWindow()) && !display.isReleased()) view.requestFocusInWindow();
            }
            @Override public void windowLostFocus(WindowEvent e) {
                var window = e.getWindow();
                if (!display.isCurrent(window) || display.isReleased()) return;
                for (Window next = e.getOppositeWindow(); next != null; next = next.getOwner())
                    if (next == window) return;
                // A modal chooser can receive focus before AWT reports its opposite window.
                SwingUtilities.invokeLater(() -> {
                    if (!display.isCurrent(window) || !window.isShowing() || window.isFocused() || display.isReleased()) return;
                    for (var owned : window.getOwnedWindows()) if (owned.isShowing()) return;
                    pause(false);
                });
            }
            @Override public void windowIconified(WindowEvent e) {
                if (display.isCurrent(e.getWindow()) && !display.isReleased()) pause(false);
            }
            @Override public void windowDeiconified(WindowEvent e) { view.repaint(); }
            @Override public void windowClosing(WindowEvent e) {
                if (display.isCurrent(e.getWindow())) closeGame();
            }
            @Override public void windowClosed(WindowEvent e) {
                if (display.isCurrent(e.getWindow())) dispose();
            }
        };
    }
}
