package desktopdefense.rendering;

import desktopdefense.core.Game;
import desktopdefense.core.Hero;
import desktopdefense.core.Upgrade;
import java.awt.*;
import java.util.List;
import static desktopdefense.rendering.PixelUi.*;

/** Card bounds are shared by the renderer and scaled pointer input. */
public final class ShopScreen {
    public static final Rectangle NEXT = new Rectangle(725, 424, 250, 42);
    static final Color CARD = new Color(0x303e56);
    private static final Color DIM_CARD = new Color(0x2c364a);
    private static final List<Upgrade> IAN_STOCK = List.of(Upgrade.RATE, Upgrade.VITALITY, Upgrade.BLADE,
            Upgrade.JUMP, Upgrade.ARMOR, Upgrade.REPAIR);
    private static final List<Upgrade> LUA_STOCK = List.of(Upgrade.RATE, Upgrade.VITALITY, Upgrade.SHOT,
            Upgrade.JUMP, Upgrade.ARMOR, Upgrade.REPAIR, Upgrade.MAGAZINE);
    public static List<Upgrade> stock(Hero hero) { return hero == Hero.IAN ? IAN_STOCK : LUA_STOCK; }

    public record Receipt(String message, boolean success, double shownAt) {
        boolean visible(Game game) { return game.effectTime() - shownAt < 2.2; }
    }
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

    public static final Rectangle SKIP = new Rectangle(578, 78, 122, 24);

    public static void drawTransition(Graphics2D g, Game game) {
        plate(g, GameRenderer.CLEAR_PANEL, PANEL, MINT);
        title(g, "WAVE CLEAR", 383, 28, 2, MINT);
        label(g, game.waveNumber() + "웨이브 완료", 525, 42, 14, TEXT);
        rect(g, 383, 51, 317, 1, LIGHT);
        label(g, "다음  W" + (game.waveNumber() + 1), 383, 72, 13, MUTED);
        label(g, game.nextWaveName(), 383, 95, 16, TEXT);
        label(g, game.secondsToWave() + "초 후 시작", 590, 71, 14, GOLD);
        rect(g, SKIP.x, SKIP.y, SKIP.width, SKIP.height, CARD);
        keycap(g, "Enter", SKIP.x + 6, SKIP.y + 4, 33, MINT);
        label(g, "바로 시작", SKIP.x + 48, SKIP.y + 17, 13, MINT);
        rect(g, 383, 107, 317, 21, EDGE);
        coin(g, 388, 110);
        label(g, "처치 수입 " + game.waveCoins(), 406, 122, 12, GOLD);
        String shop = game.skillPoints() > 0 ? "코어 B  ·  스킬 포인트 " + game.skillPoints() + " 사용 가능"
                : "코어 B 상점  ·  S 길게 회복";
        label(g, shop, 508, 122, 12, game.skillPoints() > 0 ? MINT : MUTED);
        rect(g, 376, 132, 332, 3, LIGHT);
        rect(g, 376, 132, (int)(332 * (1 - game.clearProgress())), 3, MINT);
    }

