package desktopdefense.core;

import desktopdefense.input.Controls;
import desktopdefense.audio.SoundCue;
import desktopdefense.platform.OperatingSystem;
import desktopdefense.save.SaveData.Boundary;
import desktopdefense.save.SaveData.Checkpoint;
import desktopdefense.save.SaveData.PlayerPosition;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.EnumMap;

import static desktopdefense.core.GameConfig.*;

/** Fixed-step simulation. Positions are logical coordinates. Actors use feet as their origin. */
public final class Game {
    public enum Mode { READY, PLAYING, PAUSED, WAVE_CLEAR, SHOP, GAME_OVER, VICTORY }
    public enum EffectType { HIT, DELETE, CORE_HIT, SHOCK, SUMMON, FLAME, LIGHTNING, BEAM, OVERCHARGE, BLAST,
        PRISM_BEAM, BLUE_WAVE, ZOOM, THUNDER_PILLAR, STORM_IMPACT, AIRSTRIKE, DODGE, HERO_HIT,
        AIR_JUMP, LAND, REVIVE }
    public enum Motion { IDLE, WALK, RUN, ATTACK, HIT, DEATH }

    public static final double HERO_WIDTH = 31, HERO_HEIGHT = 44;
    public static final double MELEE_RANGE = 35, SWING_TIME = .34, SHOT_RANGE = 350;
    public static final double FULL_POWER_RANGE = 200;
    public static final int MAGAZINE = 5;
    public static final double RELOAD_TIME = 1.0, FLASH_TIME = .06;
    public static final int SHOCK_RANGE = 110;
    static final double RANGED_REACH = 260;
    private static final double RANGED_CHARGE = .45, RANGED_RECOIL = .14;
    private static final double RECOIL_TIME = .16;
    private static final int AIM_TICKS = 4, DASH_TICKS = 8, DASH_COOLDOWN_TICKS = 30;
    private static final int DASH_EVADE_TICKS = 5, JUMP_BUFFER_TICKS = 6;
    private static final double MOVE_SPEED = 252, GRAVITY = 1050;
    private static final int CLEAR_TICKS = 8 * 60, HEAL_TICKS = 15;
    public static final int RESPAWN_TICKS = 10 * 60, HEAL_LOCK_TICKS = 60;
    private static final int ENDING_TICKS = 96;
    public static final int BOSS_INTRO_TICKS = 108;
    private Enemy arrivingBoss;
    private int introTicks;
    private boolean practice;
    private int practicePoints;
    private java.util.function.Consumer<SoundCue> sounds = cue -> {};
    public void onSound(java.util.function.Consumer<SoundCue> sink) { sounds = java.util.Objects.requireNonNull(sink); }
    void sound(SoundCue cue) { sounds.accept(cue); }

    public static final class Enemy {
        public static final int BARREL_TIP = 28; // On the 48-unit icon rig, measured from its center.
        private final int id, size, maxHealth, waveStrengthLevel;
        private final MonsterType type;
        private final FolderBoss boss;
        private final FinalBoss finalBoss;
        private final double speed, damageScale, flightHeight;
        private double shotDelay = 1.1, shotRecoil, aimAngle, altitude;
        private boolean firingStance;
        private double x, hitAge = 1, attackDelay, stride;
        private int health, recentDamage;
        int burnTicks;
        double nextBurn, stun;
        public boolean burning() { return burnTicks > 0; }
        Enemy(int id, MonsterType type, GameConfig config, double variation, int waveNumber) {
            this(id, type, config, variation, waveNumber, FinalBoss.Kind.GENERIC);
        }
        Enemy(int id, MonsterType type, GameConfig config, double variation, int waveNumber, FinalBoss.Kind finalKind) {
            this.id = id;
            this.type = type;
            waveStrengthLevel = waveNumber;
            boss = type == MonsterType.FOLDER ? new FolderBoss() : null;
            finalBoss = type == MonsterType.FINAL_BOSS ? new FinalBoss(finalKind) : null;
            size = Math.clamp((int) Math.round(config.monsterSize() * type.size * variation),
                    1, GROUND - config.laneTop() - 8);
            double waveStrength = 1 + (waveNumber - 1) * .10;
            damageScale = 1 + (waveNumber - 1) * .10;
            flightHeight = Math.min(50, GROUND - config.laneTop() - size - 2);
            maxHealth = Math.max(1, (int) Math.round(config.monsterHealth() * type.health * waveStrength));
            health = maxHealth;
            speed = config.monsterSpeed() * type.speed * (1 + (waveNumber - 1) * .02);
            if (type == MonsterType.WINGED) altitude = flightHeight * .7;
            x = -size / 2.0;
        }
        public int id() { return id; }
        public double x() { return x; }
        public double footY() { return GROUND - altitude; }
        public double centerY() { return footY() - size / 2.0; }
        int damage(int base) { return (int)Math.round(base * damageScale); }
        public double aimAngle() { return aimAngle; }
        public boolean firingStance() { return firingStance; }
        public double shotCharge() { return firingStance && stun <= 0 ? Math.max(0, 1 - shotDelay / RANGED_CHARGE) : 0; }
        public double shotRecoil() { return shotRecoil / RANGED_RECOIL; }
        public int size() { return size; }
        public int health() { return health; }
        public boolean flashing() { return hitAge < .13; }
        public double hitAge() { return hitAge; }
        public int recentDamage() { return recentDamage; }
        public boolean stunned() { return stun > 0; }
        public double trailingHealth() {
            // The bright chip trails the real health bar, then catches up between attacks.
            double remaining = Math.clamp((.45 - hitAge) / .30, 0, 1);
            return Math.min(maxHealth, health + recentDamage * remaining);
        }
        public int maxHealth() { return maxHealth; }
        public MonsterType type() { return type; }
        public FinalBoss finalBoss() { return finalBoss; }
        public boolean isBoss() { return boss != null || finalBoss != null; }
        public String bossName() { return finalBoss == null ? "철갑 폴더" : finalBoss.kind.title; }
        public boolean windingUp() { return boss != null && boss.windingUp(); }
        public boolean telegraphing() { return windingUp() || finalBoss != null && finalBoss.warning() != null; }
        public double shockCharge() { return boss == null ? 0 : boss.charge(); }
        public double stride() { return stride; }
        public Motion motion() {
            if (health <= 0) return Motion.DEATH;
            if (flashing()) return Motion.HIT;
            if (attackDelay > 0.96) return Motion.ATTACK;
            if (firingStance || x >= CORE_X - 25 - size / 2.0) return Motion.IDLE;
            return type == MonsterType.FAST ? Motion.RUN : Motion.WALK;
        }
    }

    public static final class Bolt {
        private double x, remaining = SHOT_RANGE;
        private final double y;
        private final int direction;
        public final boolean rocket;
        Bolt(double x, double y, int direction, boolean rocket) {
            this.rocket = rocket;
            this.x = x; this.y = y; this.direction = direction;
        }
        public double x() { return x; }
        public double y() { return y; }
        public int direction() { return direction; }
        public double power() {
            return shotPower(SHOT_RANGE - remaining);
        }
    }

