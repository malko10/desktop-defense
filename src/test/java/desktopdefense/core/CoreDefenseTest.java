package desktopdefense.core;

import desktopdefense.input.Controls;
import desktopdefense.save.SaveData.Boundary;
import desktopdefense.save.SaveData.Checkpoint;
import desktopdefense.save.SaveData.PlayerPosition;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static desktopdefense.core.GameConfig.*;
import static desktopdefense.core.MonsterType.*;
import static org.junit.jupiter.api.Assertions.*;

class CoreDefenseTest {
    private static final Controls ATTACK = new Controls(false, false, false, true);
    private static final Controls RIGHT = new Controls(false, true, false, false);
    private static final Controls HEAL = new Controls(false, false, false, false, false, 0, false, true);

    private Game encounter(MonsterType type) {
        var wave = Wave.of("test", Wave.group(1, 1, type));
        return new Game(new GameConfig(.32, 48, 80, 60, 3, 100, 8), List.of(wave, wave));
    }

    @Test void activeWaveShopAndHealingRequireTheCoreAndSpendKillIncomeImmediately() {
        var game = encounter(NORMAL);
        game.restore(new Checkpoint(Hero.IAN, Boundary.WAVE_START, 1, 35, 0, 62, 80, 0, 0, 0, Map.of(), null, 0));
        var start = game.checkpoint();
        for (int i = 0; i < 60; i++) game.step(HEAL);
        assertEquals(62, game.heroHealth());
        game.step(CampaignPlay.SHOP);
        assertEquals(Game.Mode.PLAYING, game.mode());
        while (!game.nearCore()) game.step(RIGHT);
        for (int i = 0; i < 14; i++) game.step(HEAL);
        game.step(Controls.NONE);
        assertEquals(62, game.heroHealth());
        for (int i = 0; i < 15; i++) game.step(HEAL);
        assertEquals(65, game.heroHealth());
        assertEquals(80, game.coreHealth());
        var target = game.enemies().getFirst();
        game.hit(target, target.maxHealth(), 0);
        game.hit(target, target.maxHealth(), 0);
        assertEquals(45, game.coins());
        assertEquals(10, game.waveCoins());
        game.step(CampaignPlay.SHOP);
        assertTrue(game.intermission());
        assertEquals(45, game.coins());
        assertEquals(Game.Mode.SHOP, game.mode());
        assertTrue(game.buy(Upgrade.JUMP));
        assertEquals(0, game.coins());
        double shopX = game.x();
        game.activate();
        assertEquals(Game.Mode.PLAYING, game.mode());
        assertEquals(shopX, game.x());
        game.step(CampaignPlay.SHOP);
        assertEquals(Game.Mode.SHOP, game.mode());
        double time = game.time();
        for (int i = 0; i < 240; i++) game.step(HEAL);
        assertEquals(game.heroMax(), game.heroHealth());
        assertTrue(game.time() > time);
        assertEquals(80, game.coreHealth());
        game.step(CampaignPlay.SHOP);
        assertEquals(Game.Mode.PLAYING, game.mode());
        assertEquals(Boundary.WAVE_START, game.checkpoint().boundary());
        assertNotSame(start, game.checkpoint());
    }

    @Test void healingFeedbackTracksTheActualAmountIncludingTheLastHitPoint() {
        var game = encounter(NORMAL);
        game.restore(new Checkpoint(Hero.IAN, Boundary.INTERMISSION, 1, 0, 0, 96, 100, 0, 0, 0, Map.of(), null, 0));
        for (int i = 0; i < 14; i++) game.step(HEAL);
        assertTrue(game.healing());
        assertEquals(0, game.healPulse());
        game.step(HEAL);
        assertEquals(99, game.heroHealth());
        assertEquals(3, game.lastHealAmount());
        assertEquals(1, game.healPulse());
        for (int i = 0; i < 15; i++) game.step(HEAL);
        assertEquals(100, game.heroHealth());
        assertEquals(1, game.lastHealAmount());
        assertTrue(game.healHeld());
        assertFalse(game.healing());
        for (int i = 0; i < 20; i++) game.step(HEAL);
        assertEquals(0, game.healPulse());
        game.step(Controls.NONE);
        assertFalse(game.healHeld());
    }

    @Test void skippingTheWaitStartsExactlyOneWaveAndVictoryHasNoCountdown() {
        var game = encounter(NORMAL);
        game.activate();
        for (int wave = 1; wave <= 2; wave++) {
            game.step(Controls.NONE);
            var foe = game.enemies().getFirst();
            game.hit(foe, foe.maxHealth(), 0);
            assertEquals(wave * NORMAL.bounty, game.coins());
            game.step(Controls.NONE);
            if (wave == 1) {
                assertTrue(game.intermission());
                assertFalse(game.nearCore());
                assertEquals(8, game.secondsToWave());
                game.activate();
                game.activate();
                assertEquals(2, game.waveNumber());
                assertEquals(Game.Mode.PLAYING, game.mode());
            }
        }
        for (int i = 0; i < 600; i++) game.step(Controls.NONE);
        assertEquals(Game.Mode.VICTORY, game.mode());
        assertEquals(2 * NORMAL.bounty, game.coins());
    }

