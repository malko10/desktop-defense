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
    private static final Rectangle MENU_PAUSE = new Rectangle(324, 120, 41, 24);
    private static final Rectangle SHOP_PAUSE = new Rectangle(950, 17, 41, 24);
    private static final Rectangle CLEAR_PAUSE = new Rectangle(669, 24, 36, 20);
    static final Rectangle MENU_PANEL = new Rectangle(42, 111, 334, 328);
    static final Rectangle PAUSE_PANEL = new Rectangle(42, 161, 334, 251);
    static final Rectangle RESULT_PANEL = new Rectangle(42, 182, 334, 199);
    static final Rectangle SHOP_PANEL = new Rectangle(83, 47, 914, 438);
    static final Rectangle CLEAR_PANEL = new Rectangle(369, 16, 346, 124);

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
            case SHOP -> SHOP_PAUSE;
            case WAVE_CLEAR -> CLEAR_PAUSE;
            case READY -> MENU_PAUSE;
            default -> null;
        };
    }

    public static void highlight(Graphics2D g, Rectangle bounds) {
        for (int x : new int[]{bounds.x - 1, bounds.x + bounds.width})
            for (int y : new int[]{bounds.y - 1, bounds.y + bounds.height}) {
                box(g, x < bounds.x ? x : x - 7, y, 9, 2, WHITE);
                box(g, x, y < bounds.y ? y : y - 6, 2, 8, WHITE);
            }
    }
    public static final Rectangle SOURCES = new Rectangle(213, 298, 152, 33);
    public static final Rectangle CONTINUE = new Rectangle(53, 338, 152, 33);
    public static final Rectangle QUIT = new Rectangle(213, 338, 152, 33);
    public static final Rectangle DISPLAY = new Rectangle(53, 378, 152, 24);
    public static final Rectangle SOUND = new Rectangle(213, 378, 74, 24);
    public static final Rectangle MUSIC = new Rectangle(291, 378, 74, 24);
    private boolean muted, music;
    public void setMuted(boolean value) { muted = value; }
    public void setMusic(boolean value) { music = value; }
    private boolean overlay;
    private String fallbackReason;

    public void setDesktopMode(boolean overlay, String fallbackReason) {
        this.overlay = overlay;
        this.fallbackReason = fallbackReason;
    }

    private Boolean skillsTab;
    private ShopScreen.Receipt shopReceipt;
    public boolean skillsVisible(Game game) { return skillsTab == null ? game.skillPoints() > 0 : skillsTab; }
    public void setSkillsTab(Boolean show) { skillsTab = show; shopReceipt = null; }
    public void setShopReceipt(ShopScreen.Receipt receipt) { shopReceipt = receipt; }

    private Checkpoint saved;
    private String saveWarning = "";
    private IconCatalog icons = IconCatalog.EMPTY;
    private final BufferedImage backdrop;
    private final HeroArt heroArt = new HeroArt();
    private static final Font MONO = new Font(Font.MONOSPACED, Font.BOLD, 13);
    private static final Font UI = new Font(Font.DIALOG, Font.BOLD, 15);


    public GameRenderer(GameConfig config) { backdrop = Backdrop.paint(config.laneTop()); }
    public static Image applicationIcon() {
        var image = new BufferedImage(32, 32, BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        try { g.drawImage(Sprites.CORE, 0, 0, 32, 32, null); }
        finally { g.dispose(); }
        return image;
    }
    public void setIcons(IconCatalog icons) { this.icons = icons; }
    public void setSaveStatus(Checkpoint saved, String warning) {
        this.saved = saved;
        saveWarning = warning;
    }

    public void drawBackdrop(Graphics2D g, int width, int height) {
        double cover = Math.max(width / (double) WIDTH, height / (double) HEIGHT);
        int w = (int)Math.ceil(WIDTH * cover), h = (int)Math.ceil(HEIGHT * cover);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.drawImage(backdrop, (width - w) / 2, height - h, w, h, null);
    }

    public void drawWorld(Graphics2D g, Game game) {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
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
            if (enemy.windingUp()) FinalBossArt.folderWarning(g, enemy);
            if (enemy.finalBoss() != null) FinalBossArt.hazards(g, enemy);
            drawEnemy(g, enemy, game.time(), 0);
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
        if (game.arrivingBoss() == null && !game.finished()) {
            for (var enemy : game.enemies()) {
                CombatArt.enemyStatus(g, enemy, game.time());
                if (enemy.finalBoss() != null) FinalBossArt.target(g, enemy.finalBoss());
            }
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
            PixelUi.coin(g, coinX + 6, coinY + 5);
            text(g, Integer.toString(game.coins()), coinX + 25, coinY + 17, MONO, PixelUi.GOLD);
            text(g, "남은 적 " + game.remaining(), 73, 27, UI.deriveFont(12f), WHITE);
            if (!game.practice()) {
                for (int i = 0; i < game.waveCount(); i++)
                    box(g, 17 + 12 * i, 32, 10, 2, i < game.waveNumber() ? MINT : PixelUi.LIGHT);
                if (game.waveTime() < 3 && boss == null) waveTip(g, game);
            }
            if (game.skillPoints() > 0)
                text(g, "+" + game.skillPoints() + "P", coinX + 62, coinY + 17, MONO, MINT);
            if (game.activeSkillUnlocked() && !game.downed()) {
                // Anchor above the lane so the icons never cover a fighter crossing the centre.
                int laneHeight = Math.max(132, GROUND - game.config().laneTop());
                var hud = (Graphics2D)g.create();
                try {
                    // A second jump can carry a fighter above the lane. Keep the sprite readable then.
                    if (Math.abs(game.x() - WIDTH / 2) * worldScale < 53 + 25 * worldScale
                            && GROUND - game.footY() + 60 > laneHeight)
                        hud.setComposite(AlphaComposite.SrcOver.derive(.22f));
                    SkillHud.draw(hud, game, cx, 2 * cy - top - (int)Math.round(laneHeight * worldScale));
                } finally { hud.dispose(); }
            }
        }
        if (game.mode() == Game.Mode.WAVE_CLEAR) ShopScreen.drawTransition(g, game);
        else if (game.mode() == Game.Mode.SHOP) ShopScreen.draw(g, game, skillsVisible(game), shopReceipt);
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
            int y = game.mode() == Game.Mode.READY ? MENU_PANEL.y + MENU_PANEL.height + 2 : 410;
            box(g, 42, y, Math.min(WIDTH - 50, g.getFontMetrics(UI).stringWidth(saveWarning) + 20), 25, INK);
            text(g, saveWarning, 52, y + 18, UI, PEACH);
        }
    }

    private BufferedImage body(Game.Enemy enemy) {
        return enemy.type() == MonsterType.FOLDER ? Sprites.FOLDER : icons.forMonster(enemy.id());
    }

    private static void waveTip(Graphics2D g, Game game) {
        String tip = switch (game.waveNumber()) {
            case 1 -> "J를 길게 눌러 연속 공격";
            case 2 -> "탄이 닿기 직전에 대시로 회피";
            case 3 -> "날개 달린 적은 점프 공격";
            case 4 -> "코어 근처에서 S를 길게 눌러 회복";
            case 5 -> "충격파가 터질 때 점프";
            default -> game.skillPoints() > 0 ? "코어에서 B  ·  남은 스킬 포인트 " + game.skillPoints()
                    : game.activeSkillUnlocked() ? "K  " + game.path().activeName : "";
        };
        String line = game.waveName() + (tip.isEmpty() ? "" : "   ·   " + tip);
        double t = game.waveTime();
        float opacity = (float)Math.clamp(Math.min(t * 6, (3 - t) * 2.5), 0, 1);
        var banner = (Graphics2D)g.create();
        try {
            banner.setComposite(AlphaComposite.SrcOver.derive(opacity));
            int x = 12 - (int)(8 * (1 - opacity));
            var font = UI.deriveFont(12f);
            box(banner, x, 38, banner.getFontMetrics(font).stringWidth(line) + 22, 24, INK);
            box(banner, x, 42, 3, 16, MINT);
            text(banner, line, x + 11, 55, font, WHITE);
        } finally { banner.dispose(); }
    }

    private void core(Graphics2D g, Game game) {
        if (game.finished() && game.coreHealth() == 0) {
            EndingArt.shatteredCore(g, game.endingProgress());
            return;
        }
        CoreCareArt.beacon(g, game);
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
            case BEAM, OVERCHARGE -> CombatArt.beam(g, effect, p);
            case THUNDER_PILLAR -> AncientSwordArt.pillar(g, x, y, p);
            case STORM_IMPACT -> AncientSwordArt.groundImpact(g, x, y, p);
            case LIGHTNING -> CombatArt.lightning(g, effect, p);
            case BLAST -> ActiveSkillArt.rocketBlast(g, x, y, effect.radius(), p);
            case FLAME -> {
                box(g, x - 3, y - (int)(p * 21), 6, 6, PEACH);
                box(g, x + 2, y - 5 - (int)(p * 23), 3, 4, PixelUi.GOLD);
            }
            default -> CombatArt.impact(g, effect, p);
        }
    }

    private void card(Graphics2D g, Game game) {
        boolean menu = game.mode() == Game.Mode.READY;
        PixelUi.plate(g, panelBounds(game.mode()), PixelUi.PANEL, MINT);
        if (menu) MenuArt.roster(g, game.hero());
        else MenuArt.pause(g, game);
        MenuArt.controls(g);
        box(g, ACTION.x, ACTION.y, ACTION.width, ACTION.height, MINT);
        box(g, ACTION.x + 3, ACTION.y + ACTION.height - 3, ACTION.width - 6, 2, new Color(0x439b95));
        text(g, menu ? "새 게임" : "전투 복귀", 66, 320, UI, INK);
        if (!menu || saved == null) PixelUi.keycap(g, "Enter", 157, 306, 40, MINT);
        if (menu) {
            box(g, SOURCES.x, SOURCES.y, SOURCES.width, SOURCES.height, INK);
            text(g, "아이콘 폴더  " + icons.images().size(), 225, 320, UI, MINT);
            box(g, CONTINUE.x, CONTINUE.y, CONTINUE.width, CONTINUE.height, INK);
            text(g, saved == null ? "이어하기" : "이어하기 · W" + saved.wave(), 66, 360, UI, saved == null ? DIM : MINT);
            if (saved != null) PixelUi.keycap(g, "Enter", 159, 346, 39, MINT);
            box(g, QUIT.x, QUIT.y, QUIT.width, QUIT.height, INK);
            text(g, "종료", 225, 360, UI, WHITE);
        }
        box(g, DISPLAY.x, DISPLAY.y, DISPLAY.width, DISPLAY.height, INK);
        String mode = fallbackReason != null ? fallbackReason
                : overlay ? "일반 창으로 전환" : "바탕화면으로 전환";
        Font font = UI.deriveFont(12f);
        if (g.getFontMetrics(font).stringWidth(mode) > DISPLAY.width - 14) font = font.deriveFont(10f);
        text(g, mode, DISPLAY.x + 7, DISPLAY.y + 17, font, DIM);
        box(g, SOUND.x, SOUND.y, SOUND.width, SOUND.height, INK);
        text(g, muted ? "M 음소거" : "M 소리 켬", SOUND.x + 7, SOUND.y + 17, UI.deriveFont(12f), muted ? DIM : MINT);
        box(g, MUSIC.x, MUSIC.y, MUSIC.width, MUSIC.height, INK);
        text(g, music ? "N 음악 켬" : "N 음악 끔", MUSIC.x + 7, MUSIC.y + 17, UI.deriveFont(12f), music && !muted ? PixelUi.GOLD : DIM);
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