    static double shotPower(double distance) {
        return 1 - .4 * Math.clamp((distance - FULL_POWER_RANGE) / (SHOT_RANGE - FULL_POWER_RANGE), 0, 1);
    }

    public record Effect(EffectType type, double x, double y, double born, Enemy fallen,
                         double endX, double endY, int radius, int amount) {
        public Effect(EffectType type, double x, double y, double born, Enemy fallen,
                      double endX, double endY, int radius) {
            this(type, x, y, born, fallen, endX, endY, radius, 0);
        }
        static Effect loss(EffectType type, double x, double y, double born, int amount) {
            return new Effect(type, x, y, born, null, x, y, 0, amount);
        }
        Effect(EffectType type, double x, double y, double born, Enemy fallen) {
            this(type, x, y, born, fallen, x, y, 0);
        }
        Effect(EffectType type, double x, double y, double born) { this(type, x, y, born, null); }
    }

    private final GameConfig config;
    private final FinalBoss.Kind finalKind;
    private final Random sizes;
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Bolt> bolts = new ArrayList<>();
    private final List<EnemyShot> enemyShots = new ArrayList<>();
    private final List<EnemyShot> enemyShotView = Collections.unmodifiableList(enemyShots);
    private final List<Effect> effects = new ArrayList<>();
    private final List<Enemy> enemyView = Collections.unmodifiableList(enemies);
    private final List<Bolt> boltView = Collections.unmodifiableList(bolts);
    private final List<Effect> effectView = Collections.unmodifiableList(effects);
    private Mode mode = Mode.READY;
    private Hero hero = Hero.IAN;
    private int rounds;
    private double reload, recoilTime;
    private int shotFacing, aimTicks;
    private SwordStroke stroke = SwordStroke.DOWN;
    private double lastSlash, stride;
    private boolean runSelected, dashing;
    private boolean dodgeShown;
    private int dashTicks, dashCooldown, dashFacing, jumpBuffer;
    private Motion gait = Motion.IDLE;
    private SkillPath path;
    private int skillRank;
    private final SkillCombat skillCombat = new SkillCombat(this);
    private final AncientSword ancientSword = new AncientSword();
    public static final int ULTIMATE_COOLDOWN = 30 * 60;
    private final LuaUltimate luaUltimate = new LuaUltimate();
    private int ultimateCooldown;
    public LuaUltimate luaUltimate() { return luaUltimate; }
    public int ultimateCooldown() { return ultimateCooldown; }
    public AncientSword ancientSword() { return ancientSword; }
    public boolean ultimateUnlocked() { return path != null && path.hero == hero && skillRank >= 3; }
    private boolean ultimatePosing() { return ancientSword.planting() || luaUltimate.posing(); }

    private void resetUltimate() {
        ultimateCooldown = 0;
        ancientSword.dismiss();
        luaUltimate.dismiss();
    }

    private void stepUltimate() {
        if (ultimateCooldown > 0) ultimateCooldown--;
        ancientSword.step(this);
        luaUltimate.step(this);
    }
    private final ActiveSkill activeSkill = new ActiveSkill();
    public ActiveSkill activeSkill() { return activeSkill; }
    private final java.util.Set<Enemy> struck = new java.util.HashSet<>();
    private boolean discharged;
    private Mode pausedFrom = Mode.PLAYING;
    private int clearTicks, healTicks, healPulseTicks, lastHealAmount;
    private int endingTicks, respawnTicks, healLockTicks;
    private int intermissionTicksElapsed;
    private int chillTicks;
    private boolean shopOpen, healHeld;
    private double x, footY, vy, knockback, immunity, swing, slashCooldown, gunCooldown;
    private double time, spawnIn, waveStarted;
    private int facing, swingFacing, coreHealth, kills, spawned;
    private int sessionSpawns;
    private final List<Wave> campaign;
    private int waveIndex, coins, waveCoins;
    private int heroHealth, airJumpsUsed;
    private Checkpoint checkpoint;
    private final EnumMap<Upgrade, Integer> levels = new EnumMap<>(Upgrade.class);

    public Game(GameConfig config) {
        this(config, Wave.CAMPAIGN);
    }

    Game(GameConfig config, List<Wave> campaign) {
        this(config, campaign, new Random());
    }

    Game(GameConfig config, List<Wave> campaign, Random sizes) {
        this(config, campaign, sizes, FinalBoss.Kind.forSystem(OperatingSystem.current()));
    }

    Game(GameConfig config, List<Wave> campaign, Random sizes, FinalBoss.Kind finalKind) {
        this.finalKind = finalKind;
        this.sizes = sizes;
        this.config = config;
        this.campaign = List.copyOf(campaign);
        if (campaign.isEmpty()) throw new IllegalArgumentException("Empty campaign");
        reset();
    }

    private void reset() {
        resetUltimate();
        arrivingBoss = null;
        introTicks = 0;
        shopOpen = healHeld = false;
        endingTicks = respawnTicks = healLockTicks = 0;
        chillTicks = 0;
        healTicks = healPulseTicks = lastHealAmount = clearTicks = 0;
        enemies.clear();
        enemyShots.clear();
        bolts.clear();
        effects.clear();
        x = WIDTH * 0.68;
        footY = GROUND;
        vy = knockback = immunity = swing = slashCooldown = gunCooldown = time = 0;
        spawnIn = 0;
        facing = swingFacing = -1;
        coreHealth = config.coreHealth();
        kills = spawned = 0;
        waveIndex = coins = waveCoins = 0;
        waveStarted = 0;
        runSelected = false;
        levels.clear();
        path = null;
        skillRank = 0;
        heroHealth = heroMax();
        airJumpsUsed = 0;
        stride = 0;
        dashTicks = dashCooldown = jumpBuffer = 0;
        intermissionTicksElapsed = 0;
        dashing = false;
        gait = Motion.IDLE;
        readyWeapon();
    }

    private void readyWeapon() {
        struck.clear();
        skillCombat.clear();
        activeSkill.reset();
        rounds = magazineSize();
        reload = recoilTime = 0;
        aimTicks = 0;
        lastSlash = Double.NEGATIVE_INFINITY;
        stroke = SwordStroke.DOWN;
        shotFacing = swingFacing = facing;
    }

    public Hero hero() { return hero; }

    public void chooseHero(Hero choice) {
        if (mode == Mode.READY) hero = java.util.Objects.requireNonNull(choice);
    }

    public void returnToTitle() {
        if (mode == Mode.GAME_OVER || mode == Mode.VICTORY) {
            reset();
            mode = Mode.READY;
        }
    }

