package desktopdefense.core;

import desktopdefense.input.Controls;
import desktopdefense.save.SaveData.Boundary;
import desktopdefense.save.SaveData.Checkpoint;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import java.util.Collections;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class SkillTreeTest {
    private static final Controls ATTACK = new Controls(false, false, false, true);

    @ParameterizedTest @EnumSource(SkillPath.class)
    void fullRunEarnsThreeRanksAndKeepsTheChosenPathOnRetry(SkillPath path) {
        var game = CampaignPlay.campaign(GameConfig.load());
        game.chooseHero(path.hero);
        game.activate();
        int learned = 0;
        for (int wave = 1; wave <= 10; wave++) {
            CampaignPlay.defend(game);
            assertFalse(game.learn(path));
            if (wave == 10) break;
            assertEquals(Game.Mode.WAVE_CLEAR, game.mode());
            CampaignPlay.visitShop(game);
            boolean award = SkillPath.MILESTONES.contains(wave);
            assertEquals(award ? 1 : 0, game.skillPoints());
            if (award) {
                for (var other : SkillPath.values()) {
                    if (other.hero != path.hero || (learned > 0 && other != path)) assertFalse(game.learn(other));
                }
                int coins = game.coins();
                assertTrue(game.learn(path));
                assertEquals(coins, game.coins());
                learned++;
                assertFalse(game.learn(path));
            }
            game.buy(path.hero.weapon);
            game.buy(Upgrade.RATE);
            CampaignPlay.resupply(game);
            game.activate();
            var restart = CampaignPlay.campaign(game.config());
            restart.restore(game.checkpoint());
            assertEquals(learned, restart.skillRank());
            assertEquals(learned == 0 ? null : path, restart.path());
            assertEquals(0, restart.skillPoints());
            game = restart;
        }
        assertEquals(Game.Mode.VICTORY, game.mode());
        assertEquals(3, game.skillRank());
        game.activate();
        assertEquals(0, game.skillRank());
        assertNull(game.path());
    }

    // Seed a late wave to isolate each specialization against a reproducible group of durable targets.
    private Game encounter(SkillPath path, int rank, int hp, double gap) {
        var wave = Wave.of("훈련", Wave.group(5, gap, MonsterType.NORMAL));
        var game = new Game(new GameConfig(.32, 40, hp, 60, 1, 500, 1), Collections.nCopies(10, wave));
        game.restore(new Checkpoint(path.hero, Boundary.WAVE_START, 10, 0, 0, 100, 500, 0, 0, 0,
                Map.of(), path, rank));
        game.step(Controls.NONE);
        for (int i = 0; i < 1000 && game.enemies().getFirst().x() < game.x() - (path.hero == Hero.IAN ? Game.MELEE_RANGE + 16 : 66); i++) game.step(Controls.NONE);
        assertEquals(5, game.enemies().size());
        return game;
    }

    @Test void fireSpreadsWhenBurnKillsAnEnemyOutsideTheNextTargetsMeleeReach() {
        var game = encounter(SkillPath.FIRE, 2, 22, 1.24);
        var first = game.enemies().getFirst();
        var second = game.enemies().get(1);
        game.step(ATTACK);
        for (int i = 0; i < 14; i++) game.step(Controls.NONE);
        assertTrue(first.burning());
        assertFalse(second.burning());
        for (int i = 0; i < 24 && game.kills() == 0; i++) game.step(Controls.NONE);
        assertEquals(1, game.kills());
        assertEquals(10, game.coins());
        assertTrue(second.burning());
        int hp = second.health();
        for (int i = 0; i < 20; i++) game.step(Controls.NONE);
        assertTrue(second.health() < hp);
    }

    @Test void finalLightningChainsThreeTimesAndStunsTheLastTarget() {
        var game = encounter(SkillPath.STORM, 2, 300, .6);
        game.step(ATTACK);
        for (int i = 0; i < 16 && game.effects().isEmpty(); i++) game.step(Controls.NONE);
        assertEquals(3, game.effects().stream().filter(e -> e.type() == Game.EffectType.LIGHTNING).count());
        var chained = game.enemies().get(3);
        assertTrue(chained.stun > 0);
        double position = chained.x();
        game.step(Controls.NONE);
        assertEquals(position, chained.x());
    }

    @Test void laserPenetrationGrowsAndTheLastRoundOvercharges() {
        for (int rank = 1; rank <= 3; rank++) {
            var game = encounter(SkillPath.LASER, rank, 500, .3);
            game.step(ATTACK);
            for (int i = 0; i < 4; i++) game.step(Controls.NONE);
            assertTrue(game.bolts().isEmpty());
            assertEquals(rank >= 2 ? 4 : 2, game.enemies().stream().filter(e -> e.health() < e.maxHealth()).count());
            if (rank >= 2) {
                for (int i = 0; i < 140 && game.reload() == 0; i++) game.step(ATTACK);
                assertTrue(game.effects().stream().anyMatch(e -> e.type() == Game.EffectType.OVERCHARGE));
                assertEquals(0, game.rounds());
            }
        }
    }

    @Test void rocketsChangeBlastRadiusAndOnlyTheLastRankEchoes() {
        for (int rank = 1; rank <= 3; rank++) {
            var game = encounter(SkillPath.ROCKET, rank, 500, .4);
            game.step(ATTACK);
            for (int i = 0; i < 4; i++) game.step(Controls.NONE);
            assertTrue(game.bolts().getFirst().rocket);
            for (int i = 0; i < 8; i++) game.step(Controls.NONE);
            var blasts = game.effects().stream().filter(e -> e.type() == Game.EffectType.BLAST).toList();
            assertFalse(blasts.isEmpty());
            assertEquals(rank == 1 ? 48 : 80, blasts.getFirst().radius());
            assertTrue(game.enemies().stream().filter(e -> e.health() < e.maxHealth()).count() >= 2);
            int hp = game.enemies().getFirst().health();
            for (int i = 0; i < 16; i++) game.step(Controls.NONE);
            assertEquals(rank >= 2, game.enemies().getFirst().health() < hp);
        }
    }

    @Test void bladePivotFollowsMovementDuringASwingAndKeepsItsAttackFacing() {
        var game = new Game(GameConfig.load());
        game.activate();
        game.step(ATTACK);
        double oldX = game.gripX(), oldY = game.gripY();
        game.step(new Controls(false, true, true, false));
        assertTrue(game.gripX() > oldX && game.gripY() < oldY);
        assertEquals(-1, game.swingFacing());
        assertTrue(game.bolts().isEmpty());
    }
}
