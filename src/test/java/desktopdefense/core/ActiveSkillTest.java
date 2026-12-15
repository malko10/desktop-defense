package desktopdefense.core;

import desktopdefense.input.Controls;
import desktopdefense.save.SaveData.Boundary;
import desktopdefense.save.SaveData.Checkpoint;
import desktopdefense.save.SaveData.PlayerPosition;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import static desktopdefense.core.GameConfig.*;
import static org.junit.jupiter.api.Assertions.*;

class ActiveSkillTest {
    private static final Controls K = new Controls(false,false,false,false,false,0,false,false,true);
    private static final Controls L = new Controls(false,false,false,false,false,0,false,false,false,true);
    private static final Controls LEFT = new Controls(true,false,false,false);
    private static final Controls RIGHT = new Controls(false,true,false,false);

    private Game restored(SkillPath path, int rank, int hp, int respawn) {
        var game = new Game(new GameConfig(.32, 36, 1000, 1, 12, 100, 8));
        game.restore(new Checkpoint(path.hero, Boundary.WAVE_START, 10, 100, 0, hp, 100, 0, 0, 0,
                Map.of(), path, rank, new PlayerPosition(CORE_X, GROUND, 0, -1, 0, false), respawn, 0));
        return game;
    }

    private Game arena(SkillPath path, int dir) {
        var game = restored(path, 3, 100, 0).practiceArena();
        while (game.x() > 515) game.step(LEFT);
        if (dir > 0) game.step(RIGHT);
        return game;
    }

    private Game.Enemy target(Game game, double x) {
        assertTrue(game.spawnPractice(MonsterType.NORMAL, null));
        var foe = game.enemies().getLast();
        game.hit(foe, 0, (int)Math.round(x - foe.x()));
        return foe;
    }

    private void advance(Game game, int ticks) {
        for (int i = 0; i < ticks; i++) game.step(Controls.NONE);
    }

    @Test void giantFlameBladeKeepsItsLengthAndStaysAboveTheGroundThroughoutTheCombo() {
        var game = arena(SkillPath.FIRE, 1);
        game.step(L);
        advance(game, AncientSword.DRAW_TICKS);
        var seen = java.util.EnumSet.noneOf(SwordStroke.class);
        for (int i = 0; i < 150; i++) {
            game.step(new Controls(false, false, false, true));
            if (game.swing() <= 0) continue;
            seen.add(game.stroke());
            var pose = game.swordPose();
            assertTrue(game.footY() + pose.tipY() <= GROUND);
            assertEquals(AncientSword.BLADE_LENGTH,
                    Math.hypot(pose.tipX() - pose.handX(), pose.tipY() - pose.handY()), 1e-6);
        }
        assertEquals(java.util.EnumSet.allOf(SwordStroke.class), seen);
    }

    @ParameterizedTest @ValueSource(ints = {-1, 1})
    void ancientFlameHitsWithItsBladeForEightSeconds(int direction) {
        var game = arena(SkillPath.FIRE, direction);
        var near = target(game, game.x() + direction * 83);
        var far = target(game, game.x() + direction * 185);
        game.step(L);
        assertEquals(480, game.ancientSword().fireTicks());
        assertEquals(0, game.activeSkill().cooldown());
        game.step(new Controls(false, false, false, true));
        advance(game, 17);
        assertEquals(near.maxHealth() - 4 * game.bladeDamage(), near.health());
        assertEquals(far.maxHealth(), far.health());
        game.pause();
        advance(game, 60);
        assertEquals(462, game.ancientSword().fireTicks());
        game.activate();
        advance(game, 462);
        game.step(L);
        assertEquals(0, game.ancientSword().fireTicks());
        assertTrue(game.ultimateCooldown() > 0);
    }

    @Test void plantedSwordStrikesBothEndsOfTheFieldOnImpact() {
        var game = arena(SkillPath.STORM, 1);
        var left = target(game, 40);
        var right = target(game, 900);
        game.step(L);
        advance(game, AncientSword.IMPACT_TICK - 1);
        assertTrue(game.effects().stream().noneMatch(e -> e.type() == Game.EffectType.STORM_IMPACT));
        assertEquals(left.maxHealth(), left.health());
        assertEquals(right.maxHealth(), right.health());
        game.step(Controls.NONE);
        advance(game, 4);
        for (var foe : java.util.List.of(left, right))
            assertEquals(foe.maxHealth() - 8 * game.bladeDamage(), foe.health());
        assertEquals(2, game.effects().stream().filter(e -> e.type() == Game.EffectType.THUNDER_PILLAR).count());
        var impact = game.effects().stream().filter(e -> e.type() == Game.EffectType.STORM_IMPACT).toList();
        assertEquals(1, impact.size());
        assertEquals(game.ancientSword().groundX(), impact.getFirst().x());
        assertEquals(GROUND, impact.getFirst().y());
    }

