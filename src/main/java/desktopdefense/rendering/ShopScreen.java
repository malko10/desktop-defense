package desktopdefense.rendering;

import desktopdefense.core.Game;
import desktopdefense.core.Hero;
import desktopdefense.core.Upgrade;
import java.awt.*;
import static desktopdefense.core.GameConfig.*;
import static desktopdefense.rendering.PixelUi.*;

/** Card bounds are shared by the renderer and scaled pointer input. */
public final class ShopScreen {
    public static final Rectangle NEXT = new Rectangle(725, 424, 250, 42);
    static final Color CARD = new Color(0x303e56);
    private static final Color DIM_CARD = new Color(0x2c364a);
    public static Rectangle item(Upgrade upgrade) {
        return switch (upgrade) {
            case RATE -> slot(0, 0);
            case VITALITY -> slot(1, 0);
            case BLADE, SHOT -> slot(0, 1);
            case JUMP -> slot(1, 1);
            case ARMOR -> slot(0, 2);
            case REPAIR -> slot(1, 2);
            case MAGAZINE -> new Rectangle(103, 319, 244, 84);
            case SPEED -> new Rectangle();
        };
    }

    private static Rectangle slot(int column, int row) {
        return new Rectangle(360 + column * 311, 139 + row * 90, 303, 84);
    }

    public static final Rectangle SKIP = new Rectangle(562, 53, 106, 25);

    public static void drawTransition(Graphics2D g, Game game) {
        plate(g, GameRenderer.CLEAR_PANEL, PANEL, MINT);
        title(g, "WAVE CLEAR", 401, 24, 2, MINT);
        label(g, game.waveNumber() + "웨이브 완료", 566, 41, 14, TEXT);
        label(g, "다음 웨이브까지  " + game.secondsToWave() + "초", 401, 71, 15, TEXT);
        rect(g, SKIP.x, SKIP.y, SKIP.width, SKIP.height, CARD);
        label(g, "바로 시작  ↵", SKIP.x + 13, SKIP.y + 18, 14, MINT);
        rect(g, 393, 84, (int)(285 * (1 - game.clearProgress())), 3, MINT);
    }

    public static void draw(Graphics2D g, Game game, boolean skills) {
        plate(g, GameRenderer.SHOP_PANEL, PANEL, MINT);
        if (skills) SkillScreen.draw(g, game);
        else drawShop(g, game);
        rect(g, NEXT.x, NEXT.y, NEXT.width, NEXT.height, MINT);
        title(g, "GO", NEXT.x + 14, NEXT.y + 13, 2, EDGE);
        label(g, game.intermission() ? "바로 시작 · " + game.secondsToWave() + "초" : "전투 복귀",
                NEXT.x + 60, NEXT.y + 28, 16, EDGE);
    }

    private static void drawShop(Graphics2D g, Game game) {
        SkillScreen.tab(g, "스킬 트리   " + game.skillPoints() + " P   ›", game.skillPoints() > 0 ? GOLD : MINT);
        title(g, "WORKSHOP", 104, 64, 4, MINT);
        label(g, "강화 상점", 307, 91, 22, TEXT);
        label(g, game.waveNumber() + "웨이브   ·   처치 수입 " + game.waveCoins() + " Coin", 105, 122, 16, MUTED);
        plate(g, 762, 62, 212, 58, EDGE, GOLD);
        coin(g, 780, 84);
        label(g, game.coins() + " Coin", 806, 99, 23, GOLD);
        drawCharacter(g, game);
        for (var up : Upgrade.values())
            if (game.hero().uses(up)) drawItem(g, game, up);
        label(g, "코어  " + game.coreHealth() + " / " + game.coreMax(), 105, 451, 17, TEXT);
        label(g, "체력  " + game.heroHealth() + " / " + game.heroMax(), 298, 451, 17, CoreCareArt.HEALTH);
    }

    private static boolean full(Game game, Upgrade up) {
        return up == Upgrade.REPAIR ? game.coreHealth() == game.coreMax() : game.level(up) == up.limit;
    }

    private static String price(Game game, Upgrade up) {
        if (full(game, up)) return up == Upgrade.REPAIR ? "수리 완료" : "최대 레벨";
        return up.cost(game.level(up)) + " Coin";
    }

    private static void drawCharacter(Graphics2D g, Game game) {
        boolean ian = game.hero() == Hero.IAN;
        int x = 103, y = 139, height = ian ? 264 : 172;
        Color accent = ian ? MINT : GOLD;
        plate(g, x, y, 244, height, new Color(0x253c4a), accent);
        title(g, game.hero().name(), x + 16, y + 17, 3, accent);
        label(g, game.hero().nameKo, x + 185, y + 35, 18, TEXT);
        int feet = y + height - 54;
        MenuArt.pedestal(g, x + 122, feet, LIGHT, accent);
        HeroArt.actor(g, game.hero(), x + 122, feet, 1, ian ? 5 : 3);
        rect(g, x + 15, y + height - 37, 214, 1, LIGHT);
        label(g, ian ? "검 공격력" : "권총 공격력", x + 16, y + height - 14, 14, MUTED);
        label(g, Integer.toString(ian ? game.bladeDamage() : game.shotDamage()),
                x + 189, y + height - 13, 19, TEXT);
    }

    private static void drawItem(Graphics2D g, Game game, Upgrade up) {
        var r = item(up);
        boolean buy = game.upgradeAvailable(up);
        plate(g, r.x, r.y, r.width, r.height, buy ? CARD : DIM_CARD, buy ? MINT : LIGHT);
        int x = r.x + 12, y = r.y;
        rect(g, x, y + 15, 41, 52, EDGE);
        g.drawImage(Sprites.upgrade(up), x + 4, y + 24, 33, 33, null);
        boolean weapon = up == game.hero().weapon;
        label(g, weapon ? "공격력 강화" : up.title, x + 51, y + 31, 17, TEXT);
        String effect = up == Upgrade.MAGAZINE ? "장탄 " + game.magazineSize() + "발" + (full(game, up) ? "" : " → " + (game.magazineSize() + 1) + "발")
                : up.effect + " +" + up.amount;
        if (weapon) {
            int damage = up == Upgrade.BLADE ? game.bladeDamage() : game.shotDamage();
            effect = up.effect + " " + damage + (full(game, up) ? "" : " → " + (damage + up.amount));
        }
        label(g, effect, x + 51, y + 55, 13, MUTED);
        if (up != Upgrade.REPAIR)
            for (int i = 0; i < up.limit; i++) rect(g, x + 52 + 12 * i, y + 65, 9, 3, i < game.level(up) ? MINT : LIGHT);
        label(g, price(game, up), r.x + r.width - 92, y + 31, 14, buy ? GOLD : MUTED);
        if (!full(game, up) && up != Upgrade.MAGAZINE)
            label(g, buy ? "구매" : "잔액 부족", r.x + r.width - 92, y + 56, 13, buy ? MINT : MUTED);
    }
    private ShopScreen() {}
}

