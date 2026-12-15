package desktopdefense.ui;

import desktopdefense.core.Game;
import desktopdefense.save.SaveData.Checkpoint;
import desktopdefense.core.GameConfig;
import desktopdefense.rendering.GameRenderer;
import desktopdefense.rendering.ShopScreen;
import desktopdefense.filesystem.IconCatalog;
import java.awt.*;
import javax.swing.JPanel;

final class GameView extends JPanel {
    // Windows passes clicks through fully clear layered-window pixels. One alpha step keeps gameplay focused.
    private static final Color ACTIVE_SURFACE = new Color(0, 0, 0, 1);
    private Game game;
    private final GameRenderer renderer;
    private boolean overlay;
    private Rectangle hovered;
    private Game.Mode hoverMode;
    GameView(Game game) {
        this.game = game;
        setFocusable(true);
        renderer = new GameRenderer(game.config());
    }

    void setDesktopMode(boolean overlay, String fallbackReason) {
        this.overlay = overlay;
        setOpaque(!overlay);
        renderer.setDesktopMode(overlay, fallbackReason);
        repaint();
    }

    void skillsTab(Boolean show) { hover(null); renderer.setSkillsTab(show); repaint(); }
    void hover(Rectangle bounds) {
        if (java.util.Objects.equals(bounds, hovered) && hoverMode == game.mode()) return;
        hovered = bounds;
        hoverMode = game.mode();
        setCursor(Cursor.getPredefinedCursor(bounds == null ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR));
        repaint();
    }
    void receipt(String message, boolean success) {
        renderer.setShopReceipt(new ShopScreen.Receipt(message, success, game.effectTime()));
        repaint();
    }
    void setGame(Game active) { game = active; skillsTab(null); }
    void setMuted(boolean muted) { renderer.setMuted(muted); repaint(); }
    void setMusic(boolean music) { renderer.setMusic(music); repaint(); }
    boolean skillsVisible() { return renderer.skillsVisible(game); }

    private double scale() {
        return Math.min(getWidth() / (double) GameConfig.WIDTH, getHeight() / (double) GameConfig.HEIGHT);
    }
    void setIcons(IconCatalog icons) {
        renderer.setIcons(icons);
        repaint();
    }
    void setSaveStatus(Checkpoint saved, String warning) {
        renderer.setSaveStatus(saved, warning);
        repaint();
    }
    double uiScale() {
        boolean shop = game.mode() == Game.Mode.SHOP;
        return Math.min(scale(), overlay && shop ? .85 : 1);
    }

    double uiLeft() {
        var panel = GameRenderer.panelBounds(game.mode());
        if (panel != null) return getWidth() / 2.0 - panel.getCenterX() * uiScale();
        return overlay ? 0 : (getWidth() - GameConfig.WIDTH * uiScale()) / 2;
    }

    double panelDrop() { return Game.HERO_HEIGHT * scale() / 2; }

    double uiTop() {
        var panel = GameRenderer.panelBounds(game.mode());
        if (panel != null) return getHeight() / 2.0 + panelDrop() - panel.getCenterY() * uiScale();
        return overlay ? 0 : (getHeight() - GameConfig.HEIGHT * uiScale()) / 2;
    }

    Point logical(Point p) {
        return new Point((int)Math.floor((p.x - uiLeft()) / uiScale()),
                (int)Math.floor((p.y - uiTop()) / uiScale()));
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        var g = (Graphics2D) graphics.create();
        try {
            if (overlay) {
                // Erase the previous positions, including the margins when the display changes size.
                g.setComposite(AlphaComposite.Src);
                g.setColor(ACTIVE_SURFACE);
                g.fillRect(0, 0, getWidth(), getHeight());
                g.setComposite(AlphaComposite.SrcOver);
            } else {
                renderer.drawBackdrop(g, getWidth(), getHeight());
            }
            var world = (Graphics2D)g.create();
            try {
                double scale = scale();
                // The physics baseline maps to the last row of the usable monitor (or window).
                world.translate((getWidth() - GameConfig.WIDTH * scale) / 2, getHeight() - GameConfig.GROUND * scale);
                world.scale(scale, scale);
                int visibleHeight = (int)Math.ceil(getHeight() / scale);
                world.clipRect(0, GameConfig.GROUND - visibleHeight, GameConfig.WIDTH, visibleHeight);
                renderer.drawWorld(world, game);
            } finally { world.dispose(); }
            g.translate(uiLeft(), uiTop());
            g.scale(uiScale(), uiScale());
            double unit = uiScale();
            renderer.drawInterface(g, game, (int)((getWidth() / 2.0 - uiLeft()) / unit),
                    (int)(-uiTop() / unit), (int)((getHeight() * .5 - uiTop()) / unit),
                    (int)(getWidth() / unit));
            if (hovered != null && game.mode() == hoverMode) GameRenderer.highlight(g, hovered);
        } finally { g.dispose(); }
    }
}
