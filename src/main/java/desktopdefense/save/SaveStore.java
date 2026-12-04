package desktopdefense.save;

import com.google.gson.*;
import desktopdefense.core.Hero;
import desktopdefense.core.Upgrade;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

import static java.nio.file.StandardCopyOption.*;
import static java.nio.file.StandardOpenOption.*;

/** Replaces one versioned JSON snapshot. Concurrent game windows cannot silently replace newer progress. */
public final class SaveStore {
    private static final int MAX_BYTES = 1024 * 1024;
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).serializeNulls().setPrettyPrinting().create();
    private final Path file;
    private byte[] observed;
    private boolean unreadableFormat;

    public SaveStore(Path directory) { file = directory.toAbsolutePath().resolve("save.json"); }

    public static SaveStore forUser() {
        String override = System.getProperty("desktopdefense.dataDir");
        if (override != null) return new SaveStore(Path.of(override));
        var home = Path.of(System.getProperty("user.home"));
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        Path base;
        if (os.startsWith("windows")) base = appDirectory("LOCALAPPDATA", home.resolve("AppData/Local"));
        else if (os.contains("mac")) base = home.resolve("Library/Application Support");
        else base = appDirectory("XDG_DATA_HOME", home.resolve(".local/share"));
        return new SaveStore(base.resolve("DesktopDefense"));
    }

    private static Path appDirectory(String variable, Path fallback) {
        String value = System.getenv(variable);
        return value != null && Path.of(value).isAbsolute() ? Path.of(value) : fallback;
    }

    private byte[] current() throws IOException {
        try (var input = Files.newInputStream(file)) {
            return input.readNBytes(MAX_BYTES + 1);
        } catch (NoSuchFileException absent) { return null; }
    }

    public SaveData load() throws IOException {
        observed = current();
        unreadableFormat = false;
        if (observed == null) return null;
        if (observed.length > MAX_BYTES) {
            unreadableFormat = true;
            throw new IOException("저장 파일이 너무 큽니다.");
        }
        try {
            JsonObject object = JSON.fromJson(new String(observed, StandardCharsets.UTF_8), JsonObject.class);
            if (object == null || !object.has("version")) throw new JsonParseException("Missing version");
            int version = object.get("version").getAsInt();
            if (version < 1 || version > SaveData.VERSION) {
                unreadableFormat = true;
                throw new IOException("이 버전에서 읽을 수 없는 저장 파일입니다.");
            }
            requireFields(object, "sources", "run");
            if (!object.get("run").isJsonNull()) {
                requireFields(object.getAsJsonObject("run"), "boundary", "wave", "coins", "waveCoins",
                        "heroHealth", "coreHealth", "kills", "iconSequence", "time", "levels");
            }
            if (!object.get("run").isJsonNull()) {
                var run = object.getAsJsonObject("run");
                if (version == 1) migrateWeapon(run);
                if (version < 3) {
                    run.add("path", JsonNull.INSTANCE);
                    run.addProperty("skillRank", 0);
                } else requireFields(run, "path", "skillRank");
                if (version >= 6) requireFields(run, "respawnTicks", "healLockTicks");
            }
            object.addProperty("version", SaveData.VERSION);
            return JSON.fromJson(object, SaveData.class);
        } catch (RuntimeException ex) {
            unreadableFormat = true;
            throw new IOException("저장 파일이 손상되었습니다.", ex);
        }
    }

    // Old runs could buy both weapons. Keep the more upgraded weapon and refund the other at its paid prices.
    private static void migrateWeapon(JsonObject run) {
        var levels = run.getAsJsonObject("levels");
        int blade = oldLevel(levels, Upgrade.BLADE);
        int shot = oldLevel(levels, Upgrade.SHOT);
        Hero hero = shot > blade ? Hero.LUA : Hero.IAN;
        Upgrade unused = hero == Hero.IAN ? Upgrade.SHOT : Upgrade.BLADE;
        int coins = run.get("coins").getAsInt();
        for (int i = 0; i < (hero == Hero.IAN ? shot : blade); i++) coins = Math.addExact(coins, unused.cost(i));
        levels.remove(unused.name());
        run.addProperty("coins", coins);
        run.addProperty("hero", hero.name());
    }

    private static int oldLevel(JsonObject levels, Upgrade weapon) {
        if (!levels.has(weapon.name())) return 0;
        int level = levels.get(weapon.name()).getAsBigDecimal().intValueExact();
        if (level < 0 || level > weapon.limit) throw new JsonParseException("Invalid weapon level");
        return level;
    }

    private static void requireFields(JsonObject object, String... names) {
        for (String name : names) {
            if (!object.has(name)) throw new JsonParseException("Missing field " + name);
        }
    }

    public void write(SaveData data) throws IOException {
        byte[] bytes = JSON.toJson(data).getBytes(StandardCharsets.UTF_8);
        Path directory = file.getParent();
        Files.createDirectories(directory);
        try (var channel = FileChannel.open(directory.resolve("save.lock"), CREATE, WRITE);
             var lock = channel.tryLock()) {
            if (lock == null || !Arrays.equals(observed, current()))
                throw new IOException("다른 게임 창에서 저장한 진행이 있습니다. 게임을 다시 열어 주세요.");
            if (unreadableFormat) {
                Path backup = Files.createTempFile(directory, "save-original-", ".json");
                Files.copy(file, backup, REPLACE_EXISTING);
                unreadableFormat = false;
            }
            Path temp = Files.createTempFile(directory, "save-", ".tmp");
            try {
                try (var output = FileChannel.open(temp, WRITE)) {
                    var buffer = ByteBuffer.wrap(bytes);
                    while (buffer.hasRemaining()) output.write(buffer);
                    output.force(true);
                }
                try { Files.move(temp, file, ATOMIC_MOVE, REPLACE_EXISTING); }
                catch (AtomicMoveNotSupportedException ex) { Files.move(temp, file, REPLACE_EXISTING); }
                observed = bytes;
            } finally { Files.deleteIfExists(temp); }
        } catch (OverlappingFileLockException ex) {
            throw new IOException("다른 게임 창이 저장 중입니다.", ex);
        }
    }
}