    public void activate() {
        if (mode == Mode.PLAYING) {
            shopOpen = false;
            return;
        }
        if (mode == Mode.PAUSED) {
            mode = pausedFrom;
            return;
        }
        shopOpen = false;
        startWave();
    }

    private void startWave() {
        if (mode == Mode.WAVE_CLEAR) {
            waveIndex++;
            waveStarted = time;
            spawned = waveCoins = 0;
            spawnIn = 0;
        } else reset();
        clearTicks = 0;
        mode = Mode.PLAYING;
        commit(Boundary.WAVE_START);
        sounds.accept(SoundCue.WAVE);
    }

    private void commit(Boundary boundary) {
        if (practice) return;
        checkpoint = new Checkpoint(hero, boundary, waveNumber(), coins, waveCoins, heroHealth, coreHealth,
                kills, sessionSpawns, time, levels, path, skillRank,
                new PlayerPosition(x, footY, vy, facing, airJumpsUsed, runSelected), respawnTicks, healLockTicks);
    }

    public Checkpoint checkpoint() { return checkpoint; }

    public void restore(Checkpoint saved) {
        if (saved.wave() > campaign.size()) throw new IllegalArgumentException("Unknown wave");
        reset();
        clearTicks = 0;
        waveIndex = saved.wave() - 1;
        hero = saved.hero();
        path = saved.path();
        skillRank = saved.skillRank();
        levels.putAll(saved.levels());
        rounds = magazineSize();
        coins = saved.coins();
        waveCoins = saved.waveCoins();
        heroHealth = saved.heroHealth();
        respawnTicks = saved.respawnTicks();
        healLockTicks = saved.healLockTicks();
        coreHealth = saved.coreHealth();
        kills = saved.kills();
        // Retrying a lost wave in this window still advances through the selected desktop icons.
        sessionSpawns = Math.max(sessionSpawns, saved.iconSequence());
        time = waveStarted = saved.time();
        mode = switch (saved.boundary()) {
            case WAVE_START -> Mode.PLAYING;
            case INTERMISSION, SHOP -> Mode.WAVE_CLEAR;
            case VICTORY -> Mode.VICTORY;
        };
        var position = saved.position();
        if (mode == Mode.VICTORY) endingTicks = ENDING_TICKS;
        if (position != null) {
            x = position.x();
            footY = position.footY();
            vy = position.verticalSpeed();
            facing = shotFacing = swingFacing = position.facing();
            airJumpsUsed = position.airJumpsUsed();
            runSelected = position.running();
        } else if (mode == Mode.WAVE_CLEAR) {
            x = CORE_X; // Earlier saves had no player coordinates.
        }
        shopOpen = saved.boundary() == Boundary.SHOP && nearCore();
        if (mode != Mode.PLAYING) spawned = campaign.get(waveIndex).spawns().size();
        checkpoint = saved;
        if (mode == Mode.PLAYING) sounds.accept(SoundCue.WAVE);
    }

    public void pause() {
        if (ticking() || ending()) {
            jumpBuffer = 0;
            pausedFrom = mode;
            mode = Mode.PAUSED;
        }
    }

    public void step(Controls controls) {
        if (ending()) {
            endingTicks++;
            effects.removeIf(effect -> effectTime() - effect.born() >= .45);
            return;
        }
        if (mode != Mode.PLAYING && mode != Mode.WAVE_CLEAR) return;
        boolean wasDown = downed();
        if (wasDown && --respawnTicks == 0) {
            x = CORE_X;
            footY = GROUND;
            heroHealth = heroMax();
            airJumpsUsed = 0;
            facing = -1;
            immunity = .7;
            readyWeapon();
            effects.add(new Effect(EffectType.REVIVE, x, footY, effectTime()));
            sound(SoundCue.REVIVE);
        }
        if (healLockTicks > 0) healLockTicks--;
        if (healPulseTicks > 0) healPulseTicks--;
        if (controls.shop() && !wasDown && (shopOpen || nearCore() || practice)) shopOpen = !shopOpen;
        if (arrivingBoss != null) {
            if (--introTicks == 0) arrivingBoss = null;
            return;
        }
        if (intermission()) {
            clearTicks++;
            intermissionTicksElapsed++;
        } else {
            time += STEP;
            spawnScheduledEnemy();
            if (arrivingBoss != null) return;
        }
        if (!wasDown) {
            var movement = shopOpen ? Controls.NONE : controls;
            boolean movementLocked = shopOpen || activeSkill.posing() || ultimatePosing();
            if (movementLocked) jumpBuffer = 0;
            moveHero(movementLocked ? Controls.NONE : movement);
            if (!nearCore() && !practice) shopOpen = false;
            healHeld = controls.heal() && nearCore();
            if (healing() || shopOpen) {
                activeSkill.interrupt();
                ancientSword.cancelPlant();
                luaUltimate.interrupt();
            }
            stepUltimate();
            if (!healing() && !shopOpen && movement.ultimate() && ultimateUnlocked() && ultimateCooldown == 0 && !activeSkill.posing()) {
                if (hero == Hero.LUA) luaUltimate.start(this);
                else ancientSword.start(this);
                ultimateCooldown = ULTIMATE_COOLDOWN;
                dashTicks = 0;
            } else if (!healing() && !shopOpen && movement.skill() && !ultimatePosing() && activeSkill.start(this)) {
                dashTicks = 0;
            }
            updateWeapon(movement.attack());
        } else stepUltimate();
        activeSkill.step(this);
        moveBolts();
        skillCombat.tick();
        if (intermission()) {
            tendCore();
            effects.removeIf(effect -> effectTime() - effect.born() >= .45);
            if (clearTicks >= CLEAR_TICKS) startWave();
            return;
        }
        boolean bossFell = !practice && enemies.stream().anyMatch(e -> e.finalBoss != null && e.health <= 0);
        enemies.removeIf(enemy -> enemy.health <= 0 || bossFell && enemy.type == MonsterType.POPUP);
        if (bossFell) enemyShots.clear();
        int hpBefore = heroHealth, coreBefore = coreHealth;
        moveEnemies();
        moveEnemyShots();
        if (heroHealth < hpBefore) sounds.accept(SoundCue.HURT);
        tendCore();
        if (coreHealth < coreBefore) {
            effects.add(Effect.loss(EffectType.CORE_HIT, CORE_X, GROUND - 42, effectTime(), coreBefore - coreHealth));
            sounds.accept(SoundCue.CORE);
        }
        effects.removeIf(effect -> effectTime() - effect.born() >= 0.45);
        if (coreHealth == 0) {
            mode = Mode.GAME_OVER;
            sounds.accept(SoundCue.DEFEAT);
        } else if (!practice && remaining() == 0) {
            mode = waveIndex + 1 == campaign.size() ? Mode.VICTORY : Mode.WAVE_CLEAR;
            enemyShots.clear();
            commit(mode == Mode.VICTORY ? Boundary.VICTORY : shopOpen ? Boundary.SHOP : Boundary.INTERMISSION);
            sounds.accept(mode == Mode.VICTORY ? SoundCue.VICTORY : SoundCue.CLEAR);
        }
        if (finished()) {
            activeSkill.reset();
            ancientSword.dismiss();
            luaUltimate.dismiss();
            shopOpen = false;
            enemyShots.clear();
            bolts.clear();
        }
    }

