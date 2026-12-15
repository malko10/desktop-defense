package desktopdefense.save;

import desktopdefense.core.*;
import java.nio.file.Path;
import java.util.*;

/** A settings-only file has no run. The run contains committed progress, never live combat actors. */
public record SaveData(int version, GameConfig config, Sources sources, Checkpoint run, boolean muted, boolean music) {
    public static final int VERSION = 6;

    public SaveData(int version, GameConfig config, Sources sources, Checkpoint run) {
        this(version, config, sources, run, false);
    }

    public SaveData(int version, GameConfig config, Sources sources, Checkpoint run, boolean muted) {
        this(version, config, sources, run, muted, false);
    }

    public SaveData {
        Objects.requireNonNull(config);
        if (version != VERSION || !Double.isFinite(config.monsterSpeed()) || !Double.isFinite(config.spawnSeconds()))
            throw new IllegalArgumentException("Invalid save configuration");
        if (run != null) {
            if (run.wave > Wave.CAMPAIGN.size()
                    || ((run.boundary == Boundary.SHOP || run.boundary == Boundary.INTERMISSION) && run.wave == Wave.CAMPAIGN.size())
                    || (run.boundary == Boundary.VICTORY && run.wave != Wave.CAMPAIGN.size())
                    || run.coreHealth > (long) config.coreHealth() + run.level(Upgrade.ARMOR) * Upgrade.ARMOR.amount)
                throw new IllegalArgumentException("Invalid campaign state");
        }
    }

    public enum Boundary { WAVE_START, INTERMISSION, SHOP, VICTORY }

    public record Sources(List<String> roots, List<String> desktops) {
        public Sources {
            roots = List.copyOf(roots);
            desktops = List.copyOf(desktops);
            if (roots.size() > 4 || !roots.containsAll(desktops))
                throw new IllegalArgumentException("Invalid icon selection");
            for (String root : roots) {
                Path path = Path.of(root);
                if (!path.isAbsolute() || path.normalize().getParent() == null)
                    throw new IllegalArgumentException("Invalid icon folder");
            }
        }
        public static Sources of(List<Path> roots, List<Path> desktops) {
            return new Sources(roots.stream().map(Path::toString).toList(), desktops.stream().map(Path::toString).toList());
        }
        public List<Path> paths() { return roots.stream().map(Path::of).toList(); }
        public List<Path> desktopPaths() { return desktops.stream().map(Path::of).toList(); }
    }

    /** Foot position and jump state at a save boundary, in logical world coordinates. */
    public record PlayerPosition(double x, double footY, double verticalSpeed, int facing, int airJumpsUsed, boolean running) {
        public PlayerPosition {
            if (!Double.isFinite(x) || x < Game.HERO_WIDTH / 2 || x > GameConfig.WIDTH - Game.HERO_WIDTH / 2
                    || !Double.isFinite(footY) || footY < 0 || footY > GameConfig.GROUND
                    || !Double.isFinite(verticalSpeed) || Math.abs(verticalSpeed) > 1000
                    || Math.abs(facing) != 1 || airJumpsUsed < 0 || airJumpsUsed > Upgrade.JUMP.limit)
                throw new IllegalArgumentException("Invalid player position");
        }
    }

    public record Checkpoint(Hero hero, Boundary boundary, int wave, int coins, int waveCoins, int heroHealth,
                             int coreHealth, int kills, int iconSequence, double time, Map<Upgrade, Integer> levels,
                             SkillPath path, int skillRank, PlayerPosition position, int respawnTicks, int healLockTicks) {
        public Checkpoint(Hero hero, Boundary boundary, int wave, int coins, int waveCoins, int heroHealth,
                          int coreHealth, int kills, int iconSequence, double time, Map<Upgrade, Integer> levels,
                          SkillPath path, int skillRank, PlayerPosition position) {
            this(hero, boundary, wave, coins, waveCoins, heroHealth, coreHealth, kills, iconSequence, time,
                    levels, path, skillRank, position, 0, 0);
        }
        public Checkpoint(Hero hero, Boundary boundary, int wave, int coins, int waveCoins, int heroHealth,
                          int coreHealth, int kills, int iconSequence, double time, Map<Upgrade, Integer> levels,
                          SkillPath path, int skillRank) {
            this(hero, boundary, wave, coins, waveCoins, heroHealth, coreHealth, kills, iconSequence,
                    time, levels, path, skillRank, null);
        }

        public Checkpoint {
            Objects.requireNonNull(hero);
            Objects.requireNonNull(boundary);
            int cleared = boundary == Boundary.WAVE_START ? wave - 1 : wave;
            if ((path == null) != (skillRank == 0) || path != null && path.hero != hero
                    || skillRank < 0 || skillRank > SkillPath.earned(cleared))
                throw new IllegalArgumentException("Invalid skill progression");
            levels = Map.copyOf(levels);
            for (var entry : levels.entrySet()) {
                if (entry.getValue() < 0 || entry.getValue() > entry.getKey().limit)
                    throw new IllegalArgumentException("Invalid upgrade level");
            }
            int maxHealth = 100 + levels.getOrDefault(Upgrade.VITALITY, 0) * Upgrade.VITALITY.amount;
            if (wave < 1 || coins < 0 || waveCoins < 0 || kills < 0 || iconSequence < 0
                    || !Double.isFinite(time) || time < 0 || coreHealth < 1 || heroHealth < 0 || heroHealth > maxHealth
                    || respawnTicks < 0 || respawnTicks > Game.RESPAWN_TICKS || (heroHealth == 0) != (respawnTicks > 0)
                    || healLockTicks < 0 || healLockTicks > Game.HEAL_LOCK_TICKS)
                throw new IllegalArgumentException("Invalid checkpoint");
        }
        public int level(Upgrade upgrade) { return levels.getOrDefault(upgrade, 0); }
    }
}
