package pia.usershop.core;

/** 규칙에 맞지 않아 거래·조작을 거절했다. 메시지는 플레이어에게 그대로 보여 준다. */
public final class ShopException extends RuntimeException {

    public enum Reason {
        NOT_FOUND("노점이나 물건을 찾을 수 없습니다."),
        NOT_OWNER("내 노점이 아닙니다."),
        BANNED("거래가 정지된 상태입니다."),
        OWN_STALL("내 노점의 물건은 살 수 없습니다."),
        OUT_OF_STOCK("재고가 부족합니다."),
        PRICE_CHANGED("가격이 바뀌었습니다. 다시 확인해 주세요."),
        NOT_ENOUGH_MONEY("돈이 부족합니다."),
        PRICE_RANGE("가격이 허용 범위를 벗어났습니다."),
        STALL_FULL("진열 칸이 가득 찼습니다."),
        STOCK_FULL("이 칸의 재고가 가득 찼습니다."),
        DIFFERENT_ITEM("같은 칸에는 같은 아이템만 올릴 수 있습니다."),
        STALL_LIMIT("노점을 더 설치할 수 없습니다."),
        STALL_NOT_EMPTY("진열 물건을 모두 내린 뒤 철거할 수 있습니다."),
        LOCATION_TAKEN("이미 노점이 있는 자리입니다."),
        PLOT_TAKEN("이미 임대 중인 칸입니다."),
        PLOT_VACANT("임대 중인 칸이 아닙니다."),
        ONE_PLOT("광장 상가는 한 사람에 한 칸만 빌릴 수 있습니다."),
        RENT_LIMIT("남은 임대 기간이 최대치라 더 연장할 수 없습니다."),
        WRONG_KIND("이 노점에서는 할 수 없는 일입니다."),
        INVALID("잘못된 요청입니다.");

        private final String message;

        Reason(String message) {
            this.message = message;
        }

        public String message() {
            return message;
        }
    }

    private final Reason reason;

    public ShopException(Reason reason) {
        super(reason.message());
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