    @Test void purchaseDuringCombatAndPartialBountiesRollBackTogetherOnRetry() {
        var wave = Wave.of("shop", Wave.group(3, 1, NORMAL));
        var game = new Game(GameConfig.load(), List.of(wave, wave));
        game.restore(new Checkpoint(Hero.IAN, Boundary.WAVE_START, 1, 35, 0, 80, 100, 0, 0, 0, Map.of(), null, 0));
        game.step(Controls.NONE);
        game.hit(game.enemies().getFirst(), 999, 0);
        while (!game.nearCore()) game.step(RIGHT);
        game.step(CampaignPlay.SHOP);
        assertTrue(game.buy(Upgrade.JUMP));
        assertEquals(0, game.coins());
        game.restore(game.checkpoint());
        assertEquals(0, game.level(Upgrade.JUMP));
        assertEquals(35, game.coins());
        assertEquals(0, game.kills());
        assertEquals(3, game.remaining());
    }

    @Test void aimedShotTravelsThroughSwordRangeAndCanBeDodgedByJumping() {
        for (boolean dodge : new boolean[]{false,true}) {
            var game = encounter(RANGED);
            game.activate();
            while (game.enemyShots().isEmpty() && game.time() < 20) game.step(Controls.NONE);
            assertFalse(game.enemyShots().isEmpty());
            var shot = game.enemyShots().getFirst();
            boolean jump = false;
            while (game.enemyShots().contains(shot)) {
                boolean close = Math.abs(shot.x() - game.x()) < 76;
                boolean takeoff = dodge && close && !jump;
                jump |= takeoff;
                game.step(takeoff ? new Controls(false,false,true,true) : ATTACK);
            }
            assertEquals(dodge ? 100 : 93, game.heroHealth());
            assertEquals(100, game.coreHealth());
        }
    }

    @Test void gunnerPlantsItsFeetAtTheRangeBoundaryForSuccessiveShots() {
        var game = encounter(RANGED);
        game.activate();
        game.step(Controls.NONE);
        var gunner = game.enemies().getFirst();
        assertEquals(Game.Motion.WALK, gunner.motion());
        for (int i = 0; i < 900 && !gunner.firingStance(); i++) game.step(Controls.NONE);
        assertTrue(gunner.firingStance());
        double stop = gunner.x(), stride = gunner.stride();
        assertEquals(Game.RANGED_REACH, Math.hypot(game.x() - stop,
                game.footY() - Game.HERO_HEIGHT / 2 - gunner.centerY()), 1e-7);
        int shots = 0;
        boolean charged = false;
        for (int i = 0; i < 240; i++) {
            game.step(Controls.NONE);
            assertEquals(stop, gunner.x());
            assertEquals(stride, gunner.stride());
            assertEquals(Game.Motion.IDLE, gunner.motion());
            if (gunner.shotCharge() > .9) charged = true;
            if (gunner.shotRecoil() == 1) {
                assertTrue(charged);
                assertFalse(game.enemyShots().isEmpty());
                charged = false;
                shots++;
            }
        }
        assertEquals(2, shots);
    }

    @Test void nearbyGunnerEntersTheScreenBeforeFiringAndCanAimBackAfterKnockback() {
        var game = encounter(RANGED);
        game.restore(new Checkpoint(Hero.IAN, Boundary.WAVE_START, 1, 0, 0, 100, 100, 0, 0, 0,
                Map.of(), null, 0, new PlayerPosition(180, GROUND, 0, -1, 0, false)));
        game.step(Controls.NONE);
        var gunner = game.enemies().getFirst();
        assertFalse(gunner.firingStance());
        for (int i = 0; i < 120 && !gunner.firingStance(); i++) game.step(Controls.NONE);
        assertTrue(gunner.firingStance());
        assertEquals(gunner.size() / 2.0, gunner.x());
        game.hit(gunner, 1, 250);
        double stop = gunner.x();
        for (int i = 0; i < 90 && game.enemyShots().isEmpty(); i++) game.step(Controls.NONE);
        var shot = game.enemyShots().getFirst();
        assertEquals(stop, gunner.x());
        assertTrue(Math.cos(shot.angle()) < 0);
        assertTrue(shot.x() < stop);
        for (int i = 0; i < 60 && game.enemyShots().contains(shot); i++) game.step(Controls.NONE);
        assertEquals(93, game.heroHealth());
    }

