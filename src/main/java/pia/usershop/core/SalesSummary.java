package pia.usershop.core;

/** 판매자가 아직 확인하지 않은 판매 요약 (접속 시 알림). */
public record SalesSummary(int trades, int items, long income) {
    public boolean empty() {
        return trades == 0;
    }
}