    private void spawnScheduledEnemy() {
        spawnIn -= STEP;
        var schedule = campaign.get(waveIndex).spawns();
        if (practice || spawned >= schedule.size() || spawnIn > 0) return;
        var spawn = schedule.get(spawned++);
        double variation = spawned == 1 ? 1.0 : sizes.nextDouble(0.85, 1.15);
        Enemy enemy = createEnemy(spawn.type(), variation);
        enemies.add(enemy);
        spawnIn += config.spawnSeconds() * spawn.interval();
        if (enemy.isBoss()) {
            enemy.x = enemy.size / 2.0;
            startIntro(enemy);
        }
    }

    private void updateWeapon(boolean attack) {
        slashCooldown -= STEP;
        gunCooldown -= STEP;
        recoilTime = Math.max(0, recoilTime - STEP);
        if (reload > 0) {
            reload = Math.max(0, reload - STEP);
            if (reload == 0) {
                rounds = magazineSize();
                sound(SoundCue.RELOAD);
            }
        }
        if (healing() || activeSkill.posing() || ultimatePosing()) {
            swing = 0;
            aimTicks = 0;
            return;
        }
        double previousSwing = swing;
        swing = Math.max(0, swing - STEP);
        if (hero == Hero.IAN && attack && slashCooldown <= 0) {
            sound(ancientSword.fireTicks() > 0 ? SoundCue.FLAME_WAVE : SoundCue.SLASH);
            stroke = effectTime() - lastSlash <= .72 ? stroke.next() : SwordStroke.DOWN;
            lastSlash = effectTime();
            swingFacing = facing;
            swing = previousSwing = swingDuration();
            slashCooldown = .39 / attackRate();
            discharged = false;
            struck.clear();
        }
        if (hero == Hero.LUA) updatePistol(attack);
        if (previousSwing > 0) sweep(previousSwing, swing);
    }

    public boolean nearCore() {
        return !downed() && Math.abs(x - CORE_X) <= 72 && GROUND - footY <= 12;
    }

    private void tendCore() {
        if (!healing()) {
            healTicks = 0;
            return;
        }
        if (++healTicks >= HEAL_TICKS) {
            lastHealAmount = Math.min(3, heroMax() - heroHealth);
            heroHealth += lastHealAmount;
            healPulseTicks = HEAL_TICKS;
            healTicks = 0;
        }
    }

    public boolean intermission() { return mode == Mode.WAVE_CLEAR; }
    public int secondsToWave() { return (CLEAR_TICKS - clearTicks + 59) / 60; }
    public boolean healHeld() { return healHeld; }
    public boolean healing() { return healHeld && !downed() && !healLocked() && heroHealth < heroMax(); }
    public boolean healLocked() { return healLockTicks > 0; }
    public boolean downed() { return heroHealth == 0; }
    public int respawnTicks() { return respawnTicks; }

    private void hurtHero(int damage, double protection) {
        int lost = Math.min(heroHealth, damage);
        effects.add(Effect.loss(EffectType.HERO_HIT, x, footY - HERO_HEIGHT / 2, effectTime(), lost));
        heroHealth = Math.max(0, heroHealth - damage);
        immunity = protection;
        healLockTicks = HEAL_LOCK_TICKS;
        healTicks = healPulseTicks = 0;
        if (!downed()) return;
        activeSkill.interrupt();
        ancientSword.dismiss();
        luaUltimate.interrupt();
        respawnTicks = RESPAWN_TICKS;
        shopOpen = healHeld = dashing = false;
        aimTicks = dashTicks = dashCooldown = jumpBuffer = chillTicks = 0;
        knockback = vy = swing = recoilTime = reload = stride = 0;
        gait = Motion.IDLE;
    }
    public double healPulse() { return (double)healPulseTicks / HEAL_TICKS; }
    public int lastHealAmount() { return lastHealAmount; }

    private Enemy createEnemy(MonsterType type, double variation) {
        return createEnemy(type, variation, finalKind, waveNumber());
    }

    private Enemy createEnemy(MonsterType type, double variation, FinalBoss.Kind kind, int strength) {
        int icon = switch (type) {
            case FOLDER, FINAL_BOSS, POPUP -> 0;
            default -> ++sessionSpawns;
        };
        return new Enemy(icon, type, config, variation, strength, kind);
    }

    private void startIntro(Enemy boss) {
        jumpBuffer = 0;
        arrivingBoss = boss;
        introTicks = BOSS_INTRO_TICKS;
        sounds.accept(SoundCue.BOSS);
    }
    public Enemy arrivingBoss() { return arrivingBoss; }
    public double introProgress() { return 1 - (double)introTicks / BOSS_INTRO_TICKS; }

    /** Separate live model so returning from practice restores even a midair player or an open shop. */
    public Game practiceArena() {
        Game arena = new Game(config, campaign, new Random(), finalKind);
        arena.practice = true;
        arena.sounds = sounds;
        arena.mode = Mode.PLAYING;
        arena.hero = hero;
        arena.waveIndex = waveIndex;
        arena.coins = coins;
        arena.levels.putAll(levels);
        arena.path = path;
        arena.skillRank = skillRank;
        arena.practicePoints = skillRank + skillPoints();
        arena.x = CORE_X - 65;
        arena.restoreArena();
        return arena;
    }

    public boolean practice() { return practice; }
    public void grantPracticeCoins() { if (practice) coins = (int)Math.min(Integer.MAX_VALUE, coins + 500L); }
    public void grantPracticePoint() { if (practice) practicePoints = Math.min(3, practicePoints + 1); }
    public void tryPracticePath(SkillPath choice) {
        if (!practice || choice == null || choice.hero != hero) return;
        refundPracticeSkills();
        practicePoints = skillRank = choice.nodes.size();
        path = choice;
    }

    public void refundPracticeSkills() {
        if (!practice) return;
        resetUltimate();
        path = null;
        skillRank = 0;
        swing = 0;
        bolts.clear();
        readyWeapon();
        for (var enemy : enemies) { enemy.burnTicks = 0; enemy.stun = 0; }
    }
    public void openPracticeShop() {
        if (practice && mode == Mode.PLAYING && !downed()) {
            arrivingBoss = null;
            introTicks = 0;
            shopOpen = true;
        }
    }

    public void restoreArena() {
        if (!practice) return;
        resetUltimate();
        enemies.clear();
        bolts.clear();
        enemyShots.clear();
        effects.clear();
        arrivingBoss = null;
        introTicks = endingTicks = healTicks = healPulseTicks = chillTicks = respawnTicks = healLockTicks = 0;
        shopOpen = healHeld = false;
        coreHealth = coreMax();
        heroHealth = heroMax();
        immunity = knockback = swing = gunCooldown = slashCooldown = 0;
        dashTicks = dashCooldown = jumpBuffer = 0;
        dashing = false;
        mode = Mode.PLAYING;
        readyWeapon();
    }

