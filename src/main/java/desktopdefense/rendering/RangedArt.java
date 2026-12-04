package desktopdefense.rendering;

import desktopdefense.core.EnemyShot;
import desktopdefense.core.Game.Enemy;
import java.awt.Color;
import java.awt.Graphics2D;

/** The cannon, charge and bolt share a rose-colored energy core. Coordinates follow the barrel. */
final class RangedArt {
    private static final Color TRAIL = new Color(0x91436c), ROSE = new Color(0xf74c87);
    private static final Color PINK = new Color(0xffacc3), HOT = new Color(0xfff4ce);
    private static final Color HALO = new Color(255, 85, 150, 58);

    static void launcher(Graphics2D rig, Enemy enemy) {
        var g = (Graphics2D) rig.create();
        try {
            g.translate(0, -24);
            g.rotate(enemy.aimAngle());
            if (Math.cos(enemy.aimAngle()) < 0) g.scale(1, -1);
            double recoil = enemy.health() > 0 ? enemy.shotRecoil() : 0;
            int tip = Enemy.BARREL_TIP - (int)Math.round(4 * recoil);
            g.drawImage(Sprites.PULSE_CANNON, tip - Sprites.PULSE_CANNON.getWidth(), -5, null);
            double charge = enemy.health() > 0 ? enemy.shotCharge() : 0;
            if (charge > 0) charge(g, tip, charge);
            if (recoil > 0) discharge(g, tip, recoil);
        } finally { g.dispose(); }
    }

    private static void charge(Graphics2D g, int tip, double progress) {
        // Three exposed coil turns light in order before the gathered charge flares at the muzzle.
        g.setColor(PINK);
        for (int turn = 0; turn < Math.ceil(3 * progress); turn++)
            g.fillRect(tip - 13 + turn * 3, -1, 1, 3);
        int radius = 1 + (int)(progress * 3);
        g.setColor(HALO);
        g.fillRect(tip - radius - 2, -radius - 2, 2 * radius + 4, 2 * radius + 4);
        g.setColor(ROSE);
        g.fillRect(tip - radius, -1, radius * 2 + 1, 3);
        g.fillRect(tip - 1, -radius, 3, radius * 2 + 1);
        g.setColor(progress > .55 ? HOT : PINK);
        g.fillRect(tip - 1, -1, 2, 2);
        int gap = (int)Math.round(7 * (1 - progress)) + 2;
        g.setColor(PINK);
        g.fillRect(tip + gap, -gap, 2, 2);
        g.fillRect(tip + gap - 1, gap, 2, 1);
    }

    private static void discharge(Graphics2D g, int tip, double recoil) {
        if (recoil > .4) {
            int width = (int)Math.round(19 * recoil), height = (int)Math.round(17 * recoil);
            g.drawImage(Sprites.PULSE_FLASH, tip - 1, -height / 2, width, height, null);
        }
        int spread = 3 + (int)Math.round(9 * (1 - recoil));
        g.setColor(recoil > .55 ? HOT : ROSE);
        g.fillRect(tip + spread, -spread + 1, 2, 1);
        g.fillRect(tip + spread - 3, spread, 1, 2);
    }

    static void bolt(Graphics2D scene, EnemyShot shot) {
        var g = (Graphics2D) scene.create();
        try {
            g.translate(Math.round(shot.x()), Math.round(shot.y()));
            g.rotate(shot.angle());
            int age = shot.ticks();
            if (age >= 4) {
                int flicker = (age / 2) % 3;
                g.setColor(TRAIL);
                g.fillRect(-16 - flicker, -1, 10, 3);
                g.setColor(ROSE);
                g.fillRect(-13 - flicker, 0, 10, 1);
                if (age >= 7) {
                    g.setColor(PINK);
                    g.fillRect(-22 + flicker, -2, 3, 1);
                    g.setColor(TRAIL);
                    g.fillRect(-19 - flicker, 2, 2, 1);
                }
            }
            g.drawImage(Sprites.PULSE_BOLT, -12, -3, null);
        } finally { g.dispose(); }
    }

    private RangedArt() {}
}
