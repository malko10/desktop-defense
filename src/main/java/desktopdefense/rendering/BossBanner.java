package desktopdefense.rendering;

import desktopdefense.core.Game;
import java.awt.*;
import static desktopdefense.rendering.PixelUi.*;

/** Coordinates are relative to the physical top/centre of the viewport, including wide overlays. */
final class BossBanner {
    private static final Color BRASS = new Color(0xb88036), SHINE = new Color(0xffe3a0),
            BLOOD = new Color(0xcc344a), RUBY = new Color(0xf56566), TROUGH = new Color(0x421c31);
    private static Color accent(Game.Enemy e) {
        if (e.finalBoss() == null) return GOLD;
        return switch (e.finalBoss().kind) {
            case WINDOWS -> new Color(0x79dbff);
            case LINUX -> new Color(0x8aefd9);
            case MAC -> new Color(0xb6aaff);
            case GENERIC -> new Color(0xf397a4);
        };
    }

    static void health(Graphics2D g, Game.Enemy e, int cx, int top, int viewportWidth) {
        int w = Math.max(346, (int)(viewportWidth * .64)), x = cx - w / 2, y = top + 25;
        Color accent = accent(e);
        rect(g, x + 4, y - 4, w - 8, 26, EDGE);
        rect(g, x, y, w, 18, EDGE);
        rect(g, x + 4, y - 1, w - 8, 20, BRASS);
        rect(g, x + 8, y, w - 16, 2, SHINE);
        rect(g, x + 9, y + 3, w - 18, 13, TROUGH);
        int inner = w - 22, fill = (int)Math.ceil(inner * Math.clamp((double)e.health() / e.maxHealth(), 0, 1));
        rect(g, x + 11, y + 5, (int)Math.ceil(inner * e.trailingHealth() / e.maxHealth()), 9, SHINE);
        rect(g, x + 11, y + 5, fill, 9, BLOOD);
        rect(g, x + 11, y + 5, fill, 3, RUBY);
        rect(g, x + 11, y + 5, fill, 1, new Color(0xffa081));
        int phases = e.finalBoss() == null ? 2 : 3;
        for (int i = 1; i < phases; i++)
            rect(g, x + 11 + inner * i / phases, y + 4, 2, 12, TROUGH);
        for (int end : new int[]{x + 3,x + w - 7}) {
            rect(g, end, y - 5, 4, 28, BRASS);
            rect(g, end + 1, y - 6, 2, 7, SHINE);
            rect(g, end + 1, y + 8, 2, 4, accent);
        }
        int phase = e.finalBoss() != null ? e.finalBoss().phase() : e.health() * 2L <= e.maxHealth() ? 2 : 1;
        String name = e.bossName() + "    " + phase + " / " + phases + "    " + (int)Math.ceil(100.0 * e.health() / e.maxHealth()) + "%";
        g.setFont(BODY.deriveFont(14f));
        int plaque = g.getFontMetrics().stringWidth(name) + 46, px = cx - plaque / 2;
        plate(g, px, y - 23, plaque, 24, PANEL, accent);
        var crest = e.finalBoss() == null ? Sprites.FOLDER : BossSprites.frame(e.finalBoss().kind, 0, false);
        g.drawImage(crest, px + 6, y - 21, 20, 20, null);
        label(g, name, px + 30, y - 6, 14, TEXT);
        if (e.finalBoss() != null && e.finalBoss().armored()) {
            rect(g, cx - 66, y + 20, 132, 17, EDGE);
            label(g, "방어 중 · 피해 절반", cx - 52, y + 33, 12, GOLD);
        }
    }

    static void entrance(Graphics2D scene, Game.Enemy e, double t, int cx, int cy) {
        double enter = Math.min(1, t / .20), leave = Math.max(0, (t - .73) / .27);
        var g = (Graphics2D)scene.create();
        try {
            g.translate(cx + (int)(-115 * (1 - enter) * (1 - enter) + 112 * leave * leave), cy);
            g.setComposite(AlphaComposite.SrcOver.derive((float)(Math.min(1, enter * 2) * (1 - leave))));
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            Color c = accent(e);
            var shape = new Polygon(new int[]{-313,-279,312,275},new int[]{65,-69,-78,57},4);
            g.clip(shape);
            rect(g,-314,-79,628,152,EDGE);
            g.setColor(c.darker().darker().darker());
            g.fillPolygon(new int[]{-310,-175,95,-40},new int[]{62,-75,-75,65},4);
            for (int i = 0; i < 13; i++) {
                int x = -304 + i * 27 + (int)(t * 22);
                rect(g, x, 47 - i % 3 * 8, 12, 2, LIGHT);
            }
            g.setColor(c.darker());
            g.fillPolygon(new int[]{77,152,288,215},new int[]{65,-79,-79,65},4);
            for (int i=0;i<12;i++) for(int j=0;j<5;j++)
                rect(g, 75+i*12+(j%2)*6, -62+j*20, 2, 2, c);
            int shift = (int)((1 - enter) * 44);
            String rank = e.finalBoss() == null ? "FIELD BOSS" : "FINAL BOSS";
            title(g, rank, -248 - shift, -37, 2, c);
            String name = e.bossName();
            label(g, name, -247 - shift, 15, 38, new Color(0x101421));
            label(g, name, -250 - shift, 12, 38, TEXT);
            rect(g, -249 - shift, 27, 95, 3, c);
            rect(g, -150 - shift, 27, 9, 3, GOLD);
            int size = 130 + (int)(12 * enter), x = 151 + shift;
            if (e.finalBoss() == null) {
                int width = size + 34, height = width * Sprites.FOLDER.getHeight() / Sprites.FOLDER.getWidth();
                g.drawImage(Sprites.FOLDER, x - width / 2, -height / 2, width, height, null);
            } else FinalBossArt.actorAt(g, e, t * 2, 0, x, 61, size);
            g.setColor(c);
            g.setStroke(new BasicStroke(5));
            g.drawPolygon(shape);
        } finally { g.dispose(); }
    }
    private BossBanner() {}
}
