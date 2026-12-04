package desktopdefense.rendering;

import desktopdefense.core.Game;
import desktopdefense.core.Hero;
import java.awt.*;
import static desktopdefense.rendering.PixelUi.*;

/** The roster and end screens share the same pixel portraits and weapon palette as the battlefield. */
public final class MenuArt {
    public static Rectangle choice(Hero hero) {
        return new Rectangle(hero == Hero.IAN ? 53 : 213, 195, 152, 71);
    }

    static void roster(Graphics2D g, Hero selected) {
        label(g, "캐릭터 선택", 55, 187, 15, TEXT);
        label(g, "1 · 2 선택     P 테스트", 220, 186, 12, MUTED);
        for (var hero : Hero.values()) {
            var r = choice(hero);
            boolean active = selected == hero;
            Color accent = hero == Hero.IAN ? MINT : GOLD;
            Color trim = active ? accent : LIGHT;
            plate(g, r.x, r.y, r.width, r.height, active ? CARD_SELECTED : PANEL, trim);
            int x = r.x + 7, y = r.y + 7;
            rect(g, x, y, 47, 56, EDGE);
            rect(g, x + 2, y + 2, 43, 50, active ? new Color(0x37495b) : new Color(0x2a3448));
            rect(g, x + 6, y + 49, 35, 3, trim);
            FighterSprite.portrait(g, hero, x + 24, y + 50, hero == Hero.IAN ? 1 : -1, 47);
            rect(g, x + 54, y + 4, 16, 15, EDGE);
            label(g, hero == Hero.IAN ? "1" : "2", x + 58, y + 16, 12, accent);
            if (active) {
                rect(g, x + 82, y + 4, 48, 15, accent);
                rect(g, x + 86, y + 10, 3, 3, EDGE);
                rect(g, x + 89, y + 12, 2, 2, EDGE);
                rect(g, x + 91, y + 8, 3, 4, EDGE);
                label(g, "선택", x + 99, y + 16, 11, EDGE);
            }
            label(g, hero.nameKo, x + 54, y + 39, 20, TEXT);
            label(g, hero == Hero.IAN ? "근접 · 검" : "원거리 · 총", x + 55, y + 55, 12, active ? accent : MUTED);
        }
    }

    private static final Color CARD_SELECTED = new Color(0x29444d);

    static void pedestal(Graphics2D g, int cx, int bottom, Color shade, Color glow) {
        for (int i = 0; i < 4; i++) {
            int dx = 58 + i * 8, y = bottom - 18 - i * 17;
            rect(g, cx - dx, y, 8, 2, shade);
            rect(g, cx + dx - 8, y - 8, 8, 2, shade);
        }
        rect(g, cx - 55, bottom + 1, 110, 6, shade);
        rect(g, cx - 43, bottom + 7, 86, 3, EDGE);
        rect(g, cx - 50, bottom, 100, 2, glow);
    }

    static void result(Graphics2D g, Game game, int icons) {
        boolean won = game.mode() == Game.Mode.VICTORY;
        Color accent = won ? GOLD : RED;
        plate(g, GameRenderer.RESULT_PANEL, PANEL, accent);
        title(g, won ? "VICTORY" : "DEFEAT", 55, 196, 3, accent);
        var stamp = won ? Sprites.TROPHY : Sprites.BROKEN;
        g.drawImage(stamp, 321, 196, 36, 36, null);
        String reason = won ? "마지막 웨이브 방어 성공" : "코어가 파괴됐습니다";
        label(g, reason, 55, 246, 16, TEXT);
        label(g, "웨이브 " + game.waveNumber() + "   ·   처치 " + game.kills() + "   ·   " + game.coins() + " Coin", 55, 274, 14, MUTED);
        button(g, GameRenderer.ACTION, "캐릭터 선택", "", won);
        button(g, GameRenderer.SOURCES, "아이콘 폴더", Integer.toString(icons), false);
        if (!won) button(g, GameRenderer.CONTINUE, "재도전", "ENTER", true);
        button(g, GameRenderer.QUIT, "종료", "", false);
    }

    private static void button(Graphics2D g, Rectangle r, String text, String key, boolean active) {
        plate(g, r.x, r.y, r.width, r.height, active ? MINT : EDGE, active ? TEXT : LIGHT);
        label(g, text, r.x + 12, r.y + 25, 15, active ? EDGE : MUTED);
        label(g, key, r.x + r.width - 52, r.y + 24, 12, active ? EDGE : MUTED);
    }
    private MenuArt() {}
}
