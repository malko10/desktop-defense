package desktopdefense.core;

/** Prices and per-level effects for the core shop. Repair is a repeatable service. */
public enum Upgrade {
    BLADE("검날 연마", "검 피해", 12, 25, 15, 5),
    SHOT("에너지 증폭", "탄 피해", 7, 30, 20, 5),
    RATE("무기 가속", "공격 속도(%)", 12, 35, 20, 5),
    VITALITY("생명력 강화", "최대 체력", 25, 25, 15, 5),
    SPEED("기동력 강화", "이동 속도", 24, 20, 15, 5),
    JUMP("점프 부스터", "공중 점프 횟수", 1, 45, 0, 1),
    ARMOR("코어 장갑", "코어 최대 체력", 30, 35, 20, 5),
    REPAIR("코어 수리", "코어 체력 회복", 35, 20, 0, 0),
    MAGAZINE("확장 탄창", "장탄 수", 1, 40, 25, 3);

    public final String title, effect;
    public final int amount, limit;
    private final int baseCost, increase;
    Upgrade(String title, String effect, int amount, int baseCost, int increase, int limit) {
        this.title = title;
        this.effect = effect;
        this.amount = amount;
        this.baseCost = baseCost;
        this.increase = increase;
        this.limit = limit;
    }
    public int cost(int level) { return baseCost + level * increase; }
}
