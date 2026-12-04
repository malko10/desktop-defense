package desktopdefense.ui;

import desktopdefense.core.FinalBoss;
import desktopdefense.core.Game;
import desktopdefense.core.MonsterType;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.KeyEvent;

/** Modal only while choosing a command. Combat and the entrance clock resume on dismissal. */
final class DeveloperTools extends JDialog {
    private static final Color INK = new Color(0x192334), TILE = new Color(0x304059),
            TEXT = new Color(0xf3f0df), MINT = new Color(0x94e7ce), GOLD = new Color(0xffcf82);
    private final Game arena;
    private final JLabel status = new JLabel();
    private final JButton point;
    private final JPanel body = new JPanel();
    private boolean returnToGame;

    DeveloperTools(JFrame owner, Game arena) {
        super(owner, "개발자 테스트", true);
        this.arena = arena;
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        body.setBackground(INK);
        body.setBorder(new EmptyBorder(14, 16, 14, 16));
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        setContentPane(body);
        heading("테스트 훈련장", GOLD);
        status.setForeground(TEXT);
        status.setAlignmentX(LEFT_ALIGNMENT);
        body.add(status);
        var tools = row(2);
        button(tools, "코인 +500", () -> { arena.grantPracticeCoins(); refresh(); });
        point = button(tools, "스킬 포인트 +1", () -> { arena.grantPracticePoint(); refresh(); });
        button(tools, "강화 · 스킬 상점", () -> { arena.openPracticeShop(); dispose(); });
        button(tools, "스킬 포인트 회수", () -> { arena.refundPracticeSkills(); refresh(); });
        refresh();
        heading("몬스터 소환", MINT);
        var mobs = row(4);
        monster(mobs, "일반", MonsterType.NORMAL);
        monster(mobs, "고속", MonsterType.FAST);
        monster(mobs, "탱커", MonsterType.TANK);
        monster(mobs, "사격형", MonsterType.RANGED);
        monster(mobs, "비행형", MonsterType.WINGED);
        monster(mobs, "소환 파일", MonsterType.MINI);
        monster(mobs, "팝업", MonsterType.POPUP);
        heading("보스 소환", GOLD);
        var bosses = row(3);
        monster(bosses, "철갑 폴더", MonsterType.FOLDER);
        for (var kind : FinalBoss.Kind.values()) {
            String platform = switch (kind) {
                case WINDOWS -> "Windows";
                case LINUX -> "Linux";
                case MAC -> "macOS";
                case GENERIC -> "기타";
            };
            button(bosses, platform + " · " + kind.title, () -> { arena.spawnPractice(MonsterType.FINAL_BOSS, kind); dispose(); });
        }
        heading("훈련 관리", MINT);
        var actions = row(3);
        button(actions, "적 정리 · 회복", () -> { arena.restoreArena(); refresh(); });
        button(actions, "훈련 계속 [P]", this::dispose);
        button(actions, "일반 플레이로 복귀", () -> { returnToGame = true; dispose(); });
        for (int key : new int[]{KeyEvent.VK_P, KeyEvent.VK_ESCAPE})
            getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(key, 0, true),
                    JComponent.WHEN_IN_FOCUSED_WINDOW);
        pack();
        setResizable(false);
        setLocationRelativeTo(owner);
    }

    boolean returnToGame() { return returnToGame; }

    private void refresh() {
        point.setEnabled(arena.skillPoints() + arena.skillRank() < 3);
        status.setText(arena.hero().nameKo + "     " + arena.coins() + " Coin     스킬 포인트 " + arena.skillPoints()
                + "     남은 적 " + arena.remaining());
    }

    private void heading(String s, Color accent) {
        var label = new JLabel(s);
        label.setFont(label.getFont().deriveFont(Font.BOLD, 14f));
        label.setForeground(accent);
        label.setBorder(new EmptyBorder(7, 0, 5, 0));
        label.setAlignmentX(LEFT_ALIGNMENT);
        body.add(label);
    }

    private JPanel row(int columns) {
        var panel = new JPanel(new GridLayout(0, columns, 4, 4));
        panel.setBorder(new EmptyBorder(5, 0, 3, 0));
        panel.setOpaque(false);
        panel.setAlignmentX(LEFT_ALIGNMENT);
        body.add(panel);
        return panel;
    }

    private void monster(JPanel panel, String name, MonsterType type) {
        button(panel, name, () -> { arena.spawnPractice(type, null); dispose(); });
    }

    private JButton button(JPanel panel, String name, Runnable action) {
        var b = new JButton(name);
        b.setBackground(TILE);
        b.setForeground(TEXT);
        b.setMargin(new Insets(5, 8, 5, 8));
        b.addActionListener(e -> action.run());
        panel.add(b);
        return b;
    }
}
