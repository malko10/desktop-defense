package desktopdefense.rendering;

import desktopdefense.core.FinalBoss;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import static desktopdefense.rendering.PixelUi.*;

/** Hand-pixelled 48px bosses. The entrance portrait and battlefield use the same four exposures. */
final class BossSprites {
    private static final Color INK = new Color(0x15192f), IRON = new Color(0x374363), STEEL = new Color(0x697b99),
            DEEP = new Color(0x244685), BLUE = new Color(0x378bd1), ICE = new Color(0x9ce9ef),
            SNOW = new Color(0xf5fbef), AMBER = new Color(0xce873c), VIOLET = new Color(0x7761b1),
            LILAC = new Color(0xd6bafa), ROSE = new Color(0xd16686);
    private static final EnumMap<FinalBoss.Kind,BufferedImage[][]> ATLAS = new EnumMap<>(FinalBoss.Kind.class);
    static {
        for (var kind : FinalBoss.Kind.values()) {
            BufferedImage[][] frames = new BufferedImage[2][4];
            for (int glow = 0; glow < 2; glow++) for (int f = 0; f < 4; f++) {
                var image = new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB);
                var g = image.createGraphics();
                try {
                    Color light = glow == 1 ? SNOW : ICE;
                    int bob = f == 1 ? -1 : f == 3 ? 1 : 0;
                    switch (kind) {
                        case WINDOWS -> prism(g, light, bob);
                        case LINUX -> penguin(g, light, bob);
                        case MAC -> navigator(g, light, bob);
                        case GENERIC -> sentinel(g, light, bob);
                    }
                } finally { g.dispose(); }
                frames[glow][f] = image;
            }
            ATLAS.put(kind, frames);
        }
    }

    static BufferedImage frame(FinalBoss.Kind kind, double time, boolean glowing) {
        return ATLAS.get(kind)[glowing ? 1 : 0][(int)(time * 6) & 3];
    }

    private static void facet(Graphics2D g, Color c, int... xy) {
        var p = new Polygon();
        for (int i = 0; i < xy.length; i += 2) p.addPoint(xy[i], xy[i+1]);
        g.setColor(c);
        g.fillPolygon(p);
    }

    private static void gem(Graphics2D g, int x, int y, int r, Color light, Color dark) {
        facet(g, INK, x,y-r-2, x+r+2,y, x,y+r+2, x-r-2,y);
        facet(g, dark, x,y-r, x+r,y, x,y+r, x-r,y);
        facet(g, light, x,y-r, x,y+1, x-r,y);
        rect(g, x-1, y-2, 2, 2, SNOW);
    }

    private static void prism(Graphics2D g, Color light, int bob) {
        // Four separate panes pivot around the gold-mounted optical core.
        for (int i = 0; i < 4; i++) {
            var pane = (Graphics2D)g.create();
            try {
                pane.translate(24,24);
                pane.rotate(Math.PI * i / 2);
                pane.translate(0,bob);
                facet(pane, INK, -22,-13, -16,-22, -2,-22, 0,-17, -3,-5, -9,-1, -21,-5);
                facet(pane, DEEP, -20,-13, -15,-20, -4,-20, -2,-17, -5,-6, -10,-3, -19,-6);
                facet(pane, BLUE, -20,-13, -15,-19, -5,-19, -10,-12, -19,-7);
                facet(pane, light, -18,-14, -14,-18, -6,-18, -9,-15, -15,-15);
                facet(pane, IRON, -18,-6, -9,-12, -4,-17, -6,-7, -11,-4);
                rect(pane,-18,-6,4,2,AMBER);
                rect(pane,-12,-9,3,1,ICE);
                rect(pane,-8,-12,1,2,ICE);
            } finally { pane.dispose(); }
        }
        gem(g,24,24,8,GOLD,AMBER);
        gem(g,24,24,4,light,BLUE);
    }

    private static void penguin(Graphics2D g, Color light, int bob) {
        facet(g, INK, 14,42, 24,40, 28,44, 28,47, 8,47, 9,44);
        facet(g, AMBER, 15,43, 23,42, 25,45, 11,46);
        facet(g, INK, 29,40, 37,41, 43,45, 42,47, 27,47);
        facet(g, GOLD, 30,43, 36,43, 40,45, 29,46);
        facet(g, INK, 9,35, 12,20, 15,16, 16,8, 22,3, 32,3, 38,9, 38,19, 42,27, 39,38, 33,43, 19,44, 12,41);
        facet(g, IRON, 13,35, 16,20, 20,16, 19,9, 24,5, 31,5, 36,10, 35,20, 39,29, 36,38, 31,41, 19,42);
        facet(g, ICE, 19,38, 21,25, 24,22, 33,22, 37,29, 35,37, 31,41, 24,41);
        facet(g, SNOW, 23,32, 25,25, 32,24, 35,29, 34,35, 28,38, 23,37);
        facet(g, INK, 15,19, 22,23, 16,35, 6,39, 4,36, 8,25 + bob);
        facet(g, STEEL, 14,21, 18,24, 14,31, 7,35 + bob, 10,26);
        facet(g, DEEP, 14,19, 24,21, 36,18, 39,22, 25,26, 18,24, 11,30, 8,28);
        facet(g, light, 11,23, 5,16+bob, 10,17, 12,12+bob, 15,18, 19,20, 16,24);
        facet(g, BLUE, 10,18, 12,14+bob, 14,21, 12,23);
        facet(g, light, 20,13, 25,10, 29,13, 35,10, 37,13, 35,18, 29,19, 23,17);
        rect(g,26,13,2,3,INK); rect(g,33,12,2,3,INK);
        facet(g, AMBER, 28,17, 35,15, 40,17, 34,20, 30,20);
        rect(g,32,16,5,1,GOLD);
        facet(g, BLUE, 18,9, 16,2, 22,5, 27,0, 29,5, 35,3, 33,9, 25,8);
        facet(g, light, 20,6, 22,7, 27,2, 26,6, 23,8);
        gem(g,25,23,2,GOLD,AMBER);
    }

    private static void navigator(Graphics2D g, Color light, int bob) {
        for (int side = 0; side < 2; side++) {
            var wing = (Graphics2D)g.create();
            try {
                if (side == 1) { wing.translate(48,0); wing.scale(-1,1); }
                facet(wing, INK, 11,14, 2,8+bob, 1,19, 6,29, 3,35, 11,32, 15,24);
                facet(wing, VIOLET, 10,16, 4,12+bob, 4,19, 8,25, 8,28, 12,24);
                rect(wing,5,16+bob,2,5,LILAC);
            } finally { wing.dispose(); }
        }
        facet(g, INK, 7,14, 12,8, 33,6, 41,12, 40,30, 34,38, 23,44, 12,37, 8,29);
        facet(g, STEEL, 10,15, 14,10, 32,8, 38,13, 37,29, 32,36, 23,41, 14,35);
        facet(g, BLUE, 12,15, 17,12, 30,11, 33,15, 27,21, 24,37, 17,34, 13,28);
        facet(g, light, 28,12, 34,12, 36,15, 35,29, 30,34, 24,37, 24,25, 21,24);
        rect(g,14,15,3,6,ICE); rect(g,17,20,3,5,INK); rect(g,30,18,3,5,INK);
        facet(g, DEEP, 19,28, 23,30, 30,27, 29,30, 23,33, 19,31);
        facet(g, INK, 12,9, 14,4, 22,7, 30,1, 30,6, 36,4, 34,10, 20,13);
        facet(g, GOLD, 15,7, 21,9, 28,4, 26,8, 32,7, 30,9, 19,11);
        gem(g,24,39,3,LILAC,VIOLET);
    }

    private static void sentinel(Graphics2D g, Color light, int bob) {
        for (int i=0;i<4;i++) {
            var arm = (Graphics2D)g.create();
            try {
                arm.translate(24,24); arm.rotate(i*Math.PI/2);
                facet(arm, INK, -19,-5, -22,-13, -14,-20, -6,-21, -2,-15, -7,-8);
                facet(arm, VIOLET, -17,-6, -19,-12, -13,-17, -7,-18, -5,-15, -9,-9);
                rect(arm,-15,-13+bob,6,2,LILAC);
            } finally { arm.dispose(); }
        }
        gem(g,24,24,13,VIOLET,IRON);
        gem(g,24,24,8,ROSE,DEEP);
        rect(g,17,22,14,3,INK); rect(g,21,22,6,2,light);
    }
    private BossSprites() {}
}