    public boolean spawnPractice(MonsterType type, FinalBoss.Kind kind) {
        if (!practice || finished() || type == null || type == MonsterType.FINAL_BOSS && kind == null) return false;
        int strength = type == MonsterType.FINAL_BOSS ? 10 : type == MonsterType.FOLDER ? 5 : waveNumber();
        var enemy = createEnemy(type, 1, kind, strength);
        shopOpen = false;
        double preferred = Math.clamp(x - 285, enemy.size / 2.0, CORE_X - 175);
        enemy.x = preferred;
        for (int offset = 0; offset < WIDTH; offset += 48) {
            double candidate = preferred - offset;
            if (candidate < enemy.size / 2.0) candidate += CORE_X - 175 - enemy.size / 2.0;
            if (candidate < enemy.size / 2.0) break;
            double position = candidate;
            if (enemies.stream().noneMatch(other -> Math.abs(position - other.x) < (enemy.size + other.size) / 2.0 + 8)) {
                enemy.x = position;
                break;
            }
        }
        enemies.add(enemy);
        if (enemy.isBoss()) startIntro(enemy);
        return true;
    }

    public SkillPath path() { return path; }
    public int skillRank() { return skillRank; }
    public boolean activeSkillUnlocked() { return path != null && skillRank >= ActiveSkill.UNLOCK_RANK; }
    public int skillPoints() {
        if (practice) return practicePoints - skillRank;
        return SkillPath.earned(sceneMode() == Mode.WAVE_CLEAR || sceneMode() == Mode.VICTORY
                ? waveNumber() : waveNumber() - 1) - skillRank;
    }
    public boolean learn(SkillPath choice) {
        if (mode() != Mode.SHOP || choice == null || choice.hero != hero || skillPoints() <= 0 || skillRank >= 3
                || path != null && path != choice) return false;
        path = choice;
        skillRank++;
        if (intermission()) commit(Boundary.SHOP);
        return true;
    }

    public int waveNumber() { return waveIndex + 1; }
    public double waveTime() { return time - waveStarted; }
    public double clearProgress() { return (double) clearTicks / CLEAR_TICKS; }
    public Mode sceneMode() { return mode == Mode.PAUSED ? pausedFrom : mode; }
    public boolean finished() { return sceneMode() == Mode.VICTORY || sceneMode() == Mode.GAME_OVER; }
    public boolean ending() { return mode != Mode.PAUSED && finished() && endingTicks < ENDING_TICKS; }
    public double endingProgress() { return (double) endingTicks / ENDING_TICKS; }
    public double effectTime() { return time + (intermissionTicksElapsed + endingTicks) * STEP; }
    public int waveCount() { return campaign.size(); }
    public String waveName() { return campaign.get(waveIndex).name(); }
    public String nextWaveName() { return waveIndex + 1 < campaign.size() ? campaign.get(waveIndex + 1).name() : ""; }
    public int remaining() { return (practice ? 0 : campaign.get(waveIndex).spawns().size() - spawned) + enemies.size(); }
    public int coins() { return coins; }
    public int waveCoins() { return waveCoins; }
    public int level(Upgrade upgrade) { return levels.getOrDefault(upgrade, 0); }
    private int bonus(Upgrade upgrade) { return upgrade.amount * level(upgrade); }
    public int coreMax() { return config.coreHealth() + bonus(Upgrade.ARMOR); }
    public int heroMax() { return 100 + bonus(Upgrade.VITALITY); }
    public int heroHealth() { return heroHealth; }
    public int bladeDamage() { return 36 + bonus(Upgrade.BLADE); }
    public int shotDamage() { return 20 + bonus(Upgrade.SHOT); }
    public double attackRate() { return 1 + bonus(Upgrade.RATE) / 100.0; }
    public double moveSpeed() { return MOVE_SPEED + bonus(Upgrade.SPEED); }
    public boolean canBuy(Upgrade up) {
        return mode() == Mode.SHOP && upgradeAvailable(up);
    }
    public boolean upgradeAvailable(Upgrade up) {
        if (!hero.uses(up) || coins < up.cost(level(up))) return false;
        return up == Upgrade.REPAIR ? coreHealth < coreMax() : level(up) < up.limit;
    }
    public boolean buy(Upgrade up) {
        if (!canBuy(up)) return false;
        coins -= up.cost(level(up));
        if (up == Upgrade.REPAIR) coreHealth = Math.min(coreMax(), coreHealth + up.amount);
        else {
            levels.merge(up, 1, Integer::sum);
            if (up == Upgrade.VITALITY) heroHealth += up.amount;
            if (up == Upgrade.ARMOR) coreHealth += up.amount;
            if (up == Upgrade.MAGAZINE && reload == 0) rounds += up.amount;
        }
        if (intermission()) commit(Boundary.SHOP);
        return true;
    }

    private void updatePistol(boolean attack) {
        if (aimTicks > 0) {
            if (--aimTicks == 0) {
                sound(switch (path) {
                    case LASER -> SoundCue.LASER_SHOT;
                    case ROCKET -> SoundCue.ROCKET_SHOT;
                    case null, default -> SoundCue.SHOT;
                });
                recoilTime = RECOIL_TIME;
                if (path == SkillPath.LASER) skillCombat.laser();
                else bolts.add(new Bolt(muzzleX(), muzzleY(), shotFacing, path == SkillPath.ROCKET));
                if (--rounds == 0) reload = RELOAD_TIME;
            }
        } else if (attack && gunCooldown <= 0 && rounds > 0) {
            shotFacing = facing;
            aimTicks = AIM_TICKS;
            double interval = path == SkillPath.ROCKET ? .62 : path == SkillPath.LASER ? .42 : .32;
            gunCooldown = interval / attackRate();
        }
    }

