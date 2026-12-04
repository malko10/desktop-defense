package desktopdefense.core;

import desktopdefense.input.Controls;
import desktopdefense.save.SaveData.*;
import desktopdefense.save.SaveData;
import desktopdefense.save.SaveStore;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CheckpointTest {
    private static final Controls FIRE = new Controls(false, false, false, true);

    private static Game relaunch(Game previous) {
        var fresh = new Game(previous.config());
        fresh.restore(previous.checkpoint());
        return fresh;
    }

    @Test void interruptedCombatRollsBackEveryPartialRewardAndRestoresShopPurchasesOnce() {
        var g = new Game(GameConfig.load());
        g.activate();
        for (int i = 0; i < 1800 && g.kills() == 0; i++) g.step(FIRE);
        assertTrue(g.coins() > 0);
        var first = relaunch(g);
        assertEquals(0, first.kills());
        assertEquals(0, first.coins());
        for (int i = 0; i < 3000 && first.mode() == Game.Mode.PLAYING; i++) first.step(FIRE);
        assertEquals(Game.Mode.WAVE_CLEAR, first.mode());
        var shop = relaunch(first);
        assertEquals(Game.Mode.WAVE_CLEAR, shop.mode());
        CampaignPlay.visitShop(shop);
        assertEquals(0, shop.remaining());
        assertEquals(50, shop.coins());
        assertTrue(shop.buy(Upgrade.JUMP));
        var bought = relaunch(shop);
        assertEquals(1, bought.level(Upgrade.JUMP));
        assertEquals(5, bought.coins());
        assertEquals(50, bought.waveCoins());
        assertFalse(bought.buy(Upgrade.JUMP));
        bought.activate();
        assertEquals(2, bought.waveNumber());
        bought.step(new Controls(true, false, false, false)); // Turn from the shop toward the incoming enemies.
        for (int i = 0; i < 2500 && bought.kills() == 5; i++) bought.step(FIRE);
        assertTrue(bought.kills() > 5);
        bought.pause();
        var restarted = relaunch(bought);
        assertEquals(2, restarted.waveNumber());
        assertEquals(Game.Mode.PLAYING, restarted.mode());
        assertEquals(5, restarted.kills());
        assertEquals(5, restarted.coins());
        assertEquals(0, restarted.waveCoins());
        assertEquals(1, restarted.level(Upgrade.JUMP));
        assertEquals(7, restarted.remaining());
        assertTrue(restarted.enemies().isEmpty());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void waveStartsAndReloadsAtTheCurrentPointInAJump(boolean automatic, @TempDir Path dir) throws Exception {
        var config = GameConfig.load();
        var saved = new Checkpoint(Hero.IAN, Boundary.INTERMISSION, 1, 50, 50, 100, config.coreHealth(),
                5, 5, 20, Map.of(), null, 0, new PlayerPosition(355, GameConfig.GROUND, 0, -1, 0, true));
        var game = new Game(config);
        var reference = new Game(config);
        game.restore(saved);
        reference.restore(saved);
        if (automatic) for (int i = 0; i < 479; i++) game.step(Controls.NONE);
        var jump = new Controls(false, true, true, false);
        game.step(jump);
        reference.step(jump);
        if (!automatic) game.activate();
        assertEquals(2, game.waveNumber());
        assertEquals(reference.x(), game.x());
        assertEquals(reference.footY(), game.footY());
        assertEquals(reference.facing(), game.facing());

        var store = new SaveStore(dir);
        store.write(new SaveData(SaveData.VERSION, config, null, game.checkpoint()));
        var reopened = new Game(config);
        reopened.restore(store.load().run());
        var right = new Controls(false, true, false, false);
        for (int i = 0; i < 12; i++) {
            reference.step(right);
            game.step(right);
            reopened.step(right);
            assertEquals(reference.x(), game.x());
            assertEquals(reference.footY(), game.footY());
            assertEquals(game.x(), reopened.x());
            assertEquals(game.footY(), reopened.footY());
        }
    }

    @Test void retryAfterDefeatUsesTheNextDesktopIcon() {
        var game = new Game(GameConfig.load());
        game.activate();
        for (int i = 0; i < 12000 && game.mode() == Game.Mode.PLAYING; i++) game.step(Controls.NONE);
        assertEquals(Game.Mode.GAME_OVER, game.mode());
        int lastIcon = game.enemies().stream().mapToInt(Game.Enemy::id).max().orElseThrow();
        game.restore(game.checkpoint());
        game.step(Controls.NONE);
        assertEquals(lastIcon + 1, game.enemies().getFirst().id());
    }

    @Test void completedCampaignCanReopenEndingAndStartFresh() {
        var saved = new Checkpoint(Hero.IAN, Boundary.VICTORY, 10, 102, 70, 120, 105, 98, 104, 185,
                java.util.Map.of(Upgrade.VITALITY, 1, Upgrade.ARMOR, 1, Upgrade.JUMP, 1), null, 0);
        var game = new Game(GameConfig.load());
        game.restore(saved);
        assertEquals(Game.Mode.VICTORY, game.mode());
        assertEquals(120, game.heroHealth());
        assertEquals(125, game.heroMax());
        assertEquals(105, game.coreHealth());
        assertEquals(130, game.coreMax());
        assertEquals(0, game.remaining());
        game.activate();
        assertEquals(1, game.waveNumber());
        assertEquals(0, game.level(Upgrade.JUMP));
        assertEquals(0, game.coins());
        assertEquals(Boundary.WAVE_START, game.checkpoint().boundary());
    }
}
