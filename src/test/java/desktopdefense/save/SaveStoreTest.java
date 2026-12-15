package desktopdefense.save;

import desktopdefense.core.*;
import static desktopdefense.save.SaveData.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.*;
import java.util.*;

class SaveStoreTest {
    @TempDir Path dir;

    @Test void optionalMutePreferenceReadsOldSavesAndPreservesTheCheckpoint() throws IOException {
        var store = new SaveStore(dir);
        var original = sample();
        store.write(original);
        var file = dir.resolve("save.json");
        var json = com.google.gson.JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        json.remove("muted");
        json.remove("music");
        Files.writeString(file, json.toString());
        assertEquals(original, store.load());
        store.write(new SaveData(VERSION, original.config(), original.sources(), original.run(), true, true));
        var restored = new SaveStore(dir).load();
        assertTrue(restored.muted());
        assertTrue(restored.music());
        assertEquals(original.run(), restored.run());
    }

    @Test void oldLivingCheckpointsAndNewRespawnTimersRoundTrip() throws IOException {
        var store = new SaveStore(dir);
        var old = sample();
        store.write(old);
        Path file = dir.resolve("save.json");
        var json = com.google.gson.JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        json.addProperty("version", 5);
        json.getAsJsonObject("run").remove("respawnTicks");
        json.getAsJsonObject("run").remove("healLockTicks");
        Files.writeString(file, json.toString());
        assertEquals(old, store.load());
        var down = new Checkpoint(Hero.LUA, Boundary.WAVE_START, 2, 10, 0, 0, 40, 5, 5, 20,
                Map.of(), null, 0, new PlayerPosition(480, GameConfig.GROUND, 0, -1, 0, false), 574, 34);
        store.write(new SaveData(VERSION, old.config(), old.sources(), down));
        assertEquals(down, new SaveStore(dir).load().run());
    }

    private SaveData sample() {
        var config = GameConfig.load();
        var selected = Sources.of(List.of(dir.resolve("바탕 화면"), dir.resolve("한글 폴더 (2)")),
                List.of(dir.resolve("바탕 화면")));
        var checkpoint = new Checkpoint(Hero.IAN, Boundary.SHOP, 2, 75, 70, 118, 112, 12, 15, 43.5,
                Map.of(Upgrade.VITALITY, 1, Upgrade.ARMOR, 1, Upgrade.JUMP, 1), null, 0);
        return new SaveData(VERSION, config, selected, checkpoint);
    }

    @Test void missingFileSettingsOnlyAndUnicodeProgressRoundTrip() throws IOException {
        var store = new SaveStore(dir);
        assertNull(store.load());
        var save = sample();
        var settingsOnly = new SaveData(VERSION, save.config(), save.sources(), null);
        store.write(settingsOnly);
        assertEquals(settingsOnly, new SaveStore(dir).load());
        store.write(save);
        assertEquals(save, new SaveStore(dir).load());
        try (var files = Files.list(dir)) { assertTrue(files.noneMatch(p -> p.toString().endsWith(".tmp"))); }
    }

    @Test void versionOneRunKeepsItsStrongerWeaponAndRefundsTheOtherExactlyOnce() throws IOException {
        var save = sample();
        var store = new SaveStore(dir);
        store.write(save);
        Path file = dir.resolve("save.json");
        var json = com.google.gson.JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        json.addProperty("version", 1);
        var run = json.getAsJsonObject("run");
        run.remove("hero");
        var levels = run.getAsJsonObject("levels");
        levels.addProperty("BLADE", 1);
        levels.addProperty("SHOT", 2);
        Files.writeString(file, json.toString());
        var updated = store.load();
        assertEquals(Hero.LUA, updated.run().hero());
        assertEquals(save.run().coins() + Upgrade.BLADE.cost(0), updated.run().coins());
        assertEquals(0, updated.run().level(Upgrade.BLADE));
        assertEquals(2, updated.run().level(Upgrade.SHOT));
        assertEquals(json.toString(), Files.readString(file));
        store.write(updated);
        assertEquals(updated, new SaveStore(dir).load());
    }

