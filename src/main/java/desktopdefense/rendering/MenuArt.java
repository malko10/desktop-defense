package desktopdefense.rendering;

import desktopdefense.core.Game;
import desktopdefense.core.Hero;
import java.awt.*;
import static desktopdefense.rendering.PixelUi.*;

/** The roster and end screens share the same pixel portraits and weapon palette as the battlefield. */
public final class MenuArt {
    public static Rectangle choice(Hero hero) {
        return new Rectangle(hero == Hero.IAN ? 53 : 213, 171, 152, 71);
    }

    static void roster(Graphics2D g, Hero selected) {
        g.drawImage(Sprites.CORE, 54, 119, 26, 26, null);
        title(g, "DESKTOP DEFENSE", 86, 127, 2, EDGE);
        title(g, "DESKTOP", 86, 125, 2, TEXT);
        title(g, "DEFENSE", 182, 125, 2, MINT);
        label(g, "캐릭터 선택", 55, 164, 14, TEXT);
        label(g, "10개 웨이브에서 코어를 지키세요", 165, 163, 12, MUTED);
        keycap(g, "P", 54, 410, 18, GOLD);
        label(g, "훈련장", 78, 423, 12, GOLD);
        label(g, "5 · 7 · 9웨이브 클리어 시 스킬 강화", 155, 423, 12, MUTED);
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

    static void controls(Graphics2D g) {
        keycap(g, "A D", 54, 250, 31, MINT);
        label(g, "이동 · 두 번 대시", 91, 263, 12, TEXT);
        keycap(g, "Shift", 184, 250, 37, MINT);
        label(g, "걷기/달리기", 226, 263, 12, TEXT);
        keycap(g, "Space", 291, 250, 40, MINT);
        label(g, "점프", 336, 263, 12, TEXT);
        keycap(g, "J", 54, 273, 18, MINT);
        label(g, "공격", 77, 286, 12, TEXT);
        keycap(g, "K L", 108, 273, 30, MINT);
        label(g, "스킬", 143, 286, 12, TEXT);
        label(g, "코어에서", 181, 286, 12, MUTED);
        keycap(g, "B", 234, 273, 18, GOLD);
        label(g, "상점", 257, 286, 12, TEXT);
        keycap(g, "S", 289, 273, 18, GOLD);
        label(g, "꾹 회복", 313, 286, 12, TEXT);
    }

    static void pause(Graphics2D g, Game game) {
        title(g, "PAUSED", 55, 174, 2, MINT);
        label(g, game.practice() ? "훈련장" : "W" + game.waveNumber() + "  " + game.waveName(), 145, 187, 14, TEXT);
        rect(g, 53, 196, 312, 47, EDGE);
        FighterSprite.portrait(g, game.hero(), 75, 239, 1, 39);
        String path = game.path() == null ? "경로 미선택" : game.path().title + " " + game.skillRank() + "단계";
        label(g, game.hero().nameKo + "  ·  " + path, 98, 215, 13, TEXT);
        label(g, "체력 " + game.heroHealth() + "/" + game.heroMax(), 98, 234, 12, CoreCareArt.HEALTH);
        label(g, "코어 " + game.coreHealth() + "/" + game.coreMax(), 227, 234, 12, MINT);
        coin(g, 221, 307);
        label(g, game.coins() + " 코인", 243, 320, 13, GOLD);
        label(g, "처치 " + game.kills() + "  ·  남은 적 " + game.remaining(), 55, 359, 13, TEXT);
        label(g, "스킬 포인트 " + game.skillPoints(), 222, 359, 13, MINT);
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
        if (game.practice()) {
            button(g, GameRenderer.ACTION, "훈련장 복귀", "Enter", true);
            label(g, "일반 플레이 기록은 유지됩니다.", 55, 359, 14, MUTED);
            return;
        }
        button(g, GameRenderer.ACTION, "캐릭터 선택", won ? "Enter" : "", won);
        button(g, GameRenderer.SOURCES, "아이콘 폴더", Integer.toString(icons), false);
        if (!won) button(g, GameRenderer.CONTINUE, "재도전", "Enter", true);
        else {
            g.drawImage(Sprites.CORE, 57, 344, 21, 21, null);
            label(g, "코어  " + game.coreHealth() + "/" + game.coreMax(), 85, 360, 14, MINT);
        }
        button(g, GameRenderer.QUIT, "종료", "", false);
    }

    private static void button(Graphics2D g, Rectangle r, String text, String key, boolean active) {
        plate(g, r.x, r.y, r.width, r.height, active ? MINT : EDGE, active ? TEXT : LIGHT);
        label(g, text, r.x + 12, r.y + 25, 15, active ? EDGE : MUTED);
        label(g, key, r.x + r.width - 52, r.y + 24, 12, active ? EDGE : MUTED);
    }
    private MenuArt() {}
}
