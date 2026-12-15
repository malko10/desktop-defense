package desktopdefense.rendering;

import desktopdefense.core.AncientSword;
import desktopdefense.core.Game;
import desktopdefense.core.GameConfig;
import desktopdefense.core.Hero;
import desktopdefense.core.SwordStroke;
import java.awt.*;

final class HeroArt {
    private static final Color FOAM = new Color(0xe8fff0), FIRE = new Color(0xf38957);

    static void actor(Graphics2D scene, Hero hero, int x, int y, int facing, int pixel) {
        FighterSprite.portrait(scene, hero, x, y, facing, pixel == 1 ? 34 : 20 * pixel);
    }

    void fighter(Graphics2D scene, Game game) {
        int x = (int)Math.round(game.x()), y = (int)Math.round(game.footY());
        boolean ian = game.hero() == Hero.IAN;
        if (game.dashing()) {
            Color trail = game.evading() ? PixelUi.MINT : PixelUi.MUTED;
            for (int i = 0; i < 3; i++) {
                int length = 11 + (int)((game.stride() * 28 + i * 9) % 17);
                int offset = 7 + i * 4;
                int left = game.facing() > 0 ? x - offset - length : x + offset;
                PixelUi.rect(scene, left, y - 10 - i * 7, length, 2, trail);
            }
        }
        if (game.luaUltimate().posing()) {
            LuaUltimateArt.fighter(scene, game, x, y);
            return;
        }
        if (game.activeSkill().posing()) {
            ActiveSkillArt.fighter(scene, game, x, y);
            return;
        }
        if (game.ancientSword().planting()) {
            int age = game.ancientSword().plantAge();
            int frame;
            if (age < 5) frame = 2;
            else if (age < 15) frame = 3;
            else if (age < AncientSword.IMPACT_TICK) frame = 4;
            else frame = age < 28 ? 5 : 7;
            FighterSprite.DOWN.draw(scene, x, y, game.ancientSword().direction(), frame, game.path());
            return;
        }
        if (ian && game.swing() > 0) {
            var strip = game.stroke() == SwordStroke.ACROSS ? FighterSprite.ACROSS : FighterSprite.DOWN;
            strip.draw(scene, x, y, game.swingFacing(), game.stroke().frame(game.swingPhase()), game.path());
            return;
        }
        if (!ian && game.pistolFrame() >= 0) {
            FighterSprite.SHOT.draw(scene, x, y, game.gunFacing(), game.pistolFrame(), game.path());
            return;
        }
        if (!ian && game.reload() > 0) {
            FighterSprite.RELOAD.draw(scene, x, y, game.facing(), game.reloadFrame(), game.path());
            return;
        }
        boolean air = game.footY() < GameConfig.GROUND;
        if (!air && game.gait() == Game.Motion.IDLE) {
            var idle = (Graphics2D)scene.create();
            try {
                int breath = (int)Math.round(1 - Math.cos(game.effectTime() * 3));
                idle.translate(x, y);
                idle.scale(1, 1 - breath / Game.HERO_HEIGHT);
                var stance = ian ? FighterSprite.DOWN : FighterSprite.SHOT;
                if (game.ancientSword().fireTicks() > 0) stance = FighterSprite.IAN_WALK;
                stance.draw(idle, 0, 0, game.facing(), 0, game.path());
            } finally { idle.dispose(); }
            return;
        }
        boolean run = air || game.gait() == Game.Motion.RUN;
        FighterSprite strip = ian ? (run ? FighterSprite.IAN_RUN : FighterSprite.IAN_WALK)
                : (run ? FighterSprite.LUA_RUN : FighterSprite.LUA_WALK);
        int frame = (int)(game.stride() * 6) % 6;
        if (air) frame = game.verticalSpeed() < -105 ? 1 : game.verticalSpeed() < 135 ? 2 : 3;
        if (game.dashing()) {
            var echo = (Graphics2D)scene.create();
            try {
                echo.setComposite(AlphaComposite.SrcOver.derive(.24f));
                strip.draw(echo, x - game.facing() * 13, y, game.facing(), frame, null);
            } finally { echo.dispose(); }
        }
        strip.draw(scene, x, y, game.facing(), frame, null);
    }

    static void bullet(Graphics2D g, Game.Bolt bolt) {
        int direction = bolt.direction();
        if (bolt.rocket) {
            var rocket = (Graphics2D) g.create();
            try {
                rocket.translate((int)bolt.x(), (int)bolt.y());
                rocket.scale(direction, 1);
                PixelUi.rect(rocket, -22, -2, 12, 4, FIRE);
                PixelUi.rect(rocket, -15, -6, 6, 12, PixelUi.GOLD);
                PixelUi.rect(rocket, -12, -4, 14, 8, PixelUi.LIGHT);
                PixelUi.rect(rocket, -8, -3, 10, 3, FOAM);
                PixelUi.rect(rocket, 2, -2, 4, 4, FIRE);
            } finally { rocket.dispose(); }
            return;
        }
        int length = (int)Math.round(28 * bolt.power());
        g.drawImage(Sprites.ROUND, (int)bolt.x() - (length - 4) * direction, (int)bolt.y() - 5, length * direction, 10, null);
    }

}