    @Test void flameBladeGrowsFromTheGripAndBurnsBackBeforeExpiry() {
        var game = arena(SkillPath.FIRE, 1);
        game.step(L);
        var sword = game.ancientSword();
        var normal = SwordStroke.DOWN.pose(0);
        double normalLength = Math.hypot(normal.tipX() - normal.handX(), normal.tipY() - normal.handY());
        for (int age = 0; age <= AncientSword.FIRE_DURATION; age++) {
            var pose = game.swordPose();
            double length = Math.hypot(pose.tipX() - pose.handX(), pose.tipY() - pose.handY());
            if (age == 0 || age == AncientSword.FIRE_DURATION) assertEquals(normalLength, length, 1e-6);
            else if (age < AncientSword.DRAW_TICKS || sword.fireTicks() < AncientSword.DISSOLVE_TICKS)
                assertTrue(length > normalLength && length < AncientSword.BLADE_LENGTH);
            else assertEquals(AncientSword.BLADE_LENGTH, length, 1e-6);
            game.step(Controls.NONE);
        }
    }

    @ParameterizedTest @EnumSource(SkillPath.class)
    void ultimateRequiresThirdRank(SkillPath path) {
        for (int rank : new int[]{2, 3}) {
            var game = restored(path, rank, 100, 0).practiceArena();
            game.step(L);
            assertEquals(rank == 3, game.ultimateCooldown() > 0);
            assertEquals(rank == 3 && path.hero == Hero.LUA, game.luaUltimate().path() == path);
        }
    }

    @ParameterizedTest @ValueSource(ints = {-1, 1})
    void giantLaserChargesThenPiercesEveryTargetForTwoSeconds(int dir) {
        var game = arena(SkillPath.LASER, dir);
        var targets = new java.util.ArrayList<Game.Enemy>();
        for (int distance : new int[]{65, 133, 202, 301, 376, 432})
            targets.add(target(game, game.x() + dir * distance));
        var behind = target(game, game.x() - dir * 85);
        game.step(L);
        advance(game, 17);
        assertTrue(targets.stream().allMatch(t -> t.health() == t.maxHealth()));
        game.pause();
        advance(game, 60);
        assertEquals(17, game.luaUltimate().age());
        game.activate();
        var tryAttack = new Controls(dir == 1, dir == -1, false, true, false, 0, false, false, true);
        double origin = game.x();
        game.step(tryAttack);
        assertEquals(18, game.luaUltimate().age());
        assertFalse(game.activeSkill().posing());
        assertEquals(origin, game.x());
        assertEquals(game.magazineSize(), game.rounds());
        for (var t : targets) assertEquals(t.maxHealth() - game.shotDamage(), t.health());
        advance(game, 59);
        var late = target(game, origin + dir * 270);
        advance(game, 60);
        assertTrue(game.luaUltimate().posing());
        for (var t : targets) assertEquals(t.maxHealth() - 20 * game.shotDamage(), t.health());
        assertEquals(late.maxHealth() - 10 * game.shotDamage(), late.health());
        game.step(Controls.NONE);
        assertNull(game.luaUltimate().path());
        assertEquals(behind.maxHealth(), behind.health());
        advance(game, 10);
        assertEquals(late.maxHealth() - 10 * game.shotDamage(), late.health());
    }

