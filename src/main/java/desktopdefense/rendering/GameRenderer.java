package desktopdefense.rendering;

import desktopdefense.core.Game;
import desktopdefense.save.SaveData.Checkpoint;
import desktopdefense.core.GameConfig;
import desktopdefense.core.Hero;
import desktopdefense.core.MonsterType;
import desktopdefense.filesystem.IconCatalog;
import java.awt.*;

import java.awt.image.BufferedImage;
import static desktopdefense.core.GameConfig.*;

/** Paints logical coordinates only. Window decorations, insets, scale, and input live elsewhere. */
public final class GameRenderer {
    private static final Color INK = new Color(0x1d283d), MINT = new Color(0x91e7cc),
            WHITE = new Color(0xf5f2dd), DIM = new Color(0xafbac6), PEACH = new Color(0xffb58e);
    public static final Rectangle ACTION = new Rectangle(53, 298, 152, 33);
    private static final Rectangle BATTLE_PAUSE = new Rectangle(145, 10, 37, 24);
    private static final Rectangle MENU_PAUSE = new Rectangle(324, 145, 41, 24);
    private static final Rectangle SHOP_PAUSE = new Rectangle(950, 17, 41, 24);
    static final Rectangle MENU_PANEL = new Rectangle(42, 138, 334, 274);
    static final Rectangle PAUSE_PANEL = new Rectangle(42, 241, 334, 171);
    static final Rectangle RESULT_PANEL = new Rectangle(42, 182, 334, 199);
    static final Rectangle SHOP_PANEL = new Rectangle(83, 47, 914, 438);
    static final Rectangle CLEAR_PANEL = new Rectangle(389, 16, 293, 74);

    public static Rectangle panelBounds(Game.Mode mode) {
        return switch (mode) {
            case READY -> MENU_PANEL;
            case PAUSED -> PAUSE_PANEL;
            case GAME_OVER, VICTORY -> RESULT_PANEL;
            case SHOP -> SHOP_PANEL;
            case WAVE_CLEAR -> CLEAR_PANEL;
            case PLAYING -> null;
        };
    }

    public static Rectangle pauseButton(Game.Mode mode) {
        return switch (mode) {
            case PLAYING -> BATTLE_PAUSE;
            case SHOP, WAVE_CLEAR -> SHOP_PAUSE;
            case READY -> MENU_PAUSE;
            default -> null;
        };
    }
    public static final Rectangle SOURCES = new Rectangle(213, 298, 152, 33);
    public static final Rectangle CONTINUE = new Rectangle(53, 338, 152, 33);
    public static final Rectangle QUIT = new Rectangle(213, 338, 152, 33);
    public static final Rectangle DISPLAY = new Rectangle(53, 378, 220, 24);
    public static final Rectangle SOUND = new Rectangle(278, 378, 87, 24);
    private boolean muted;
    public void setMuted(boolean value) { muted = value; }
    private boolean overlay;
    private String fallbackReason;

    public void setDesktopMode(boolean overlay, String fallbackReason) {
        this.overlay = overlay;
        this.fallbackReason = fallbackReason;
    }

    private Boolean skillsTab;
    public boolean skillsVisible(Game game) { return skillsTab == null ? game.skillPoints() > 0 : skillsTab; }
    public void setSkillsTab(Boolean show) { skillsTab = show; }

    private Checkpoint saved;
    private String saveWarning = "";
    private IconCatalog icons = IconCatalog.EMPTY;
    private final BufferedImage backdrop;
    private final HeroArt heroArt = new HeroArt();
    private static final Font MONO = new Font(Font.MONOSPACED, Font.BOLD, 13);
    private static final Font UI = new Font(Font.DIALOG, Font.BOLD, 15);


    public GameRenderer(GameConfig config) { backdrop = Backdrop.paint(config.laneTop()); }
    public void setIcons(IconCatalog icons) { this.icons = icons; }
    public void setSaveStatus(Checkpoint saved, String warning) {
        this.saved = saved;
        saveWarning = warning;
    }

