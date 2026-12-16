package pia.usershop.hook;

import java.util.UUID;

/**
 * 돈을 다루는 연결 지점. [공용 계약] 경제 플러그인과 잇는 쪽이 구현해서
 * {@code ServicesManager} 에 등록한다. 등록이 없으면 내장 테스트 지갑({@link BuiltinWallet})을 쓴다.
 * <p>
 * 서버 메인 스레드에서 불린다. 빨라야 하고 예외를 던지지 않아야 한다. 금액은 0 이상의 정수다.
 */
public interface WalletHook {

    /** 잔액. */
    long balance(UUID player);

    /** 출금. 잔액이 모자라면 아무것도 하지 않고 false. */
    boolean withdraw(UUID player, long amount);

    /** 입금. 접속하지 않은 플레이어에게도 들어가야 한다. */
    void deposit(UUID player, long amount);

    /** 금액 표시 (예: "1,000원"). */
    default String format(long amount) {
        return String.format("%,d원", amount);
    }
}