    @Test void oldPostBossSaveReceivesBankedPointsAndLearnedRanksRoundTrip() throws IOException {
        var old = sample();
        var store = new SaveStore(dir);
        store.write(old);
        Path file = dir.resolve("save.json");
        var json = com.google.gson.JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        json.addProperty("version", 2);
        var run = json.getAsJsonObject("run");
        run.addProperty("wave", 9);
        run.remove("path"); run.remove("skillRank");
        Files.writeString(file, json.toString());
        var migrated = store.load();
        var game = new Game(migrated.config());
        game.restore(migrated.run());
        assertEquals(3, game.skillPoints());
        assertTrue(game.learn(SkillPath.FIRE));
        assertFalse(game.learn(SkillPath.STORM));
        store.write(new SaveData(VERSION, migrated.config(), migrated.sources(), game.checkpoint()));
        game.restore(new SaveStore(dir).load().run());
        assertEquals(2, game.skillPoints());
        assertEquals(SkillPath.FIRE, game.path());
        assertTrue(game.learn(SkillPath.FIRE));
        assertTrue(game.learn(SkillPath.FIRE));
        assertFalse(game.learn(SkillPath.FIRE));
    }

    @Test void malformedAndFutureVersionSurviveUntilExplicitReplacement() throws IOException {
        Path file = dir.resolve("save.json");
        for (String bad : List.of("{\"version\":1,", "{\"version\":99}", "null")) {
            Files.writeString(file, bad);
            var store = new SaveStore(dir);
            assertThrows(IOException.class, store::load);
            assertEquals(bad, Files.readString(file));
            store.write(sample());
            try (var backups = Files.newDirectoryStream(dir, "save-original-*.json")) {
                boolean preserved = false;
                for (Path backup : backups) preserved |= Files.readString(backup).equals(bad);
                assertTrue(preserved);
            }
            assertEquals(sample(), store.load());
        }
    }

    @Test void rejectsBrokenHealthAndUpgradeLevels() {
        var saved = sample();
        assertThrows(IllegalArgumentException.class, () -> new Checkpoint(Hero.IAN, Boundary.SHOP, 1, 0, 50,
                101, 100, 5, 5, 15, Map.of(), null, 0));
        assertThrows(IllegalArgumentException.class, () -> new Checkpoint(Hero.IAN, Boundary.SHOP, 1, 0, 50,
                90, 100, 5, 5, 15, Map.of(Upgrade.JUMP, 2), null, 0));
        assertThrows(IllegalArgumentException.class, () -> new SaveData(VERSION, saved.config(), null,
                new Checkpoint(Hero.IAN, Boundary.SHOP, 1, 0, 50, 100, 101, 5, 5, 15, Map.of(), null, 0)));
    }

    @Test void incompleteProgressIsReportedInsteadOfResettingTheBalance() throws IOException {
        new SaveStore(dir).write(sample());
        Path file = dir.resolve("save.json");
        var json = Files.readString(file).replaceFirst("\"coins\"\\s*:\\s*75,", "");
        Files.writeString(file, json);
        assertThrows(IOException.class, () -> new SaveStore(dir).load());
        assertEquals(json, Files.readString(file));
    }

    @Test void oversizedOriginalIsFullyBackedUpWhenStartingOver() throws IOException {
        var original = "x".repeat(1024 * 1024 + 128) + "end";
        Files.writeString(dir.resolve("save.json"), original);
        var store = new SaveStore(dir);
        assertThrows(IOException.class, store::load);
        store.write(sample());
        try (var backups = Files.newDirectoryStream(dir, "save-original-*.json")) {
            assertEquals(original, Files.readString(backups.iterator().next()));
        }
        assertEquals(sample(), new SaveStore(dir).load());
    }

    @Test void failedWriteLeavesPreviousCheckpointAndCanBeRetried() throws IOException {
        var store = new SaveStore(dir);
        var old = sample();
        store.write(old);
        var replacement = new SaveData(VERSION, old.config(), old.sources(), null);
        try (var channel = FileChannel.open(dir.resolve("save.lock"), StandardOpenOption.WRITE);
             var lock = channel.lock()) {
            assertThrows(IOException.class, () -> store.write(replacement));
            assertEquals(old, new SaveStore(dir).load());
        }
        store.write(replacement);
        assertEquals(replacement, new SaveStore(dir).load());
    }

    @Test void staleGameCannotOverwriteAnotherWindowsPurchase() throws IOException {
        var first = new SaveStore(dir);
        var second = new SaveStore(dir);
        var old = sample();
        first.write(old);
        second.load();
        var changed = new SaveData(VERSION, old.config(), Sources.of(List.of(), List.of()), old.run());
        first.write(changed);
        assertThrows(IOException.class, () -> second.write(old));
        assertEquals(changed, new SaveStore(dir).load());
    }
}
