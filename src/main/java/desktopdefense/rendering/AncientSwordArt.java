package desktopdefense.rendering;

import desktopdefense.core.*;
import java.awt.*;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

final class AncientSwordArt {
    static final BufferedImage FIRE = FighterSprite.load("ancient-flame");
    static final BufferedImage STORM = FighterSprite.load("ancient-storm");
    private static final Color CYAN = new Color(0x66f6ff), WHITE = new Color(0xfff6cc);
    private static final Color VIOLET = new Color(0x8156de), ICE = new Color(0xebffff);
    private static final Color EMBER = new Color(0xff6b26);

    static void weapon(Graphics2D scene, Game game) {
        var skill = game.ancientSword();
        if (game.downed() || game.activeSkill().posing() || (skill.fireTicks() == 0 && !skill.planting())) return;
        var g = (Graphics2D)scene.create();
        try {
            if (skill.planting()) {
                if (skill.plantAge() < AncientSword.IMPACT_TICK) stormCharge(g, game, skill.plantAge());
                plant(g, skill);
                return;
            }
            var pose = game.swordPose();
            boolean swinging = game.swing() > 0;
            int face = swinging ? game.swingFacing() : game.facing();
            g.translate(game.x(), game.footY());
            g.scale(face, 1);
            double form = skill.fireForm();
            double length = Math.hypot(pose.tipX() - pose.handX(), pose.tipY() - pose.handY());
            if (swinging) fireTrail(g, game, pose, length);
            g.translate(swinging ? pose.handX() : 7, swinging ? pose.handY() : -15);
            double angle = swinging ? Math.atan2(pose.tipX() - pose.handX(), pose.handY() - pose.tipY()) : 1.83 - 1.18 * form;
            g.rotate(angle);
            flame(g, skill, (int)Math.round(length), form);
        } finally { g.dispose(); }
    }

    /** Trace between the same hand and tip poses used by the three melee swings. */
    private static void fireTrail(Graphics2D g, Game game, SwordStroke.Pose pose, double length) {
        var stroke = game.stroke();
        double phase = game.swingPhase();
        if (phase <= stroke.contactStart() || phase >= stroke.contactEnd()) return;
        var from = game.swingPose(Math.max(stroke.contactStart(), phase - .14));
        double start = Math.atan2(from.tipX() - from.handX(), from.handY() - from.tipY());
        double end = Math.atan2(pose.tipX() - pose.handX(), pose.handY() - pose.tipY());
        double turn = Math.atan2(Math.sin(end - start), Math.cos(end - start));
        if (Math.abs(turn) < .05) return;
        var edge = new Path2D.Double();
        var ribbon = new Path2D.Double();
        for (int i = 0; i <= 12; i++) {
            double t = i / 12.0;
            double a = start + turn * t;
            double hx = from.handX() + (pose.handX() - from.handX()) * t;
            double hy = from.handY() + (pose.handY() - from.handY()) * t;
            double dx = Math.sin(a) * length, dy = -Math.cos(a) * length;
            if (stroke == SwordStroke.ACROSS) {
                // Seen edge-on, the horizontal swing traces a shallow ellipse.
                double line = -length * (Math.cos(start) + (Math.cos(end) - Math.cos(start)) * t);
                dy = line + (dy - line) * .26;
            }
            double tipX = hx + dx, tipY = hy + dy;
            if (i == 0) {
                edge.moveTo(tipX, tipY);
                ribbon.moveTo(tipX, tipY);
            } else {
                edge.lineTo(tipX, tipY);
                ribbon.lineTo(tipX, tipY);
            }
        }
        ribbon.quadTo(pose.handX() + .5 * (pose.tipX() - pose.handX()), pose.handY() + .5 * (pose.tipY() - pose.handY()),
                from.handX() + length * Math.sin(start), from.handY() - length * Math.cos(start));
        ribbon.closePath();
        g.setColor(new Color(243, 84, 23, 142));
        g.fill(ribbon);
        stroke(g, edge, 4, EMBER);
        stroke(g, edge, 1, WHITE);
    }

