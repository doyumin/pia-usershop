package pia.usershop.browse;

import org.bukkit.entity.Player;
import pia.usershop.ShopModule;
import pia.usershop.UserShopPlugin;
import pia.usershop.core.Trade;

/** 검색 화면, 수령함, 판매 알림. (구현 예정) */
public final class BrowseModule implements ShopModule {

    private final UserShopPlugin plugin;

    public BrowseModule(UserShopPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
    }

    /** 판매가 끝난 뒤 불린다. 판매자가 접속 중이면 알린다. */
    public void notifySale(Trade trade) {
    }

    public void openSearch(Player player) {
    }

    public void openMailbox(Player player) {
    }
}
