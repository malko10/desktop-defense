package desktopdefense.rendering;

import desktopdefense.core.Game.Motion;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IconMonsterPainterTest {
    private BufferedImage frame(Motion motion, double stride, double fade) {
        var scene = new BufferedImage(100, 500, BufferedImage.TYPE_INT_ARGB);
        var body = new BufferedImage(32, 16, BufferedImage.TYPE_INT_ARGB);
        var brush = body.createGraphics();
        brush.setColor(Color.MAGENTA); brush.fillRect(0, 0, 32, 16); brush.dispose();
        var g = scene.createGraphics();
        try { IconMonsterPainter.draw(g, body, 50, 48, motion, stride, .4, fade); }
        finally { g.dispose(); }
        return scene;
    }

    @Test void legsMoveWhileIconKeepsItsAspectRatio() {
        var first = frame(Motion.WALK, 0, 0);
        var other = frame(Motion.WALK, Math.PI / 2, 0);
        var pixels = ((DataBufferInt) first.getRaster().getDataBuffer()).getData();
        assertEquals(44 * 22, Arrays.stream(pixels).filter(p -> p == Color.MAGENTA.getRGB()).count());
        assertNotEquals(first.getRGB(43, 489), other.getRGB(43, 489));
    }

    @Test void allStatesPaintAndDeathFadesOut() {
        var hashes = new java.util.HashSet<Integer>();
        for (Motion motion : Motion.values()) {
            var image = frame(motion, 1.2, .4);
            hashes.add(Arrays.hashCode(((DataBufferInt) image.getRaster().getDataBuffer()).getData()));
        }
        assertEquals(6, hashes.size());
        var faded = frame(Motion.DEATH, 0, 1);
        assertEquals(0, faded.getRGB(50, 470));
    }
}
