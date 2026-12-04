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
        audio = new GameAudio(muted);
        campaign.onSound(audio::play);
        view = new GameView(game);
        view.setMuted(muted);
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

    private void save() {
        dirty = true;
        if (protectOriginal) return;
        try {
            store.write(new SaveData(SaveData.VERSION, campaign.config(), sources, resume, campaignMuted));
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
            audio.setMuted(muted);
            view.setMuted(muted);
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

    public void open(boolean windowed) {
        view.setBackground(new Color(0x161e2e));
        input.bind(view, this::primaryAction, () -> pause(true));
        view.registerKeyboardAction(e -> toggleSound(), KeyStroke.getKeyStroke(KeyEvent.VK_M, 0, true),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        view.registerKeyboardAction(e -> developerTools(), KeyStroke.getKeyStroke(KeyEvent.VK_P, 0, true),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        view.registerKeyboardAction(e -> select(Hero.IAN), KeyStroke.getKeyStroke(KeyEvent.VK_1, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        view.registerKeyboardAction(e -> select(Hero.LUA), KeyStroke.getKeyStroke(KeyEvent.VK_2, 0), JComponent.WHEN_IN_FOCUSED_WINDOW);
        view.addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                if (game.ending() || !SwingUtilities.isLeftMouseButton(e)) return;
                Point p = view.logical(e.getPoint());
                if ((game.mode() == Game.Mode.READY || game.mode() == Game.Mode.PAUSED)
                        && GameRenderer.SOUND.contains(p)) { toggleSound(); return; }
                if (game.practice() && game.finished()) { developerTools(); return; }
                if ((game.mode() == Game.Mode.READY || game.mode() == Game.Mode.PAUSED)
                        && GameRenderer.DISPLAY.contains(p)) {
                    input.clear();
                    display.toggle();
                    return;
                }
                var pauseButton = GameRenderer.pauseButton(game.mode());
                if (pauseButton != null && pauseButton.contains(p)) { pause(true); return; }
                if (game.mode() == Game.Mode.READY) {
                    for (var hero : Hero.values()) {
                        if (MenuArt.choice(hero).contains(p)) { select(hero); return; }
                    }
                }
                if (game.mode() == Game.Mode.SHOP) {
                    if (ShopScreen.NEXT.contains(p)) activate();
                    else if (SkillScreen.TAB.contains(p)) view.skillsTab(!view.skillsVisible());
                    else if (view.skillsVisible()) {
                        int next = game.skillRank() + 1;
                        for (var path : SkillPath.choices(game.hero())) {
                            if (next <= 3 && SkillScreen.node(path, next).contains(p) && game.learn(path)) {
                                view.skillsTab(true);
                                commitProgress();
                                break;
                            }
                        }
                    } else for (var up : Upgrade.values()) {
                        if (game.hero().uses(up) && ShopScreen.item(up).contains(p) && game.buy(up)) commitProgress();
                    }
                } else if (game.intermission()) {
                    if (ShopScreen.SKIP.contains(p)) activate();
                } else if (game.mode() != Game.Mode.PLAYING && GameRenderer.ACTION.contains(p)) activate();
                else if (atMenu() && GameRenderer.CONTINUE.contains(p)) continueGame();
                else if (atMenu() && GameRenderer.QUIT.contains(p)) closeGame();
                else if (atMenu() && GameRenderer.SOURCES.contains(p)) configureIcons();
            }
        });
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