    @ParameterizedTest @ValueSource(ints = {-1, 1})
    void airSupportFinishesRadioCallThenCarpetsTheFieldFromTheCore(int dir) {
        var game = arena(SkillPath.ROCKET, dir);
        var targets = java.util.List.of(target(game, 18), target(game, 520), target(game, 941));
        game.step(L);
        advance(game, 17);
        assertTrue(game.luaUltimate().posing());
        assertFalse(game.luaUltimate().airborne());
        game.step(Controls.NONE);
        assertTrue(game.luaUltimate().airborne());
        assertFalse(game.luaUltimate().posing());
        assertTrue(game.luaUltimate().planeX() >= WIDTH);
        double origin = game.x();
        game.step(RIGHT);
        assertTrue(game.x() > origin);
        game.step(K);
        assertTrue(game.activeSkill().posing());
        var impacts = new java.util.LinkedHashSet<Double>();
        for (int tick = 0; tick < 240; tick++) {
            game.step(Controls.NONE);
            for (var fx : game.effects())
                if (fx.type() == Game.EffectType.AIRSTRIKE) impacts.add(fx.x());
        }
        assertNull(game.luaUltimate().path());
        assertEquals(10, impacts.size());
        var points = java.util.List.copyOf(impacts);
        assertTrue(points.getFirst() >= WIDTH - LuaUltimate.BLAST_RADIUS);
        assertTrue(points.getLast() <= LuaUltimate.BLAST_RADIUS);
        for (int i = 1; i < points.size(); i++) assertTrue(points.get(i) < points.get(i - 1));
        for (var t : targets) assertTrue(t.health() <= t.maxHealth() - 7 * game.shotDamage());
        assertEquals(game.coreMax(), game.coreHealth());
        assertEquals(0, game.kills());
    }

    @ParameterizedTest @EnumSource(value = SkillPath.class, names = {"LASER","ROCKET"})
    void shopInterruptsPreparationAndRefundClearsUltimate(SkillPath path) {
        var game = arena(path, 1);
        game.step(L);
        advance(game, 12);
        game.openPracticeShop();
        game.step(Controls.NONE);
        assertNull(game.luaUltimate().path());
        assertTrue(game.ultimateCooldown() > 0);
        game.refundPracticeSkills();
        assertEquals(0, game.ultimateCooldown());
        assertFalse(game.ultimateUnlocked());
    }

    @ParameterizedTest @EnumSource(SkillPath.class)
    void unlocksOnPurchasingSecondRankAndObservesCooldownAndPause(SkillPath path) {
        var game = restored(path, 1, 100, 0).practiceArena();
        game.step(K);
        assertNull(game.activeSkill().path());
        game.grantPracticePoint();
        game.openPracticeShop();
        assertTrue(game.learn(path));
        game.step(K);
        assertNull(game.activeSkill().path());
        game.activate();
        game.step(K);
        assertEquals(path, game.activeSkill().path());
        assertEquals(1, game.activeSkill().age());
        assertEquals(game.magazineSize(), game.rounds());
        game.pause();
        advance(game, 100);
        game.activate();
        assertEquals(1, game.activeSkill().age());
        for (int i = 1; i < ActiveSkill.COOLDOWN; i++) game.step(K);
        assertNull(game.activeSkill().path());
        assertEquals(0, game.activeSkill().cooldown());
        game.step(K);
        assertEquals(1, game.activeSkill().age());
    }

    @ParameterizedTest @ValueSource(ints = {-1, 1})
    void stormHitsTheWholeDashOnceThenCutsPastItsEndpoint(int dir) {
        var game = arena(SkillPath.STORM, dir);
        double origin = game.x();
        var first = target(game, origin + dir * 47);
        var middle = target(game, origin + dir * 94);
        var tip = target(game, origin + dir * 207);
        var behind = target(game, origin - dir * 80);
        game.step(K);
        advance(game, ActiveSkill.DASH_START - 2);
        assertEquals(origin, game.x());
        assertEquals(first.maxHealth(), first.health());
        advance(game, ActiveSkill.DASH_END - ActiveSkill.DASH_START + 1);
        assertEquals(origin + dir * 168, game.x(), 1e-6);
        assertEquals(first.maxHealth() - 2 * game.bladeDamage(), first.health());
        assertEquals(middle.maxHealth() - 2 * game.bladeDamage(), middle.health());
        assertEquals(tip.maxHealth(), tip.health());
        game.step(Controls.NONE);
        assertTrue(tip.health() < tip.maxHealth());
        assertEquals(behind.maxHealth(), behind.health());
    }

