package pia.usershop.hook;

import pia.usershop.core.ShopStore;

import java.util.UUID;

/** 경제 플러그인과 연결하기 전에 쓰는 테스트 지갑. 유저상점 저장소에 잔액을 둔다. */
public final class BuiltinWallet implements WalletHook {

    private final ShopStore store;

    public BuiltinWallet(ShopStore store) {
        this.store = store;
    }

    @Override
    public long balance(UUID player) {
        return store.balance(player);
    }

    @Override
    public boolean withdraw(UUID player, long amount) {
        if (amount < 0) {
            return false;
        }
        long balance = store.balance(player);
        if (balance < amount) {
            return false;
        }
        store.setBalance(player, balance - amount);
        return true;
    }

    @Override
    public void deposit(UUID player, long amount) {
        if (amount > 0) {
            store.setBalance(player, Math.addExact(store.balance(player), amount));
        }
    }

    /** 관리자 명령어용: 잔액을 정확히 맞춘다. */
    public void set(UUID player, long amount) {
        store.setBalance(player, Math.max(0, amount));
    }
}