    @Test void losingRangeDuringChargeResumesTheMarchAndReacquiringTelegraphsAgain() {
        var game = encounter(RANGED);
        game.activate();
        game.step(Controls.NONE);
        var gunner = game.enemies().getFirst();
        for (int i = 0; i < 1000 && gunner.shotCharge() < .85; i++) game.step(Controls.NONE);
        assertTrue(gunner.shotCharge() >= .85);
        double origin = gunner.x();
        for (int i = 0; i < 20; i++) {
            game.step(RIGHT);
            assertFalse(gunner.firingStance());
            assertEquals(0, gunner.shotCharge());
            assertEquals(Game.Motion.WALK, gunner.motion());
            assertTrue(game.enemyShots().isEmpty());
        }
        assertTrue(gunner.x() > origin);
        for (int i = 0; i < 180 && !gunner.firingStance(); i++) game.step(Controls.NONE);
        assertTrue(gunner.firingStance());
        for (int i = 0; i < 24; i++) {
            game.step(Controls.NONE);
            assertTrue(game.enemyShots().isEmpty());
        }
        for (int i = 0; i < 8 && game.enemyShots().isEmpty(); i++) game.step(Controls.NONE);
        assertFalse(game.enemyShots().isEmpty());
    }

    @Test void launcherAndReleasedBoltShareTheAimAtAnAirborneTarget() {
        var game = encounter(RANGED);
        game.activate();
        game.step(Controls.NONE);
        var gunner = game.enemies().getFirst();
        for (int i = 0; i < 900 && !gunner.firingStance(); i++) game.step(Controls.NONE);
        for (int i = 0; i < 30; i++) game.step(new Controls(true, false, false, false));
        for (int i = 0; i < 60 && gunner.shotCharge() < .55; i++) game.step(Controls.NONE);
        game.step(new Controls(false, false, true, false));
        for (int i = 0; i < 20 && game.enemyShots().isEmpty(); i++) game.step(Controls.NONE);
        var shot = game.enemyShots().getFirst();
        double aim = Math.atan2(game.footY() - Game.HERO_HEIGHT / 2 - gunner.centerY(), game.x() - gunner.x());
        assertTrue(aim < -.1);
        assertEquals(aim, gunner.aimAngle(), 1e-9);
        assertEquals(aim, shot.angle(), 1e-9);
        double travel = Math.hypot(shot.x() - gunner.x(), shot.y() - gunner.centerY());
        assertEquals(Game.Enemy.BARREL_TIP * gunner.size() / 48.0 + 208 * STEP, travel, 1e-7);
    }

    @Test void rangedEnemyAttacksCoreFromAStandOffDistance() {
        var game = encounter(RANGED);
        game.activate();
        for (int i = 0; i < 1600 && game.coreHealth() == 100; i++) game.step(RIGHT);
        assertEquals(92, game.coreHealth());
        var gunner = game.enemies().getFirst();
        assertTrue(gunner.firingStance());
        assertEquals(Game.RANGED_REACH, Math.hypot(CORE_X - gunner.x(), GROUND - 30 - gunner.centerY()), 1e-7);
        assertEquals(100, game.heroHealth());
    }

    @Test void flightHeightAffectsActualGroundAndAirborneBullets() {
        boolean missed = false, hit = false, jumpHit = false;
        for (int offset = 0; offset < 100 && !(missed && hit && jumpHit); offset += 3) {
            for (boolean jump : new boolean[]{false,true}) {
                var game = encounter(WINGED);
                game.chooseHero(Hero.LUA);
                game.activate();
                game.step(Controls.NONE);
                var foe = game.enemies().getFirst();
                while (game.x() - foe.x() > 260 - offset) game.step(Controls.NONE);
                if (jump) game.step(new Controls(false,false,true,false));
                game.step(ATTACK);
                for (int i = 0; i < 36; i++) game.step(Controls.NONE);
                boolean damaged = foe.health() < foe.maxHealth();
                missed |= !jump && !damaged;
                hit |= !jump && damaged;
                jumpHit |= jump && damaged;
                assertTrue(foe.footY() < GROUND - 15 && foe.footY() - foe.size() >= game.config().laneTop());
            }
        }
        assertTrue(missed && hit && jumpHit);
    }

    @Test void laterWavesIncreaseHealthMovementAndDamageButKeepBounties() {
        var config = GameConfig.load();
        for (var type : MonsterType.values()) {
            var first = new Game.Enemy(1,type,config,1,1);
            var late = new Game.Enemy(1,type,config,1,10);
            assertTrue(late.maxHealth() > first.maxHealth());
            assertTrue(late.damage(8) > first.damage(8));
        }
        var game = new Game(config);
        game.activate();
        game.step(Controls.NONE);
        var first = game.enemies().getFirst();
        double speed = (first.x() + first.size()/2.0) / STEP;
        game.restore(new Checkpoint(Hero.IAN,Boundary.WAVE_START,9,0,0,100,100,0,0,0,Map.of(),null,0));
        game.step(Controls.NONE);
        var late = game.enemies().getFirst();
        assertTrue((late.x() + late.size()/2.0) / (STEP * late.type().speed) > speed);
        assertEquals(NORMAL.bounty, RANGED.bounty);
        assertEquals(FAST.bounty, WINGED.bounty);
        assertEquals(List.of(50,70,90,95,170,150,200,185,220,295),
                Wave.CAMPAIGN.stream().map(w -> w.spawns().stream().mapToInt(s -> s.type().bounty).sum()).toList());
    }
}