    public static void draw(Graphics2D g, Game game, boolean skills, Receipt receipt) {
        plate(g, GameRenderer.SHOP_PANEL, PANEL, MINT);
        if (skills) SkillScreen.draw(g, game);
        else drawShop(g, game);
        if (receipt != null && receipt.visible(game)) {
            Color color = receipt.success() ? MINT : GOLD;
            rect(g, 103, 425, 600, 40, EDGE);
            rect(g, 103, 430, 3, 30, color);
            label(g, receipt.message(), 117, 451, 16, color);
        } else if (skills) {
            label(g, "5 · 7 · 9웨이브 클리어마다 1포인트  ·  숫자 키로 다음 단계 습득", 105, 451, 15, TEXT);
        } else {
            status(g, 105, "코어", game.coreHealth(), game.coreMax(), MINT);
            status(g, 267, "체력", game.heroHealth(), game.heroMax(), CoreCareArt.HEALTH);
            label(g, "숫자 키 또는 클릭으로 구매", 464, 452, 14, MUTED);
        }
        if (!game.intermission() && !game.practice()) {
            // The shop stays open across the countdown. Keep the live threat visible on either tab.
            String state = "W" + game.waveNumber() + " 전투 중";
            Color color = GOLD;
            if (game.arrivingBoss() != null) state = game.arrivingBoss().bossName() + " 등장";
            else for (var enemy : game.enemies()) {
                if (enemy.telegraphing()) {
                    state = "보스 공격 임박";
                    color = RED;
                    break;
                }
            }
            int hp = game.coreHealth();
            label(g, state, 505, 125, 13, color);
            label(g, "코어 " + hp + "/" + game.coreMax(), 632, 125, 13, hp * 3 <= game.coreMax() ? RED : MINT);
        }
        rect(g, NEXT.x, NEXT.y, NEXT.width, NEXT.height, MINT);
        keycap(g, "Enter", NEXT.x + 14, NEXT.y + 13, 37, TEXT);
        label(g, game.intermission() ? "바로 시작 · " + game.secondsToWave() + "초"
                        : game.practice() ? "훈련 복귀" : "전투 복귀  ·  남은 적 " + game.remaining(),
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
        var stock = stock(game.hero());
        for (int i = 0; i < stock.size(); i++) drawItem(g, game, stock.get(i), i + 1);
    }

    private static void status(Graphics2D g, int x, String name, int value, int max, Color color) {
        label(g, name + "  " + value + " / " + max, x, 446, 15, TEXT);
        rect(g, x, 455, 142, 4, EDGE);
        rect(g, x, 455, 142 * value / max, 4, color);
    }

    private static boolean full(Game game, Upgrade up) {
        return up == Upgrade.REPAIR ? game.coreHealth() == game.coreMax() : game.level(up) == up.limit;
    }

    public static String unavailable(Game game, Upgrade up) {
        if (full(game, up)) return up == Upgrade.REPAIR ? "수리 완료" : "최대 레벨";
        return (up.cost(game.level(up)) - game.coins()) + " 코인 부족";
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

    private static void drawItem(Graphics2D g, Game game, Upgrade up, int key) {
        var r = item(up);
        boolean buy = game.upgradeAvailable(up);
        plate(g, r.x, r.y, r.width, r.height, buy ? CARD : DIM_CARD, buy ? MINT : LIGHT);
        int x = r.x + 12, y = r.y;
        rect(g, x, y + 15, 41, 52, EDGE);
        g.drawImage(Sprites.upgrade(up), x + 4, y + 19, 33, 33, null);
        keycap(g, Integer.toString(key), x + 13, y + 52, 16, buy ? MINT : MUTED);
        boolean weapon = up == game.hero().weapon;
        label(g, weapon ? "공격력 강화" : up.title, x + 51, y + 31, 17, TEXT);
        String effect = switch (up) {
            case MAGAZINE -> game.magazineSize() + "발" + (full(game, up) ? "" : " → " + (game.magazineSize() + 1) + "발");
            case REPAIR -> "코어 " + game.coreHealth() + (full(game, up) ? "" : " → " + Math.min(game.coreMax(), game.coreHealth() + up.amount));
            case RATE -> "공격 속도 +" + up.amount + "%";
            default -> up.effect + " +" + up.amount;
        };
        if (weapon) {
            int damage = up == Upgrade.BLADE ? game.bladeDamage() : game.shotDamage();
            effect = up.effect + " " + damage + (full(game, up) ? "" : " → " + (damage + up.amount));
        }
        label(g, effect, x + 51, y + 55, 13, MUTED);
        if (up != Upgrade.REPAIR)
            for (int i = 0; i < up.limit; i++) rect(g, x + 52 + 12 * i, y + 65, 9, 3, i < game.level(up) ? MINT : LIGHT);
        String price = full(game, up) ? unavailable(game, up) : up.cost(game.level(up)) + " 코인";
        label(g, price, r.x + r.width - 83, y + 31, 14, buy ? GOLD : MUTED);
        if (!full(game, up))
            label(g, buy ? "구매 가능" : unavailable(game, up), r.x + r.width - 83, y + 55, 12, buy ? MINT : MUTED);
    }
    private ShopScreen() {}
}

