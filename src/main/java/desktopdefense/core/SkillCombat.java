package desktopdefense.core;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import static desktopdefense.core.Game.*;
import static desktopdefense.core.GameConfig.*;

/** Specializations share the ordinary hit, bounty and wave-completion paths. */
final class SkillCombat {
    private final Game game;
    private record Echo(double x, double y, int radius, int damage, double due) {}
    private final ArrayList<Echo> echoes = new ArrayList<>();

    SkillCombat(Game game) { this.game = game; }
    void clear() { echoes.clear(); }

    void ignite(Enemy target) {
        if (!target.burning()) target.nextBurn = game.effectTime() + .30;
        target.burnTicks = game.skillRank() >= 2 ? 4 : 2;
    }

    void spread(Enemy source) {
        for (var other : game.enemies()) {
            if (other.health() > 0 && Math.hypot(other.x() - source.x(), other.centerY() - source.centerY()) <= 85) ignite(other);
        }
    }

    void tick() {
        if (game.path() == SkillPath.FIRE) {
            for (var foe : game.enemies()) {
                if (foe.health() <= 0 || !foe.burning() || game.effectTime() < foe.nextBurn) continue;
                game.hit(foe, Math.max(4, game.bladeDamage() / 5), 0);
                foe.burnTicks--;
                foe.nextBurn += .30;
                game.show(new Effect(EffectType.FLAME, foe.x(), foe.centerY(), game.effectTime()));
            }
        }
        var pending = echoes.iterator();
        while (pending.hasNext()) {
            var echo = pending.next();
            if (echo.due > game.effectTime()) continue;
            blast(echo.x, echo.y, echo.radius, echo.damage, null);
            pending.remove();
        }
    }

    void lightning(Enemy source) {
        var visited = new HashSet<Enemy>();
        visited.add(source);
        for (int hop = 0; hop < (game.skillRank() >= 2 ? 3 : 1); hop++) {
            Enemy next = null;
            double nearest = 135;
            for (var foe : game.enemies()) {
                double distance = Math.hypot(foe.x() - source.x(), foe.centerY() - source.centerY());
                if (foe.health() > 0 && !visited.contains(foe) && distance <= nearest) {
                    nearest = distance;
                    next = foe;
                }
            }
            if (next == null) break;
            game.show(new Effect(EffectType.LIGHTNING, source.x(), source.centerY(), game.effectTime(),
                    null, next.x(), next.centerY(), 0));
            game.hit(next, Math.max(1, game.bladeDamage() / 2), 0);
            if (game.skillRank() >= 2) next.stun = .45;
            visited.add(next);
            source = next;
        }
    }

    void laser() {
        double x = game.muzzleX(), y = game.muzzleY();
        int facing = game.gunFacing();
        double reach = Math.clamp(facing > 0 ? WIDTH - x : x, 0, SHOT_RANGE);
        var line = new ArrayList<Enemy>();
        for (var foe : game.enemies()) {
            double center = (foe.x() - x) * facing, half = foe.size() / 2.0;
            if (foe.health() > 0 && y >= foe.footY() - foe.size() - 2 && y <= foe.footY() + 2
                    && center + half >= 0 && center - half <= reach) line.add(foe);
        }
        line.sort(Comparator.comparingDouble(foe -> (foe.x() - x) * facing - foe.size() / 2.0));
        boolean charged = game.skillRank() >= 2 && game.rounds() == 1;
        int limit = game.skillRank() >= 2 ? 4 : 2;
        for (int i = 0; i < Math.min(limit, line.size()); i++) {
            var foe = line.get(i);
            double entry = Math.max(0, (foe.x() - x) * facing - foe.size() / 2.0);
            if (i + 1 == limit) reach = Math.min(reach, entry + foe.size() / 2.0);
            game.hit(foe, (int)Math.round(game.shotDamage() * shotPower(entry) * (charged ? (game.skillRank() == 3 ? 2.0 : 1.7) : 1)), 0);
        }
        game.show(new Effect(charged ? EffectType.OVERCHARGE : EffectType.BEAM, x, y, game.effectTime(),
                null, x + facing * reach, y, 0));
    }

    void rocket(double x, double y, int damage, Enemy contact) {
        int radius = game.skillRank() >= 2 ? 80 : 48;
        blast(x, y, radius, damage, contact);
        if (game.skillRank() >= 2) echoes.add(new Echo(x, y, radius, Math.max(1, game.skillRank() == 3 ? damage : damage / 2), game.effectTime() + .24));
    }

    private void blast(double x, double y, int radius, int damage, Enemy contact) {
        game.show(new Effect(EffectType.BLAST, x, y, game.effectTime(), null, x, y, radius));
        for (var foe : game.enemies()) {
            double dx = Math.max(0, Math.abs(foe.x() - x) - foe.size() / 2.0);
            double dy = Math.max(0, Math.abs(y - foe.centerY()) - foe.size() / 2.0);
            if (foe == contact || dx * dx + dy * dy <= radius * radius)
                game.hit(foe, foe == contact ? damage + damage / 3 : damage, 0);
        }
    }
}
