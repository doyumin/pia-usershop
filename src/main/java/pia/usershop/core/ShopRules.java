package pia.usershop.core;

/**
 * 거래 규칙 (config.yml 에서 읽는다). Bukkit 에 의존하지 않는다.
 *
 * @param islandStallLimit   묶음(섬)당 섬 노점 기본 개수. 섬 플러그인이 바꿀 수 있다
 * @param listingSlots       노점 하나의 진열 칸 수
 * @param maxStock           진열 칸 하나의 최대 재고
 * @param minPrice           개당 최소 가격
 * @param maxPrice           개당 최대 가격
 * @param feePermille        판매 수수료 (천분율, 50 = 5%)
 * @param plazaRent          광장 칸 임대료 (한 번 = rentMillis 만큼)
 * @param rentMillis         임대·연장 한 번의 기간
 * @param maxRentMillis      남은 임대 기간의 최대 합계
 * @param averageWindowMillis 시세(평균 거래가)를 계산하는 기간
 */
public record ShopRules(int islandStallLimit, int listingSlots, int maxStock, long minPrice, long maxPrice,
                        int feePermille, long plazaRent, long rentMillis, long maxRentMillis,
                        long averageWindowMillis) {

    public static final long DAY = 24L * 60 * 60 * 1000;
    public static final long HOUR = 60L * 60 * 1000;

    public static ShopRules defaults() {
        return new ShopRules(2, 9, 1728, 1, 1_000_000_000L, 50, 10_000, 7 * DAY, 14 * DAY, 7 * DAY);
    }

    /** 수수료. 내림. */
    public long feeOf(long total) {
        // total * feePermille 가 넘치지 않게 나눠서 계산한다
        return (total / 1000) * feePermille + (total % 1000) * feePermille / 1000;
    }
}
