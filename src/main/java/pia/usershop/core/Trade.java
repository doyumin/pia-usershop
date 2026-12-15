package pia.usershop.core;

import java.util.UUID;

/** 거래 기록 한 건. {@code total} 은 구매자가 낸 돈, 판매자는 {@code total - fee} 를 받는다. */
public record Trade(long id, long time, UUID seller, UUID buyer, long stallId, String itemKey, int grade,
                    String name, int amount, long unitPrice, long total, long fee) {

    public long sellerIncome() {
        return total - fee;
    }
}