    private void moveHero(Controls controls) {
        int axis = (controls.right() ? 1 : 0) - (controls.left() ? 1 : 0);
        if (controls.toggleRun()) runSelected = !runSelected;
        if (dashCooldown > 0) dashCooldown--;
        if (dashCooldown == 0 && controls.dashDirection() != 0) {
            dashFacing = Integer.signum(controls.dashDirection());
            dodgeShown = false;
            dashTicks = DASH_TICKS;
            dashCooldown = DASH_COOLDOWN_TICKS;
        }
        boolean dash = dashTicks > 0;
        if (dash) {
            axis = dashFacing;
            dashTicks--;
        }
        boolean advancing = axis != 0 && (axis < 0 ? x > HERO_WIDTH / 2 : x < WIDTH - HERO_WIDTH / 2);
        dashing = dash && advancing;
        if (!advancing || axis != facing) stride = 0;
        if (axis != 0) facing = axis;
        gait = !advancing ? Motion.IDLE : (runSelected || dash ? Motion.RUN : Motion.WALK);
        double speed = dash ? 630 : moveSpeed() * (runSelected ? 1 : .64);
        if (chillTicks > 0) {
            chillTicks--;
            if (!dash) speed *= .62;
        }
        if (advancing && footY == GROUND) stride += speed * STEP / (gait == Motion.RUN ? 95 : 88);
        x = Math.clamp(x + (axis * speed + knockback) * STEP, HERO_WIDTH / 2, WIDTH - HERO_WIDTH / 2);
        knockback *= 0.86;
        immunity = Math.max(0, immunity - STEP);
        if (controls.jump()) jumpBuffer = JUMP_BUFFER_TICKS;
        if (jumpBuffer > 0 && (footY == GROUND || airJumpsUsed < bonus(Upgrade.JUMP))) {
            jumpBuffer = 0;
            if (footY != GROUND) {
                airJumpsUsed++;
                effects.add(new Effect(EffectType.AIR_JUMP, x, footY, effectTime()));
            }
            // Fit each impulse to one lane-height arc. An air jump takes off from the current height.
            double headroom = GROUND - config.laneTop() - HERO_HEIGHT;
            vy = -Math.min(400, Math.sqrt(2 * GRAVITY * headroom));
        } else if (jumpBuffer > 0) jumpBuffer--;
        vy += GRAVITY * STEP;
        footY += vy * STEP;
        if (footY >= GROUND) {
            if (vy > 130) effects.add(new Effect(EffectType.LAND, x, GROUND, effectTime()));
            footY = GROUND;
            vy = 0;
            airJumpsUsed = 0;
        }
    }

    void advanceStormDash(int direction) {
        x = Math.clamp(x + direction * 14, HERO_WIDTH / 2, WIDTH - HERO_WIDTH / 2);
    }

    public SwordStroke stroke() { return stroke; }
    private double swingDuration() { return SWING_TIME / attackRate(); }
    public double swingPhase() { return 1 - swing / swingDuration(); }
    public SwordStroke.Pose swordPose() { return swing > 0 ? swingPose(swingPhase()) : weaponPose(SwordStroke.DOWN.pose(0)); }
    public SwordStroke.Pose swingPose(double phase) { return weaponPose(stroke.pose(phase)); }
    public boolean dashing() { return dashing; }
    public boolean evading() { return dashing && dashTicks >= DASH_TICKS - DASH_EVADE_TICKS; }
    public double verticalSpeed() { return vy; }
    public boolean chilled() { return chillTicks > 0; }
    public double gripX() { return x + (swing > 0 ? swingFacing : facing) * swordPose().handX(); }
    public double gripY() { return footY + swordPose().handY(); }
    public Motion gait() { return gait; }
    public double stride() { return stride; }

    private SwordStroke.Pose weaponPose(SwordStroke.Pose pose) {
        return ancientSword.fireTicks() > 0 ? ancientSword.enlarge(pose, GROUND - footY) : pose;
    }

    private void sweep(double previous, double current) {
        double start = Math.max(stroke.contactStart(), 1 - previous / swingDuration());
        double end = Math.min(stroke.contactEnd(), 1 - current / swingDuration());
        if (start > end) return;
        var from = swingPose(start);
        var to = swingPose(end);
        for (var enemy : enemies) {
            if (enemy.health <= 0 || struck.contains(enemy)) continue;
            int edge = ancientSword.fireTicks() > 0 ? 9 : 2;
            var bounds = new java.awt.geom.Rectangle2D.Double(enemy.x - enemy.size / 2.0 - edge,
                    enemy.footY() - enemy.size - edge, enemy.size + 2 * edge, enemy.size + 2 * edge);
            // Only sweep between exposures once the new keyframe actually appears on screen.
            for (int sample = 0; sample <= 4; sample++) {
                var pose = from.between(to, sample / 4.0);
                if ((enemy.x - x) * swingFacing < -enemy.size / 2.0 ||
                        !bounds.intersectsLine(x + swingFacing * pose.handX(), footY + pose.handY(),
                                x + swingFacing * pose.tipX(), footY + pose.tipY())) continue;
                struck.add(enemy);
                if (path == SkillPath.FIRE) skillCombat.ignite(enemy);
                hit(enemy, bladeDamage() * (ancientSword.fireTicks() > 0 ? 4 : 1), swingFacing * 19);
                if (path == SkillPath.STORM && !discharged) {
                    skillCombat.lightning(enemy);
                    discharged = true;
                }
                break;
            }
        }
    }

    private boolean overlaps(Enemy enemy, double left, double right, double top, double bottom) {
        return enemy.x + enemy.size / 2.0 >= left && enemy.x - enemy.size / 2.0 <= right
                && bottom >= enemy.footY() - enemy.size && top <= enemy.footY();
    }

    private void moveBolts() {
        var iterator = bolts.iterator();
        while (iterator.hasNext()) {
            var bolt = iterator.next();
            double distance = Math.min((bolt.rocket ? 320 : 540) * STEP, bolt.remaining);
            double next = bolt.x + distance * bolt.direction;
            Enemy closest = null;
            for (var enemy : enemies) {
                if (enemy.health <= 0 || !overlaps(enemy, Math.min(bolt.x, next) - 4,
                        Math.max(bolt.x, next) + 4, bolt.y - 3, bolt.y + 3)) continue;
                if (closest == null || bolt.direction * (enemy.x - closest.x) < 0) closest = enemy;
            }
            bolt.x = next;
            bolt.remaining -= distance;
            if (closest != null || bolt.remaining <= 0 || next < 0 || next > WIDTH) {
                int damage = (int)Math.round(shotDamage() * bolt.power());
                if (bolt.rocket) skillCombat.rocket(bolt.x, bolt.y, damage, closest);
                else if (closest != null) hit(closest, damage, 5 * bolt.direction);
                iterator.remove();
            }
        }
    }

    void show(Effect effect) { effects.add(effect); }

    void hit(Enemy enemy, int damage, int recoil) {
        if (enemy.health <= 0) return;
        if (enemy.finalBoss != null) {
            if (enemy.finalBoss.armored()) damage = Math.max(1, (damage + 1) / 2);
            recoil = 0;
        }
        // Merge rapid pulses from beams and blast echoes into one readable damage number.
        enemy.recentDamage = (enemy.hitAge < .26 ? enemy.recentDamage : 0) + Math.min(enemy.health, damage);
        enemy.health -= damage;
        sounds.accept(enemy.health <= 0 ? SoundCue.DELETE : SoundCue.HIT);
        if (!enemy.windingUp())
            enemy.x = Math.clamp(enemy.x + recoil, -enemy.size / 2.0, CORE_X - 25 - enemy.size / 2.0);
        enemy.hitAge = 0;
        effects.add(new Effect(enemy.health <= 0 ? EffectType.DELETE : EffectType.HIT,
                enemy.x, enemy.centerY(), effectTime(), enemy.health <= 0 ? enemy : null));
        if (enemy.health <= 0) {
            if (path == SkillPath.FIRE && skillRank >= 2 && enemy.burning()) skillCombat.spread(enemy);
            kills++;
            coins += enemy.type.bounty;
            if (enemy.type.bounty > 0) sounds.accept(SoundCue.COIN);
            waveCoins += enemy.type.bounty;
        }
    }

