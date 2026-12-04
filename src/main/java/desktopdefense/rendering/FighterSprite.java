package desktopdefense.rendering;

import desktopdefense.core.Hero;
import desktopdefense.core.SkillPath;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Objects;
import javax.imageio.ImageIO;

/** Pixel strips share a foot anchor. Flipping a strip also flips its hands, weapon and effects. */
enum FighterSprite {
    IAN_WALK("ian-walk", 6), IAN_RUN("ian-run", 6),
    DOWN("ian-down", 8), ACROSS("ian-across", 8),
    LUA_WALK("lua-walk", 6), LUA_RUN("lua-run", 6),
    SHOT("lua-shot", 6), RELOAD("lua-reload", 8),
    FIRE_CAST("ian-fire-cast", 7), STORM_CAST("ian-storm-cast", 9), STORM_TRAIL("ian-storm-trail", 1),
    THROW_BLAST("lua-throw-blast", 8), THROW_MAGNET("lua-throw-magnet", 8);

    private static final int WIDTH = 112, HEIGHT = 76, FOOT_X = 46, FOOT_Y = 68;
    private static final BufferedImage IAN = load("ian"), LUA = load("lua");
    private final BufferedImage base;
    private final int count;
    private final java.util.EnumMap<SkillPath, BufferedImage> variants = new java.util.EnumMap<>(SkillPath.class);

    FighterSprite(String name, int count) {
        base = load(name);
        this.count = count;
        if (base.getWidth() != WIDTH * count || base.getHeight() != HEIGHT)
            throw new IllegalStateException("Invalid animation strip: " + name);
    }

    static BufferedImage load(String name) {
        try (var stream = Objects.requireNonNull(FighterSprite.class.getResourceAsStream("/characters/" + name + ".png"))) {
            return ImageIO.read(stream);
        } catch (IOException ex) { throw new ExceptionInInitializerError(ex); }
    }

    static void portrait(Graphics2D g, Hero hero, int x, int y, int facing, int h) {
        var portrait = hero == Hero.IAN ? IAN : LUA;
        int w = Math.round(h * portrait.getWidth() / (float)portrait.getHeight());
        g.drawImage(portrait, x - facing * (w / 2), y - h, facing * w, h, null);
    }

    void draw(Graphics2D g, int x, int y, int facing, int frame, SkillPath path) {
        BufferedImage strip = base;
        if (path != null && (this == DOWN || this == ACROSS || this == SHOT || this == RELOAD))
            strip = variants.computeIfAbsent(path, this::tintWeapon);
        int dx = x - facing * FOOT_X, dy = y - FOOT_Y;
        g.drawImage(strip, dx, dy, dx + facing * WIDTH, dy + HEIGHT,
                frame * WIDTH, 0, (frame + 1) * WIDTH, HEIGHT, null);
    }

    /** Frame two has a raised pistol and a separate ejected magazine below the hands. */
    static void raisedPistol(Graphics2D scene, int x, int y, int facing, SkillPath path) {
        var pose = (Graphics2D)scene.create();
        try {
            pose.translate(x, y);
            pose.scale(facing, 1);
            var silhouette = new java.awt.geom.Area(new java.awt.Rectangle(-FOOT_X, -FOOT_Y, WIDTH, HEIGHT));
            silhouette.subtract(new java.awt.geom.Area(new java.awt.Rectangle(57 - FOOT_X, 54 - FOOT_Y, 7, 9)));
            pose.clip(silhouette);
            RELOAD.draw(pose, 0, 0, 1, 2, path);
        } finally { pose.dispose(); }
    }

    private BufferedImage tintWeapon(SkillPath path) {
        var tinted = new BufferedImage(base.getWidth(), HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Color color = switch (path) {
            case FIRE, ROCKET -> new Color(0xff844d);
            case STORM, LASER -> new Color(0xb38bff);
        };
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < count * WIDTH; x++) {
                int argb = base.getRGB(x, y);
                int r = (argb >>> 16) & 255, g = (argb >>> 8) & 255, b = argb & 255;
                int dx = x % WIDTH - FOOT_X, dy = y - FOOT_Y;
                boolean steel = this == DOWN || this == ACROSS
                        ? (dx > 9 || dy < -43) && b > r + 10 && b > 104
                        : dx > 6 && dy < -6 && dy > -32 && b >= r && b - r < 85 && r > 37;
                if ((argb >>> 24) != 0 && steel) {
                    r = (r + 2 * color.getRed()) / 3;
                    g = (g + 2 * color.getGreen()) / 3;
                    b = (b + 2 * color.getBlue()) / 3;
                    argb = 0xff000000 | r << 16 | g << 8 | b;
                }
                tinted.setRGB(x, y, argb);
            }
        }
        return tinted;
    }
}