    private static void flame(Graphics2D g, AncientSword skill, int length, double form) {
        int age = AncientSword.FIRE_DURATION - skill.fireTicks();
        boolean dissolving = skill.fireTicks() <= AncientSword.DISSOLVE_TICKS;
        // Reveal the original pixels from the grip out. Staggered columns give the burn edge tongues of flame.
        int h = FIRE.getHeight(), w = FIRE.getWidth(), blade = AncientSword.BLADE_LENGTH;
        g.setComposite(AlphaComposite.SrcOver.derive((float)Math.min(1, form * 5)));
        if (form >= 1) {
            g.drawImage(FIRE, -w / 2, -blade, null);
        } else {
            for (int col = 0; col < w; col += 3) {
                int right = Math.min(w, col + 3);
                int ripple = (int)(Math.sin(col * .45 + age * .28) * 5 * Math.sin(Math.PI * form));
                int top = Math.clamp(blade - length + ripple, 0, h);
                g.drawImage(FIRE, col - w / 2, top - blade, right - w / 2, h - blade,
                        col, top, right, h, null);
                if (top < h && FIRE.getRGB(col, top) >>> 24 > 127) {
                    g.setColor(dissolving ? EMBER : WHITE);
                    g.fillRect(col - w / 2, top - blade, right - col, 2);
                }
            }
        }
        g.setComposite(AlphaComposite.SrcOver);
        for (int i = 0; i < 12; i++) {
            double t = ((age + i * 17) % 37) / 37.0;
            int side = (i % 2 == 0) ? -1 : 1;
            int dx = side * (int)(5 + t * (dissolving ? 28 : 12));
            int dy = (int)(-length * (i + 1) / 13.0 - t * 10);
            if (dissolving) dy -= (int)((1 - form) * 56 * (i + 1) / 13.0);
            float opacity = (float)((1 - t) * Math.min(1, (age + 1) / 4.0) * Math.min(1, skill.fireTicks() / 8.0));
            g.setComposite(AlphaComposite.SrcOver.derive(opacity));
            g.setColor(i % 3 == 0 ? WHITE : i % 3 == 1 ? Color.ORANGE : EMBER);
            g.fillRect(dx, dy, 2, 2 + i % 3);
        }
    }

    private static void stormCharge(Graphics2D g, Game game, int age) {
        if (age < 6) return;
        int gap = 3 + AncientSword.IMPACT_TICK - age;
        for (var foe : game.enemies()) {
            if (foe.health() <= 0) continue;
            int x = (int)Math.round(foe.x()), y = (int)Math.round(foe.footY()) - foe.size() - 10;
            g.setColor(VIOLET);
            g.drawLine(x - gap - 4, y - 4, x - gap, y);
            g.drawLine(x + gap + 4, y - 4, x + gap, y);
            g.setColor(CYAN);
            g.fillRect(x - 1, y - gap, 2, 3);
        }
    }

    private static void plant(Graphics2D g, AncientSword skill) {
        int age = skill.plantAge();
        int impact = AncientSword.IMPACT_TICK;
        double fall = Math.clamp((age - 11) / (double)(impact - 11), 0, 1);
        double lift = age < 11 ? 34 + 36 * Math.sin(age / 11.0 * Math.PI / 2) : 70 * (1 - fall * fall);
        g.translate(skill.groundX(), GameConfig.GROUND);
        if (age < impact) {
            int radius = (int)(32 - 24 * fall);
            g.setColor(VIOLET);
            g.drawOval(-radius, -6, 2 * radius, 5);
            if (fall > 0) {
                g.setColor(new Color(135, 217, 255, 150));
                for (int i = -1; i <= 1; i++)
                    g.fillRect(i * 8 - 1, -(int)lift - 98 + i * 7, 2, (int)(45 * fall));
            }
        }
        g.translate(0, -lift);
        g.rotate(Math.PI + skill.direction() * .12 * (1 - fall));
        float opacity = (float)Math.min(1, (AncientSword.PLANT_TICKS - age) / 7.0);
        g.setComposite(AlphaComposite.SrcOver.derive(opacity));
        g.drawImage(STORM, -36, 0, 72, 136, null);
    }