    private void moveEnemies() {
        int active = enemies.size();
        for (int i = 0; i < active; i++) {
            var enemy = enemies.get(i);
            enemy.hitAge += STEP;
            enemy.shotRecoil = Math.max(0, enemy.shotRecoil - STEP);
            if (enemy.stun > 0) { enemy.stun -= STEP; continue; }
            enemy.attackDelay -= STEP;
            boolean ranged = enemy.type == MonsterType.RANGED;
            double coreStop = ranged ? firingPosition(enemy, CORE_X, GROUND - 30) : CORE_X - 25 - enemy.size / 2.0;
            double stop = ranged && !downed() ? Math.min(coreStop, firingPosition(enemy, x, footY - HERO_HEIGHT / 2)) : coreStop;
            double next = enemy.telegraphing() ? enemy.x : Math.min(stop, enemy.x + enemy.speed * STEP);
            enemy.stride += (next - enemy.x) * 7 / enemy.size;
            enemy.x = next;
            if (enemy.type == MonsterType.WINGED)
                enemy.altitude = enemy.flightHeight * (.68 + .32 * Math.sin(time * 3.4 + enemy.id));
            if (enemy.boss != null && enemy.x > 0) updateBoss(enemy);
            if (enemy.finalBoss != null) updateFinalBoss(enemy);
            if (ranged) {
                enemy.firingStance = enemy.x >= stop;
                if (enemy.firingStance) aimAtDefenders(enemy, enemy.x >= coreStop);
                else {
                    enemy.aimAngle = 0;
                    enemy.shotDelay = Math.max(RANGED_CHARGE, enemy.shotDelay);
                }
            } else if (enemy.finalBoss == null && enemy.x >= stop && enemy.attackDelay <= 0) {
                coreHealth = Math.max(0, coreHealth - enemy.damage(config.coreDamage()));
                enemy.attackDelay = 1.2;
            }
            if (!downed() && !activeSkill.rushing() && immunity <= 0 && overlaps(enemy, x - HERO_WIDTH / 2, x + HERO_WIDTH / 2, footY - HERO_HEIGHT, footY)) {
                knockback = (x >= enemy.x ? 1 : -1) * 270;
                hurtHero(enemy.damage(8), .7);
            }
        }
    }

    /** First point along the enemy's rightward path inside the target's range circle. */
    private static double firingPosition(Enemy enemy, double targetX, double targetY) {
        double dy = targetY - enemy.centerY();
        if (Math.abs(dy) > RANGED_REACH) return Double.POSITIVE_INFINITY;
        double reachX = Math.sqrt(RANGED_REACH * RANGED_REACH - dy * dy);
        double visibleX = Math.max(enemy.x, enemy.size / 2.0);
        if (visibleX > targetX + reachX) return Double.POSITIVE_INFINITY;
        return Math.max(visibleX, targetX - reachX);
    }

    private void aimAtDefenders(Enemy enemy, boolean coreInRange) {
        double dx = (coreInRange ? CORE_X : x) - enemy.x;
        double dy = (coreInRange ? GROUND - 30 : footY - HERO_HEIGHT / 2) - enemy.centerY();
        enemy.aimAngle = Math.atan2(dy, dx);
        enemy.shotDelay -= STEP;
        if (enemy.shotDelay > 0) return;
        double barrel = Math.min(Enemy.BARREL_TIP * enemy.size / 48.0, Math.hypot(dx, dy));
        double cos = Math.cos(enemy.aimAngle), sin = Math.sin(enemy.aimAngle);
        double sx = enemy.x + barrel * cos, sy = enemy.centerY() + barrel * sin;
        enemyShots.add(new EnemyShot(sx, sy, enemy.aimAngle,
                enemy.damage(7), enemy.damage(config.coreDamage())));
        enemy.shotRecoil = RANGED_RECOIL;
        enemy.shotDelay = 2.2;
    }

    private void moveEnemyShots() {
        var iterator = enemyShots.iterator();
        while (iterator.hasNext()) {
            var shot = iterator.next();
            shot.advance();
            boolean crossesHero = !downed() && shot.crosses(x - HERO_WIDTH / 2, footY - HERO_HEIGHT, HERO_WIDTH, HERO_HEIGHT);
            if (!crossesHero) shot.passingHero = false;
            else if (evading()) {
                shot.passingHero = true;
                if (!dodgeShown) {
                    dodgeShown = true;
                    sound(SoundCue.DODGE);
                    effects.add(new Effect(EffectType.DODGE, x, footY - HERO_HEIGHT / 2, effectTime(), null,
                            x - dashFacing * 24, footY - HERO_HEIGHT / 2, 0));
                }
            }
            if (crossesHero && !shot.passingHero) {
                if (immunity <= 0) {
                    hurtHero(shot.heroDamage, .45);
                    if (!downed() && shot.kind == EnemyShot.Kind.ICE) chillTicks = 78;
                }
            } else if (shot.crosses(CORE_X - 22, GROUND - 68, 44, 68)) {
                coreHealth = Math.max(0, coreHealth - shot.coreDamage);
            } else if (!shot.expired()) continue;
            iterator.remove();
        }
    }

    public List<EnemyShot> enemyShots() { return enemyShotView; }