    public void drawWorld(Graphics2D g, Game game) {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        if (!overlay) g.drawImage(backdrop, 0, 0, null);
        core(g, game);
        if (game.mode() == Game.Mode.READY) {
            IconMonsterPainter.draw(g, icons.forMonster(1), 115, game.config().monsterSize(), Game.Motion.IDLE, 0, 0, 0);
            IconMonsterPainter.draw(g, icons.forMonster(2), 64, game.config().monsterSize() - 6, Game.Motion.IDLE, 0, 0, 0);
        }
        for (var enemy : game.enemies()) {
            if (game.finished()) {
                var remnant = (Graphics2D)g.create();
                try {
                    remnant.setComposite(AlphaComposite.SrcOver.derive((float)(1 - .8 * Math.min(1, game.endingProgress() * 2))));
                    drawEnemy(remnant, enemy, game.time(), 0);
                } finally { remnant.dispose(); }
                continue;
            }
            if (enemy == game.arrivingBoss()) {
                var arrival = (Graphics2D)g.create();
                try {
                    double t = game.introProgress();
                    arrival.translate(-(int)(enemy.size() * Math.pow(1 - t, 3)), 0);
                    arrival.setComposite(AlphaComposite.SrcOver.derive((float)Math.min(1, t * 2)));
                    drawEnemy(arrival, enemy, game.time() + t, 0);
                } finally { arrival.dispose(); }
                continue;
            }
            if (enemy.type() == MonsterType.FOLDER && enemy.windingUp()) {
                int bx = Math.clamp((int)enemy.x() - 42, 2, WIDTH - 86), by = GROUND - enemy.size() - 33;
                box(g, bx, by, 84, 21, INK);
                text(g, "충격파!", bx + 7, by + 16, UI, PEACH);
                box(g, (int) enemy.x() - Game.SHOCK_RANGE, GROUND - 2, 2 * Game.SHOCK_RANGE, 3, PEACH);
            }
            if (enemy.finalBoss() != null) FinalBossArt.hazards(g, enemy);
            drawEnemy(g, enemy, game.time(), 0);
            if (enemy.burning()) {
                int ex = (int)enemy.x(), ey = (int)enemy.footY() - enemy.size() - 13;
                box(g, ex - 4, ey + 2, 8, 5, PEACH);
                box(g, ex, ey - (int)(game.time() * 10) % 3, 3, 6, PixelUi.GOLD);
            }
            if (!enemy.isBoss() && enemy.health() < enemy.maxHealth())
                bar(g, (int) enemy.x() - enemy.size() / 2, (int)enemy.footY() - enemy.size() - 8, enemy.size(), 3,
                        (double) enemy.health() / enemy.maxHealth(), PEACH);
        }
        if (game.arrivingBoss() == null) CoreCareArt.channel(g, game);
        hero(g, game);
        AncientSwordArt.weapon(g, game);
        LuaUltimateArt.field(g, game);
        ActiveSkillArt.effect(g, game.activeSkill());
        for (var shot : game.enemyShots()) {
            if (shot.kind == desktopdefense.core.EnemyShot.Kind.NORMAL) RangedArt.bolt(g, shot);
            else FinalBossArt.shot(g, shot);
        }
        for (var bolt : game.bolts()) HeroArt.bullet(g, bolt);
        for (var effect : game.effects()) {
            var fallen = effect.fallen();
            if (fallen != null) drawEnemy(g, fallen, game.effectTime(), (game.effectTime() - effect.born()) / 0.45);
            sparks(g, effect, game.effectTime());
        }
        if (game.arrivingBoss() == null) {
            CoreCareArt.recovery(g, game);
            CoreCareArt.prompt(g, game);
        }
    }

    private void drawEnemy(Graphics2D g, Game.Enemy enemy, double time, double death) {
        if (enemy.finalBoss() != null || enemy.type() == MonsterType.POPUP) FinalBossArt.actor(g, enemy, time, death);
        else IconMonsterPainter.drawEnemy(g, body(enemy), enemy, time, death);
    }

    public void drawInterface(Graphics2D g, Game game) {
        drawInterface(g, game, WIDTH / 2, 0, HEIGHT / 2, WIDTH);
    }

