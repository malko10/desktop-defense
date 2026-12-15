package desktopdefense.rendering;

import desktopdefense.core.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/** Each tile shows the actual skill art under a receding cooldown mask. */
final class SkillHud {
    private static final BufferedImage FLAME = frame("ian-fire-wave", 5);
    private static final BufferedImage BOLT = frame("ian-storm-spark", 2);
    private static final BufferedImage MAGNET = frame("lua-flight-magnet", 4);
    private static final BufferedImage GRENADE = frame("lua-flight-blast", 4);
    private static final int SIZE = 48;
    private static final Font KEY = new Font(Font.MONOSPACED, Font.BOLD, 13);
    private static final Font TIME = KEY.deriveFont(16f);

    private static BufferedImage frame(String name, int count) {
        var strip = FighterSprite.load(name);
        return strip.getSubimage(0, 0, strip.getWidth()/count, strip.getHeight());
    }

    static void draw(Graphics2D g, Game game, int center, int bottom) {
        int x = center - (game.ultimateUnlocked() ? SIZE + 2 : SIZE / 2);
        int y = bottom - SIZE - 7;
        var art = switch (game.path()) {
            case FIRE -> FLAME;
            case STORM -> BOLT;
            case LASER -> MAGNET;
            case ROCKET -> GRENADE;
        };
        Color tint = switch (game.path()) {
            case FIRE -> new Color(0xa53a28);
            case STORM -> new Color(0x66469c);
            case LASER -> new Color(0x237ba1);
            case ROCKET -> new Color(0x996126);
        };
        tile(g, x, y, "K", art, tint, game.activeSkill().cooldown(), ActiveSkill.COOLDOWN, 0);
        if (game.ultimateUnlocked()) {
            var ultimate = switch (game.path()) {
                case FIRE -> AncientSwordArt.FIRE;
                case STORM -> AncientSwordArt.STORM;
                case LASER -> Sprites.HEAVY_LASER;
                case ROCKET -> Sprites.SUPPORT_PLANE;
            };
            tile(g, x + SIZE + 4, y, "L", ultimate, tint, game.ultimateCooldown(), Game.ULTIMATE_COOLDOWN,
                    durationRemaining(game));
        }
    }

    private static double durationRemaining(Game game) {
        var sword = game.ancientSword();
        var lua = game.luaUltimate();
        return switch (game.path()) {
            case FIRE -> (double)sword.fireTicks() / AncientSword.FIRE_DURATION;
            case STORM -> sword.planting() ? 1 - (double)sword.plantAge() / AncientSword.PLANT_TICKS : 0;
            case LASER -> lua.path() == null ? 0 : 1 - Math.max(0, lua.age() - LuaUltimate.WINDUP) / (double)LuaUltimate.BEAM_TICKS;
            case ROCKET -> {
                int left = LuaUltimate.FALL_TICKS - lua.bombAge(LuaUltimate.DROPS - 1);
                yield lua.path() == null ? 0 : Math.max(0, left) / (double)(left + lua.age());
            }
        };
    }

    private static void tile(Graphics2D g, int x, int y, String key, BufferedImage art, Color tint,
                             int ticks, int max, double active) {
        Color trim = ticks == 0 ? PixelUi.MINT : active > 0 ? PixelUi.GOLD : PixelUi.MUTED;
        PixelUi.plate(g, x, y, SIZE, SIZE, tint, trim);
        double scale = (SIZE - 8.0) / Math.max(art.getWidth(), art.getHeight());
        int w = (int)(art.getWidth() * scale), h = (int)(art.getHeight() * scale);
        g.drawImage(art, x + (SIZE - w)/2, y + (SIZE - h)/2, w, h, null);
        if (ticks > 0) {
            g.setColor(new Color(10, 16, 31, 170));
            g.fillRect(x + 4, y + 4, SIZE - 8, (int)Math.ceil((SIZE - 8) * ticks / (double)max));
            int tenths = (ticks + 5) / 6;
            String time = tenths / 10 + "." + tenths % 10;
            g.setFont(TIME);
            int left = x + (SIZE - g.getFontMetrics().stringWidth(time))/2;
            g.setColor(new Color(10, 16, 31, 185));
            g.fillRect(x + 3, y + 14, SIZE - 6, 19);
            g.setColor(Color.WHITE);
            g.drawString(time, left, y + SIZE / 2 + 5);
        }
        PixelUi.rect(g, x - 1, y + SIZE - 14, 17, 16, PixelUi.EDGE);
        g.setFont(KEY);
        g.setColor(trim);
        g.drawString(key, x + 4, y + SIZE - 2);
        if (active > 0) {
            PixelUi.rect(g, x + 16, y + SIZE - 9, SIZE - 19, 7, PixelUi.EDGE);
            PixelUi.rect(g, x + 17, y + SIZE - 7, (int)Math.ceil((SIZE - 21) * active), 3, PixelUi.GOLD);
        }
    }
    private SkillHud() {}
}