    private void updateFinalBoss(Enemy enemy) {
        FinalBoss boss = enemy.finalBoss;
        if (boss.kind != FinalBoss.Kind.LINUX && boss.warning() == null)
            enemy.altitude = Math.min(enemy.flightHeight, 10 + 6 * Math.sin(time * 2));
        boolean heroNear = !downed() && Math.abs(x - enemy.x) <= 330;
        double aimX = heroNear ? x : CORE_X, aimY = heroNear ? footY - HERO_HEIGHT / 2 : GROUND - 30;
        var cast = boss.step(enemy.health, enemy.maxHealth, enemy.x, enemy.centerY(), aimX, aimY,
                heroNear || CORE_X - enemy.x <= 330);
        if (!downed() && boss.frostActive() && Math.abs(x - boss.frostX()) <= FinalBoss.FROST_RADIUS && footY > GROUND - 10)
            chillTicks = Math.max(chillTicks, 12);
        if (boss.terminalFires())
            bossShot(enemy, EnemyShot.Kind.CODE, boss.terminalX(), GROUND - 25, aimX, aimY);
        if (cast == null) return;
        sounds.accept(SoundCue.CAST);
        double sx = boss.originX(), sy = boss.originY(), tx = boss.targetX(), ty = boss.targetY();
        switch (cast) {
            case LASER -> {
                int radius = boss.phase() == 3 ? 5 : 2;
                effects.add(new Effect(EffectType.PRISM_BEAM, sx, sy, effectTime(), null, tx, ty, radius));
                var heroBox = new java.awt.geom.Rectangle2D.Double(x - HERO_WIDTH / 2 - radius, footY - HERO_HEIGHT - radius,
                        HERO_WIDTH + 2 * radius, HERO_HEIGHT + 2 * radius);
                var coreBox = new java.awt.geom.Rectangle2D.Double(CORE_X - 22 - radius, GROUND - 68 - radius,
                        44 + 2 * radius, 68 + 2 * radius);
                bossDamage(heroBox.intersectsLine(sx, sy, tx, ty), coreBox.intersectsLine(sx, sy, tx, ty),
                        enemy, boss.phase() == 3 ? 11 : 8);
            }
            case SHOCKWAVE, ZOOM -> {
                boolean shock = cast == FinalBoss.Attack.SHOCKWAVE;
                double center = shock ? sx : tx;
                int radius = shock ? FinalBoss.SHOCK_RADIUS : FinalBoss.ZOOM_RADIUS;
                effects.add(new Effect(shock ? EffectType.BLUE_WAVE : EffectType.ZOOM, center, GROUND,
                        effectTime(), null, center, GROUND, radius));
                bossDamage(Math.abs(x - center) <= radius + HERO_WIDTH / 2 && footY >= GROUND - (shock ? 18 : 50),
                        Math.abs(CORE_X - center) <= radius + 22, enemy, 9);
            }
            case POPUPS -> {
                for (int offset : new int[]{-18, 18}) {
                    var popup = createEnemy(MonsterType.POPUP, 1, boss.kind, enemy.waveStrengthLevel);
                    popup.x = enemy.x + offset;
                    enemies.add(popup);
                }
                effects.add(new Effect(EffectType.SUMMON, sx, sy, effectTime()));
            }
            case ICE -> bossVolley(enemy, EnemyShot.Kind.ICE, cast);
            case CODE -> bossVolley(enemy, EnemyShot.Kind.CODE, cast);
            case WINDOW -> bossVolley(enemy, EnemyShot.Kind.WINDOW, cast);
            case MISSILE -> bossVolley(enemy, EnemyShot.Kind.MISSILE, cast);
            case FREEZE, TERMINAL -> { /* Timed field and emitter are owned by the boss. */ }
        }
    }

    private void bossVolley(Enemy enemy, EnemyShot.Kind kind, FinalBoss.Attack cast) {
        var b = enemy.finalBoss;
        bossShot(enemy, kind, b.originX(), b.originY(), b.targetX(), b.targetY());
        double spread = b.spread(cast);
        if (spread > 0) {
            for (int side : new int[]{-1, 1}) {
                var aim = b.aim(side * spread);
                bossShot(enemy, kind, b.originX(), b.originY(), aim.x, aim.y);
            }
        }
    }

    private void bossDamage(boolean hitsHero, boolean hitsCore, Enemy enemy, int base) {
        if (hitsHero && !downed() && immunity <= 0) {
            hurtHero(enemy.damage(base), .55);
        }
        if (hitsCore) {
            coreHealth = Math.max(0, coreHealth - enemy.damage(config.coreDamage()));
        }
    }

    private void bossShot(Enemy enemy, EnemyShot.Kind kind, double sx, double sy, double tx, double ty) {
        enemyShots.add(new EnemyShot(sx, sy, tx, ty, enemy.damage(7), enemy.damage(config.coreDamage()), kind));
    }

    private void updateBoss(Enemy enemy) {
        var action = enemy.boss.step(enemy.health * 2L <= enemy.maxHealth);
        if (action != FolderBoss.Action.NONE) sounds.accept(SoundCue.CAST);
        switch (action) {
            case SUMMON -> {
                for (int offset : new int[]{-18, 18}) {
                    var mini = createEnemy(MonsterType.MINI, 1, finalKind, enemy.waveStrengthLevel);
                    mini.x = enemy.x + offset;
                    enemies.add(mini);
                }
                effects.add(new Effect(EffectType.SUMMON, enemy.x, GROUND - enemy.size / 2.0, effectTime()));
            }
            case SHOCK -> {
                effects.add(new Effect(EffectType.SHOCK, enemy.x, GROUND, effectTime()));
                if (!downed() && Math.abs(x - enemy.x) <= SHOCK_RANGE && footY >= GROUND - 22 && immunity <= 0) {
                    knockback = x >= enemy.x ? 500 : -500;
                    hurtHero(enemy.damage(18), .8);
                }
                if (CORE_X - enemy.x <= SHOCK_RANGE)
                    coreHealth = Math.max(0, coreHealth - enemy.damage(config.coreDamage()));
            }
            case NONE -> { }
        }
    }

    public Mode mode() { return shopOpen && (mode == Mode.PLAYING || intermission()) ? Mode.SHOP : mode; }
    public boolean ticking() { return mode == Mode.PLAYING || intermission(); }
    public GameConfig config() { return config; }
    public double x() { return x; }
    public double footY() { return footY; }
    public int facing() { return facing; }
    public int swingFacing() { return swingFacing; }
    public double swing() { return swing; }
    public int rounds() { return rounds; }
    public double reload() { return reload; }
    public double flash() { return Math.max(0, recoilTime - (RECOIL_TIME - FLASH_TIME)); }
    public int magazineSize() { return MAGAZINE + bonus(Upgrade.MAGAZINE); }
    /** Exposure on the six-frame pistol strip, or -1 when locomotion can take over. */
    public int pistolFrame() {
        if (aimTicks > 0) return aimTicks == AIM_TICKS ? 0 : aimTicks > 1 ? 1 : 2;
        if (recoilTime <= 0) return -1;
        if (flash() > 0) return 3;
        return recoilTime > .05 ? 4 : 5;
    }
    public int reloadFrame() {
        double elapsed = RELOAD_TIME - reload - RECOIL_TIME;
        return Math.clamp((int)(8 * elapsed / (RELOAD_TIME - RECOIL_TIME)), 0, 7);
    }
    public int gunFacing() { return aimTicks > 0 || recoilTime > 0 ? shotFacing : facing; }
    public double muzzleX() { return x + gunFacing() * (recoilTime > 0 ? 19 : 21); }
    public double muzzleY() { return footY - (recoilTime > 0 ? 27 : 25); }
    public boolean recoiling() { return immunity > 0.48; }
    public double time() { return time; }
    public int coreHealth() { return coreHealth; }
    public int kills() { return kills; }
    public List<Enemy> enemies() { return enemyView; }
    public List<Bolt> bolts() { return boltView; }
    public List<Effect> effects() { return effectView; }
}