    public void drawInterface(Graphics2D g, Game game, int cx, int top, int cy, int viewportWidth) {
        if (game.ending()) {
            float alpha = (float)Math.clamp((game.endingProgress() - .82) / .18, 0, 1);
            if (alpha > 0) {
                var reveal = (Graphics2D)g.create();
                try {
                    reveal.setComposite(AlphaComposite.SrcOver.derive(alpha));
                    MenuArt.result(reveal, game, icons.images().size());
                } finally { reveal.dispose(); }
            }
            return;
        }
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        if (game.mode() == Game.Mode.PLAYING) {
            double worldScale = Math.min(viewportWidth / (double)WIDTH, (cy - top) / (.5 * HEIGHT));
            double encounterScale = Math.clamp(worldScale, 1, 3);
            if (game.arrivingBoss() != null) {
                var banner = (Graphics2D)g.create();
                try {
                    banner.translate(cx, cy + Game.HERO_HEIGHT * worldScale / 2);
                    banner.scale(encounterScale, encounterScale);
                    BossBanner.entrance(banner, game.arrivingBoss(), game.introProgress(), 0, 0);
                } finally { banner.dispose(); }
                return;
            }
            Game.Enemy boss = null;
            for (var enemy : game.enemies()) if (enemy.isBoss()) boss = enemy;
            if (boss != null) {
                var bar = (Graphics2D)g.create();
                try {
                    bar.translate(cx, top);
                    bar.scale(encounterScale, encounterScale);
                    BossBanner.health(bar, boss, 0, 3, (int)(viewportWidth / encounterScale));
                } finally { bar.dispose(); }
            }
            box(g, 12, 10, 130, 24, INK);
            text(g, game.practice() ? "P 훈련" : "W" + game.waveNumber() + "/" + game.waveCount(), 20, 27, MONO, MINT);
            int coinX = boss == null ? 187 : 12, coinY = boss == null ? 10 : 36;
            box(g, coinX, coinY, 92, 24, INK);
            text(g, game.coins() + " Coin", coinX + 7, coinY + 17, MONO, PixelUi.GOLD);
            text(g, "남은 적 " + game.remaining(), 73, 27, UI.deriveFont(12f), WHITE);
            if (game.activeSkillUnlocked() && !game.downed()) {
                SkillHud.draw(g, game, cx, 2 * cy - top);
            }
        }
        if (game.mode() == Game.Mode.WAVE_CLEAR) ShopScreen.drawTransition(g, game);
        else if (game.mode() == Game.Mode.SHOP) ShopScreen.draw(g, game, skillsVisible(game));
        else if (game.mode() == Game.Mode.VICTORY || game.mode() == Game.Mode.GAME_OVER)
            MenuArt.result(g, game, icons.images().size());
        else if (game.mode() != Game.Mode.PLAYING) {
            card(g, game);
        }
        var pause = pauseButton(game.mode());
        if (pause != null) {
            box(g, pause.x, pause.y, pause.width, pause.height, INK);
            text(g, "Esc", pause.x + 7, pause.y + 17, MONO, DIM);
        }
        if (!saveWarning.isEmpty()) {
            box(g, 42, 410, Math.min(WIDTH - 50, g.getFontMetrics(UI).stringWidth(saveWarning) + 20), 25, INK);
            text(g, saveWarning, 52, 428, UI, PEACH);
        }
    }

    private BufferedImage body(Game.Enemy enemy) {
        return enemy.type() == MonsterType.FOLDER ? Sprites.FOLDER : icons.forMonster(enemy.id());
    }

    private void core(Graphics2D g, Game game) {
        if (game.finished() && game.coreHealth() == 0) {
            EndingArt.shatteredCore(g, game.endingProgress());
            return;
        }
        int y = GROUND - 70 + (int) (3 * Math.sin(game.effectTime() * 2));
        g.setColor(new Color(115, 241, 205, 24));
        g.fillOval(CORE_X - 40, y - 13, 80, 80);
        g.setColor(new Color(135, 247, 204, 45));
        g.drawOval(CORE_X - 34, y - 7, 68, 68);
        box(g, CORE_X - 34, GROUND - 10, 68, 10, INK);
        box(g, CORE_X - 25, GROUND - 15, 50, 5, DIM);
        box(g, CORE_X - 20, GROUND - 14, 40, 3, MINT);
        g.drawImage(Sprites.CORE, CORE_X - 21, y, 42, 44, null);
        if (game.coreHealth() < game.coreMax())
            bar(g, CORE_X - 22, y - 9, 44, 5, (double)game.coreHealth() / game.coreMax(), MINT);
    }

