package desktopdefense.core;

import java.util.List;

/** One specialization per run. Cleared milestones earn ranks even if the player spends them later. */
public enum SkillPath {
    FIRE(Hero.IAN, "화염검", "화염 참격", "불씨", "들불", "고대화염검",
            "베인 적이 두 번 화상을 입는다.", "K로 불꽃 검기를 날린다. 기본 공격은 화상 4회와 전이 효과.", "8초간 거대한 불꽃 검으로 4배 피해를 준다."),
    STORM(Hero.IAN, "뇌전검", "뇌전 돌진", "방전", "연쇄 낙뢰", "고대뇌전검",
            "검에 맞은 적에서 주변 한 적으로 번개가 튄다.", "K로 돌진하며 벤다. 기본 공격은 세 적까지 연쇄 기절.", "검을 꽂아 필드 전체에 8배 피해의 낙뢰를 내린다."),
    LASER(Hero.LUA, "레이저 총", "자기장 수류탄", "광선", "집속", "거대 레이저",
            "즉시 뻗는 광선이 두 적을 관통한다.", "K로 4회 기절시키는 자기장 전개. 4인 관통과 마지막 탄 1.7배.", "0.3초 충전 후 2초간 관통 빔 발사. 마지막 탄 피해 2배."),
    ROCKET(Hero.LUA, "로켓 총", "폭발 수류탄", "폭발탄", "광역 탄두", "공중지원",
            "느린 로켓이 명중하거나 사거리 끝에서 터진다.", "K로 탄 피해 5배의 광역 폭발. 로켓은 50% 피해로 재폭발.", "0.3초 무전 후 전장에 10회 폭격. 추가 폭발 피해 100%.");

    public final Hero hero;
    public final String title, activeName;
    public final List<String> nodes, descriptions;
    public static final List<Integer> MILESTONES = List.of(5, 7, 9);

    SkillPath(Hero hero, String title, String activeName, String first, String second, String third, String a, String b, String c) {
        this.hero = hero;
        this.title = title;
        this.activeName = activeName;
        nodes = List.of(first, second, third);
        descriptions = List.of(a, b, c);
    }

    public static int earned(int clearedWave) {
        int count = 0;
        for (int milestone : MILESTONES) if (clearedWave >= milestone) count++;
        return count;
    }
    public static List<SkillPath> choices(Hero hero) {
        return hero == Hero.IAN ? List.of(FIRE, STORM) : List.of(LASER, ROCKET);
    }
}