    @Test void stormDashStopsAtTheScreenBoundaryAndAwardsEachKillOnce() {
        var game = arena(SkillPath.STORM, -1);
        while (game.x() > 95) game.step(LEFT);
        var enemy = target(game, 32);
        game.hit(enemy, enemy.health() - 1, 0);
        int balance = game.coins();
        game.step(K);
        advance(game, 70);
        assertEquals(Game.HERO_WIDTH / 2, game.x());
        assertEquals(1, game.kills());
        assertEquals(balance + MonsterType.NORMAL.bounty, game.coins());
    }

    @Test void fieryCrescentTravelsThroughSuccessiveTargets() {
        var game = arena(SkillPath.FIRE, 1);
        var near = target(game, game.x() + 102);
        var far = target(game, game.x() + 221);
        game.step(K);
        advance(game, ActiveSkill.FIRE_RELEASE - 1);
        assertEquals(near.maxHealth(), near.health());
        advance(game, 10);
        assertTrue(near.health() < near.maxHealth());
        assertEquals(far.maxHealth(), far.health());
        advance(game, 36);
        assertEquals(far.maxHealth() - 2 * game.bladeDamage(), far.health());
    }

    @ParameterizedTest @ValueSource(ints = {-1, 1})
    void enlargedCrescentClipsAnAirborneTargetWithItsUpperEdge(int dir) {
        var game = arena(SkillPath.FIRE, dir);
        game.spawnPractice(MonsterType.WINGED, null);
        var foe = game.enemies().getLast();
        game.hit(foe, 0, (int)Math.round(game.x() + dir * 145 - foe.x()));
        for (int i = 0; i < 120 && foe.footY() > GROUND - 45; i++) game.step(Controls.NONE);
        assertTrue(foe.footY() <= GROUND - 45);
        foe.stun = 2;
        game.step(K);
        advance(game, ActiveSkill.FIRE_RELEASE + 36);
        assertEquals(foe.maxHealth() - 2 * game.bladeDamage(), foe.health());
    }

    @ParameterizedTest @EnumSource(value = SkillPath.class, names = {"LASER", "ROCKET"})
    void thrownGrenadeArcsToTheFloorAndAppliesItsOwnAreaDamage(SkillPath path) {
        boolean magnetic = path == SkillPath.LASER;
        assertEquals(magnetic ? "자기장 수류탄" : "폭발 수류탄", path.activeName);
        var game = arena(path, -1);
        double origin = game.x();
        var near = target(game, origin - 235);
        var fringe = target(game, origin - 275);
        var far = target(game, origin - 375);
        game.step(K);
        advance(game, ActiveSkill.THROW - 1);
        double releaseY = game.activeSkill().y();
        advance(game, 10);
        assertTrue(game.activeSkill().y() < releaseY);
        assertTrue(game.activeSkill().x() < origin - 30);
        while (game.activeSkill().impactAge() < 0 && game.activeSkill().age() < 100) game.step(Controls.NONE);
        assertEquals(0, game.activeSkill().impactAge());
        assertEquals(GROUND, game.activeSkill().y());
        assertEquals(near.maxHealth(), near.health());
        int pulses = 0;
        while (game.activeSkill().path() != null) {
            int before = near.health();
            game.step(Controls.NONE);
            if (near.health() < before) {
                pulses++;
                assertEquals(game.shotDamage() * (magnetic ? 2 : 5), before - near.health());
                assertEquals(magnetic, near.stun > 0);
            }
        }
        assertEquals(magnetic ? 4 : 1, pulses);
        assertEquals(near.health(), fringe.health());
        assertEquals(far.maxHealth(), far.health());
        assertEquals(game.magazineSize(), game.rounds());
    }

    @Test void downedHealingAndBossIntroductionBlockCasting() {
        var dead = restored(SkillPath.FIRE, 3, 0, 200);
        dead.step(K);
        assertNull(dead.activeSkill().path());
        var hurt = restored(SkillPath.FIRE, 3, 70, 0);
        var healAndCast = new Controls(false,false,false,false,false,0,false,true,true);
        // The saved final wave begins with a boss entrance.
        hurt.step(K);
        assertNotNull(hurt.arrivingBoss());
        assertNull(hurt.activeSkill().path());
        advance(hurt, Game.BOSS_INTRO_TICKS);
        hurt.step(healAndCast);
        assertTrue(hurt.healing());
        assertNull(hurt.activeSkill().path());
        hurt.step(K);
        assertTrue(hurt.activeSkill().posing());
        hurt.step(healAndCast);
        assertNull(hurt.activeSkill().path());
    }
}