    static void groundImpact(Graphics2D scene, int x, int y, double progress) {
        var g = (Graphics2D)scene.create();
        try {
            double t = Math.clamp(progress, 0, 1);
            g.translate(x, y - 3);
            g.setComposite(AlphaComposite.SrcOver.derive((float)(1 - t * t)));
            int reach = (int)(12 + 80 * (1 - Math.pow(1 - t, 3)));
            for (int side : new int[]{-1, 1}) {
                var crack = new Path2D.Double();
                crack.moveTo(0, 0);
                for (int i = 1; i <= 8; i++)
                    crack.lineTo(side * reach * i / 8, -((i * 13 + (side + 1) * 5) % 9));
                stroke(g, crack, 5, VIOLET);
                stroke(g, crack, 2, CYAN);
            }
            g.setColor(CYAN);
            g.drawOval(-reach, -8, reach * 2, 9);
            for (int i = 0; i < 11; i++) {
                double angle = Math.PI * (i + .65) / 11.5;
                double dx = Math.cos(angle), dy = Math.sin(angle);
                int tipX = (int)(dx * (12 + t * (80 + i % 3 * 12)));
                int tipY = -(int)(dy * (9 + t * (94 + i % 4 * 13)) - 38 * t * t);
                int tailX = tipX - (int)(dx * 12 * (1 - t));
                int tailY = tipY + (int)(dy * 20 * (1 - t));
                g.setColor(i % 2 == 0 ? VIOLET : CYAN);
                g.fillPolygon(new int[]{tipX, tailX - 3, tailX + 3}, new int[]{tipY, tailY, tailY}, 3);
                g.setColor(ICE);
                g.fillRect(tipX, tipY, 2, 3);
            }
            if (t < .3) {
                int h = (int)(48 * (1 - t / .3));
                g.setColor(ICE);
                g.fillPolygon(new int[]{-12, -3, 0, 3, 12}, new int[]{0, -7, -h, -7, 0}, 5);
            }
        } finally { g.dispose(); }
    }

    static void pillar(Graphics2D scene, int x, int foot, double progress) {
        var g = (Graphics2D)scene.create();
        try {
            g.translate(x, foot);
            g.setComposite(AlphaComposite.SrcOver.derive((float)Math.clamp(1 - progress, 0, 1)));
            var bolt = new Path2D.Double();
            var forks = new Path2D.Double();
            // Keep the discharge channel fixed while it cools so a crowd reads as one impact.
            var random = new java.util.Random(x * 37L + foot);
            bolt.moveTo(0, 0);
            int height = 0;
            var clip = g.getClipBounds();
            int boltHeight = clip == null ? GameConfig.HEIGHT : -clip.y + 20;
            for (int i = 0; height < boltHeight; i++) {
                height += 12 + random.nextInt(28);
                int dx = random.nextInt(-16, 17);
                bolt.lineTo(dx, -height);
                if (i % 3 == 1) {
                    int side = (i % 2 == 0 ? 1 : -1);
                    int reach = 24 + random.nextInt(25);
                    forks.moveTo(dx, -height);
                    forks.lineTo(dx + side * reach / 2, -height + 11);
                    forks.lineTo(dx + side * reach / 3, -height + 21);
                    forks.lineTo(dx + side * reach, -height + 35);
                }
            }
            float width = (float)Math.max(1, 17 * Math.pow(1 - Math.clamp(progress, 0, 1), 2));
            stroke(g, forks, 5, new Color(100, 76, 247, 170));
            stroke(g, forks, 2, CYAN);
            stroke(g, bolt, width * 2, new Color(104, 74, 255, 100));
            stroke(g, bolt, width * 1.35f, new Color(75, 120, 255));
            stroke(g, bolt, width, CYAN);
            if (progress < .48) stroke(g, bolt, width * .43f, ICE);
            int radius = 12 + (int)(progress * 30);
            g.setColor(CYAN);
            g.setStroke(new BasicStroke(2));
            g.drawOval(-radius, -5, radius * 2, 8);
            for (int i = 0; i < 9; i++) {
                double angle = Math.PI * (i + .5) / 9;
                int distance = radius + (i % 3) * 6;
                int sx = (int)(Math.cos(angle) * distance), sy = -(int)(Math.sin(angle) * distance);
                g.drawLine(sx * 2 / 3, sy * 2 / 3, sx, sy);
            }
        } finally { g.dispose(); }
    }

    private static void stroke(Graphics2D g, Path2D path, float width, Color color) {
        g.setColor(color);
        g.setStroke(new BasicStroke(width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_BEVEL));
        g.draw(path);
    }
    private AncientSwordArt() {}
}
