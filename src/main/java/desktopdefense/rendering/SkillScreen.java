package desktopdefense.rendering;

import desktopdefense.core.ActiveSkill;
import desktopdefense.core.Game;
import desktopdefense.core.SkillPath;
import java.awt.*;
import static desktopdefense.rendering.PixelUi.*;

public final class SkillScreen {
    public static final Rectangle TAB = new Rectangle(505, 65, 223, 44);
    private static int left(SkillPath path) {
        return path == SkillPath.FIRE || path == SkillPath.LASER ? 102 : 547;
    }

    public static Rectangle node(SkillPath path, int rank) {
        return new Rectangle(left(path) + 10, 177 + (rank - 1) * 73, 407, 67);
    }

    private static Color accent(SkillPath path) {
        return switch (path) {
            case FIRE -> new Color(0xff946c);
            case STORM -> new Color(0xcab2ff);
            case LASER -> new Color(0x91e3ed);
            case ROCKET -> GOLD;
        };
    }

    static void tab(Graphics2D g, String text, Color color) {
        plate(g, TAB.x, TAB.y, TAB.width, TAB.height, ShopScreen.CARD, color);
        keycap(g, "V", TAB.x + 13, TAB.y + 14, 20, color);
        label(g, text, TAB.x + 44, TAB.y + 28, 16, color);
    }

    public static String requirement(Game game, SkillPath path, int rank) {
        if (game.path() != null && game.path() != path) return "다른 경로 선택됨";
        if (rank <= game.skillRank()) return "습득 완료";
        if (rank > game.skillRank() + 1) return "이전 단계 필요";
        if (game.skillPoints() == 0)
            return game.practice() ? "포인트 필요" : SkillPath.MILESTONES.get(rank - 1) + "웨이브 클리어";
        return "1 P  ·  습득";
    }

    static void draw(Graphics2D g, Game game) {
        title(g, "SKILLS", 104, 65, 4, MINT);
        label(g, game.hero().nameKo + "의 스킬 트리", 259, 91, 21, TEXT);
        tab(g, "‹   강화 상점", MUTED);
        plate(g, 762, 62, 212, 59, EDGE, GOLD);
        label(g, "스킬 포인트   " + game.skillPoints(), 784, 99, 19, GOLD);
        label(g, game.path() == null ? "첫 선택으로 이번 판의 경로가 결정됩니다." :
                game.path().title + " 경로   ·   " + game.skillRank() + " / 3 단계 습득", 104, 121, 15, MUTED);
        var choices = SkillPath.choices(game.hero());
        for (int i = 0; i < choices.size(); i++) {
            var path = choices.get(i);
            int x = left(path);
            boolean excluded = game.path() != null && game.path() != path;
            Color glow = excluded ? LIGHT : accent(path);
            plate(g, x, 132, 428, 273, PANEL, glow);
            g.drawImage(Sprites.skill(path), x + 13, 138, 33, 33, null);
            label(g, path.title, x + 54, 164, 21, excluded ? MUTED : glow);
            keycap(g, Integer.toString(i + 1), x + 284, 146, 18, excluded ? MUTED : glow);
            label(g, excluded ? "잠긴 경로" : path == game.path() ? "선택한 경로" : "경로 선택",
                    x + 310, 160, 14, excluded ? MUTED : glow);
            for (int rank = 1; rank <= 3; rank++) {
                var r = node(path, rank);
                boolean learned = path == game.path() && rank <= game.skillRank();
                boolean available = !excluded && rank == game.skillRank() + 1 && game.skillPoints() > 0;
                plate(g, r.x, r.y, r.width, r.height, available ? new Color(0x344555) : EDGE, available || learned ? glow : LIGHT);
                if (rank > 1) rect(g, r.x + 18, r.y - 6, 3, 9, learned || available ? glow : LIGHT);
                rect(g, r.x + 11, r.y + 12, 22, 21, available || learned ? glow : LIGHT);
                label(g, Integer.toString(rank), r.x + 18, r.y + 28, 14, EDGE);
                String name = path.nodes.get(rank - 1);
                int nameX = r.x + 43;
                if (rank >= ActiveSkill.UNLOCK_RANK) {
                    keycap(g, rank == ActiveSkill.UNLOCK_RANK ? "K" : "L", nameX, r.y + 13, 18, glow);
                    nameX += 24;
                    if (rank == ActiveSkill.UNLOCK_RANK) name = path.activeName + " · " + name;
                }
                label(g, name, nameX, r.y + 29, 16, learned || available ? TEXT : MUTED);
                if (!excluded) label(g, requirement(game, path, rank), r.x + 281, r.y + 28, 14, available ? GOLD : MUTED);
                label(g, path.descriptions.get(rank - 1), r.x + 15, r.y + 53, 13, MUTED);
            }
        }
    }

    private SkillScreen() {}
}