    private void hero(Graphics2D g, Game game) {
        int x = (int) game.x(), y = (int) game.footY();
        if (!game.downed()) shadow(g, x, 37);
        if (game.finished() || game.downed()) EndingArt.fighter(g, game);
        else heroArt.fighter(g, game);
        if (!game.ticking() || game.downed() || game.arrivingBoss() != null) return;
        if (game.chilled()) {
            box(g, x - 9, y - 3, 7, 3, new Color(0x8ce8ff));
            box(g, x + 4, y - 4, 5, 4, new Color(0x8ce8ff));
        }
        int top = y - 53;
        if (game.heroHealth() < game.heroMax() || game.healHeld() || game.healPulse() > 0)
            CoreCareArt.meter(g, Math.clamp(x - 18, 0, WIDTH - 36), top - 7, 36, game);
        if (game.hero() == Hero.LUA) {
            int width = game.magazineSize() * 5;
            if (game.reload() > 0) bar(g, x - width / 2, top, width, 4, 1 - game.reload() / Game.RELOAD_TIME, PixelUi.GOLD);
            else for (int i = 0; i < game.magazineSize(); i++)
                box(g, x - width / 2 + 5 * i, top, 4, 4, i < game.rounds() ? PixelUi.GOLD : INK);
        }
    }

    private void shadow(Graphics2D g, int x, int width) {
        g.setColor(new Color(18, 24, 44, 135)); g.fillOval(x - width / 2, GROUND - 4, width, 7);
    }

    private void sparks(Graphics2D g, Game.Effect effect, double time) {
        double p = (time - effect.born()) / 0.45;
        int x = (int)effect.x(), y = (int)effect.y();
        switch (effect.type()) {
            case AIRSTRIKE -> {
                ActiveSkillArt.airstrike(g, x, y, p);
                return;
            }
            case PRISM_BEAM, BLUE_WAVE, ZOOM -> {
                FinalBossArt.impact(g, effect, p);
                return;
            }
            case BEAM, OVERCHARGE -> {
                if (p < .36) {
                    boolean strong = effect.type() == Game.EffectType.OVERCHARGE;
                    int left = (int)Math.min(effect.x(), effect.endX()), width = (int)Math.abs(effect.endX() - x);
                    int h = (strong ? 6 : 3) - (int)(p * 5);
                    box(g, left, y - h, width, 2 * h + 1, new Color(0xab7de5));
                    box(g, left, y - 1, width, 3, WHITE);
                }
                return;
            }
            case THUNDER_PILLAR -> {
                AncientSwordArt.pillar(g, x, y, p);
                return;
            }
            case STORM_IMPACT -> {
                AncientSwordArt.groundImpact(g, x, y, p);
                return;
            }
            case LIGHTNING -> {
                if (p < .47) {
                    int lastX = x, lastY = y;
                    g.setStroke(new BasicStroke(3));
                    g.setColor(new Color(0xd3b5ff));
                    for (int i = 1; i <= 6; i++) {
                        int xx = x + (int)((effect.endX() - x) * i / 6);
                        int yy = y + (int)((effect.endY() - y) * i / 6) + (i == 6 ? 0 : i % 2 == 0 ? 6 : -6);
                        g.drawLine(lastX, lastY, xx, yy);
                        lastX = xx; lastY = yy;
                    }
                    g.setStroke(new BasicStroke(1));
                }
                return;
            }
            case BLAST -> {
                if (p < .72) {
                    int outer = (int)(effect.radius() * Math.min(1, .18 + p * 2));
                    for (int i = 0; i < 24; i++) {
                        double a = i * Math.PI / 12;
                        box(g, x + (int)(outer * Math.cos(a)) - 3, y + (int)(outer * Math.sin(a)) - 3,
                                6, 6, p < .35 ? PixelUi.GOLD : PEACH);
                    }
                    if (p < .25) { box(g, x - 12, y - 4, 24, 8, WHITE); box(g, x - 4, y - 12, 8, 24, WHITE); }
                }
                return;
            }
            case FLAME -> {
                box(g, x - 3, y - (int)(p * 21), 6, 6, PEACH);
                box(g, x + 2, y - 5 - (int)(p * 23), 3, 4, PixelUi.GOLD);
                return;
            }
            default -> { }
        }
        if (effect.type() == Game.EffectType.SHOCK) {
            g.setColor(PEACH);
            int reach = (int) (p * Game.SHOCK_RANGE);
            g.drawArc((int) effect.x() - reach, GROUND - 16, 2 * reach, 32, 0, 180);
        }
        if (effect.fallen() != null && effect.fallen().type().bounty > 0)
            text(g, "+" + effect.fallen().type().bounty + " Coin", (int) effect.x() - 20,
                    (int) (effect.y() - 18 - 30 * p), MONO, MINT);
        int radius = (int) ((effect.type() == Game.EffectType.HIT ? 19 : 42) * p) + 4;
        g.setColor(effect.type() == Game.EffectType.DELETE ? WHITE : PEACH);
        for (int i = 0; i < 8; i++) {
            double angle = i * Math.PI / 4;
            int size = 1 + (int) (4 * (1 - p));
            g.fillRect((int) (effect.x() + radius * Math.cos(angle)),
                    (int) (effect.y() + radius * Math.sin(angle)), size, size);
        }
    }

