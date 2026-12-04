package desktopdefense.core;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

public record GameConfig(double laneFraction, int monsterSize, int monsterHealth,
                         double monsterSpeed, double spawnSeconds, int coreHealth, int coreDamage) {
    public static final int WIDTH = 1080;
    public static final int HEIGHT = 540;
    public static final int GROUND = 491;
    public static final int CORE_X = WIDTH - 80;
    public static final double STEP = 1.0 / 60;

    public static GameConfig load() {
        var config = new Properties();
        try (InputStream stream = GameConfig.class.getResourceAsStream("/config/game.properties")) {
            if (stream == null) throw new IllegalStateException("Missing game.properties");
            config.load(stream);
        } catch (IOException ex) {
            throw new IllegalStateException("Cannot read game.properties", ex);
        }
        return new GameConfig(Double.parseDouble(config.getProperty("battle.heightFraction")),
                Integer.parseInt(config.getProperty("monster.size")),
                Integer.parseInt(config.getProperty("monster.health")),
                Double.parseDouble(config.getProperty("monster.speed")),
                Double.parseDouble(config.getProperty("monster.spawnSeconds")),
                Integer.parseInt(config.getProperty("core.health")),
                Integer.parseInt(config.getProperty("core.hitDamage")));
    }

    public GameConfig {
        if (!(laneFraction >= 0.25 && laneFraction <= 0.50) || monsterSize < 10 || monsterSize > 64
                || monsterHealth < 1 || !(monsterSpeed > 0) || !(spawnSeconds >= 0.1)
                || coreHealth < 1 || coreDamage < 1) throw new IllegalArgumentException("Invalid game config");
    }

    public int laneTop() { return (int) (HEIGHT * (1 - laneFraction)); }
}
