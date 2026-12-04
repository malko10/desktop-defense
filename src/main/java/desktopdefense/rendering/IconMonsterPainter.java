package desktopdefense.rendering;

import desktopdefense.core.Game;
import desktopdefense.core.Game.Motion;
import desktopdefense.core.MonsterType;
import java.awt.*;
import java.awt.image.BufferedImage;
import static desktopdefense.core.GameConfig.GROUND;

/** The same rig, expressed in 48-unit coordinates, carries every shell icon and every monster size. */
final class IconMonsterPainter {
    private static final Color INK = new Color(0x20283e), SHOE = new Color(0xffbc94);
    private static final Color SHADOW = new Color(18, 24, 44, 120);
    private static final BasicStroke LEG_STROKE = new BasicStroke(3, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    private static final BufferedImage[] WINGS = wingFrames();

    static void draw(Graphics2D scene, BufferedImage icon, double x, int size,
                     Motion motion, double stride, double time, double deathProgress) {
        draw(scene, icon, x, GROUND, size, motion, stride, time, deathProgress, null);
    }

    static void drawEnemy(Graphics2D scene, BufferedImage icon, Game.Enemy enemy, double time, double death) {
        draw(scene, icon, enemy.x(), enemy.footY(), enemy.size(), enemy.motion(), enemy.stride(), time, death,
                enemy);
    }

    private static void draw(Graphics2D scene, BufferedImage icon, double x, double foot, int size, Motion motion,
                             double stride, double time, double deathProgress, Game.Enemy enemy) {
        MonsterType type = enemy == null ? MonsterType.NORMAL : enemy.type();
        var g = (Graphics2D) scene.create();
        try {
            g.translate(x, foot);
            g.scale(size / 48.0, size / 48.0);
            g.setColor(SHADOW);
            g.fillOval(-22, (int)((GROUND - foot) * 48 / size) - 3, 44, 6);
            double leg = switch (motion) {
                case WALK -> 5 * Math.sin(stride);
                case RUN -> 9 * Math.sin(stride);
                case ATTACK -> -6;
                default -> 0;
            };
            int bob = (int) (Math.abs(leg) * 0.55);
            switch (motion) {
                case IDLE -> bob = (int) (1 + Math.sin(time * 3));
                case ATTACK -> { g.translate(4, 0); g.rotate(0.20); }
                case HIT -> { g.translate(Math.sin(time * 95) * 3, 0); g.rotate(-0.12); }
                case DEATH -> {
                    g.setComposite(AlphaComposite.SrcOver.derive((float) Math.clamp(1 - deathProgress, 0, 1)));
                    g.rotate(-1.45 * deathProgress);
                }
                default -> { }
            }
            if (type == MonsterType.WINGED) {
                bob = 0;
                int beat = (int)Math.round(10 * Math.sin(time * 11 + stride * .15));
                g.drawImage(WINGS[beat + 10], -56, -54, null);
            } else {
                drawLeg(g, -8, (int) leg, bob);
                drawLeg(g, 8, (int) -leg, bob);
            }
            BufferedImage body = icon == null ? Sprites.FILE : icon;
            double fit = Math.min(44.0 / body.getWidth(), 38.0 / body.getHeight());
            int w = Math.max(1, (int) Math.round(body.getWidth() * fit));
            int h = Math.max(1, (int) Math.round(body.getHeight() * fit));
            int y = (type == MonsterType.WINGED ? 0 : -8 - bob) - h;
            g.drawImage(body, -w / 2, y, w, h, null);
            if (type == MonsterType.RANGED) RangedArt.launcher(g, enemy);
            if (motion == Motion.HIT) {
                g.setColor(Color.WHITE);
                g.drawRect(-w / 2 - 1, y - 1, w + 2, h + 2);
            }
        } finally { g.dispose(); }
    }

    private static BufferedImage[] wingFrames() {
        var frames = new BufferedImage[21];
        for (int beat = -10; beat <= 10; beat++) {
            var frame = new BufferedImage(112, 56, BufferedImage.TYPE_INT_ARGB_PRE);
            var wing = frame.createGraphics();
            try {
                wing.translate(56, 54);
                drawWings(wing, beat);
            } finally { wing.dispose(); }
            frames[beat + 10] = frame;
        }
        return frames;
    }

    private static void drawWings(Graphics2D wing, int beat) {
        for (int side = 0; side < 2; side++) {
            if (side == 1) wing.scale(-1, 1);
            int joint = -43 + beat / 2, tip = -30 + beat;
            int[] x = {12, 20, 28, 30, 32, 42, 51, 55, 49, 44, 40, 35, 30, 26, 21, 15};
            int[] y = {-20, -32, joint-4, joint-5, joint, joint+2, tip-5, tip+6,
                    tip+2, tip+3, tip+11, tip+5, tip+6, -13+beat/3, -18, -12};
            wing.setColor(new Color(0x392338));
            wing.fillPolygon(x, y, x.length);
            wing.setColor(new Color(0xa14a70));
            wing.fillPolygon(new int[]{16, 28, 26, 21}, new int[]{-22, joint, -17+beat/3, -21}, 4);
            wing.fillPolygon(new int[]{30, 39, 33, 28},
                    new int[]{joint+2, tip+6, tip+2, tip+4}, 4);
            wing.fillPolygon(new int[]{33, 43, 51, 45, 41},
                    new int[]{joint+2, joint+5, tip, tip, tip+5}, 5);
            wing.setColor(new Color(0xe18c9c));
            wing.drawLine(16, -23, 28, joint-1);
            wing.drawLine(31, joint, 43, joint+3);
            wing.fillRect(28, joint-5, 2, 3);
        }
    }

    private static void drawLeg(Graphics2D g, int hip, int step, int bob) {
        int knee = hip + step / 2 - 2;
        int sole = step < 0 ? -3 : -1;
        g.setStroke(LEG_STROKE);
        g.setColor(INK);
        g.drawLine(hip, -10 - bob, knee, -5);
        g.drawLine(knee, -5, hip + step, sole);
        g.setColor(SHOE);
        g.drawLine(hip + step, sole, hip + step + 4, sole);
    }
}

