package pia.usershop.admin;

import pia.usershop.ShopModule;
import pia.usershop.UserShopPlugin;

/** 관리자 명령어, 테스트 지갑, 거래 기록. (구현 예정) */
public final class AdminModule implements ShopModule {

    private final UserShopPlugin plugin;

    public AdminModule(UserShopPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
    }
}