    private void card(Graphics2D g, Game game) {
        boolean menu = game.mode() == Game.Mode.READY;
        PixelUi.plate(g, panelBounds(game.mode()), PixelUi.PANEL, MINT);
        PixelUi.title(g, menu ? "DESKTOP DEFENSE" : "PAUSED", 54, menu ? 151 : 255, 2, WHITE);
        if (menu) MenuArt.roster(g, game.hero());
        text(g, "A D / ← → 이동 · 두 번 대시   Shift 걷기/달리기", 55, 281, UI.deriveFont(11f), DIM);
        text(g, "Space 점프   J 공격   코어에서 B 상점 · S 회복", 55, 292, UI.deriveFont(11f), DIM);
        box(g, ACTION.x, ACTION.y, ACTION.width, ACTION.height, MINT);
        box(g, ACTION.x + 3, ACTION.y + ACTION.height - 3, ACTION.width - 6, 2, new Color(0x439b95));
        text(g, menu ? "새 게임" : "전투 복귀", 66, 320, UI, INK);
        if (menu) {
            box(g, SOURCES.x, SOURCES.y, SOURCES.width, SOURCES.height, INK);
            text(g, "아이콘 폴더  " + icons.images().size(), 225, 320, UI, MINT);
            box(g, CONTINUE.x, CONTINUE.y, CONTINUE.width, CONTINUE.height, INK);
            text(g, saved == null ? "이어하기" : "이어하기 · W" + saved.wave(), 66, 360, UI, saved == null ? DIM : MINT);
            box(g, QUIT.x, QUIT.y, QUIT.width, QUIT.height, INK);
            text(g, "종료", 225, 360, UI, WHITE);
        }
        box(g, DISPLAY.x, DISPLAY.y, DISPLAY.width, DISPLAY.height, INK);
        String mode = fallbackReason != null ? "일반 창 · " + fallbackReason
                : overlay ? "일반 창으로 전환" : "데스크톱 오버레이로 전환";
        text(g, mode, DISPLAY.x + 10, DISPLAY.y + 17, UI.deriveFont(13f), DIM);
        box(g, SOUND.x, SOUND.y, SOUND.width, SOUND.height, INK);
        text(g, muted ? "M  음소거" : "M  소리 켬", SOUND.x + 8, SOUND.y + 17, UI.deriveFont(12f), muted ? DIM : MINT);
    }

    private static void bar(Graphics2D g, int x, int y, int width, int height, double fraction, Color color) {
        box(g, x, y, width, height, new Color(0x4c576c));
        box(g, x, y, (int) (width * fraction), height, color);
    }
    private static void box(Graphics2D g, int x, int y, int w, int h, Color c) {
        g.setColor(c); g.fillRect(x, y, w, h);
    }
    private static void text(Graphics2D g, String s, int x, int y, Font font, Color color) {
        g.setFont(font); g.setColor(color); g.drawString(s, x, y);
    }
}
