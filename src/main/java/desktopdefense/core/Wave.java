package desktopdefense.core;

import java.util.ArrayList;
import java.util.List;
import static desktopdefense.core.MonsterType.*;

/** Intervals multiply the spawn interval in GameConfig. Each group ends with a short regrouping gap. */
public record Wave(String name, List<Spawn> spawns) {
    public record Spawn(MonsterType type, double interval) {}
    public Wave {
        spawns = List.copyOf(spawns);
        if (spawns.isEmpty()) throw new IllegalArgumentException("Empty wave");
    }

    static List<Spawn> group(int count, double interval, MonsterType... cycle) {
        var spawns = new ArrayList<Spawn>();
        for (int i = 0; i < count; i++)
            spawns.add(new Spawn(cycle[i % cycle.length], i == count - 1 ? 1.1 : interval));
        return spawns;
    }

    @SafeVarargs
    static Wave of(String name, List<Spawn>... groups) {
        var entries = new ArrayList<Spawn>();
        for (var group : groups) entries.addAll(group);
        return new Wave(name, entries);
    }

    public static final List<Wave> CAMPAIGN = List.of(
            of("첫 침입", group(5, 1, NORMAL)),
            of("파일 묶음", group(3, .45, NORMAL), group(4, .65, NORMAL, NORMAL, RANGED, NORMAL)),
            of("고속 접근", group(3, .8, NORMAL), group(4, .36, FAST, WINGED, FAST, FAST)),
            of("교차 진입", group(8, .58, FAST, RANGED, NORMAL, WINGED, NORMAL, NORMAL)),
            of("폴더 중간 보스", group(2, .45, NORMAL), group(1, 1, FOLDER)),
            of("중장갑 행렬", group(3, .9, TANK), group(6, .48, WINGED, NORMAL, FAST, RANGED)),
            of("혼합 대열", group(12, .48, RANGED, TANK, WINGED, NORMAL, TANK, FAST)),
            of("연속 돌진", group(6, .22, FAST, WINGED), group(7, .28, WINGED, FAST, RANGED)),
            of("압축 공세", group(4, .6, TANK, NORMAL), group(9, .35, WINGED, RANGED, TANK)),
            of("시스템 최종 방어선", group(1, 1, FINAL_BOSS)));
}
