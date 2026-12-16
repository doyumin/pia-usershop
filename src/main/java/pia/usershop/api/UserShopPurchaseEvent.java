package pia.usershop.api;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;
import pia.usershop.core.Trade;

import java.util.UUID;

/** 구매가 끝난 뒤. 취소할 수 없다. [공용 계약] */
public final class UserShopPurchaseEvent extends Event {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player buyer;
    private final Trade trade;
    private final ItemStack item;

    public UserShopPurchaseEvent(Player buyer, Trade trade, ItemStack item) {
        this.buyer = buyer;
        this.trade = trade;
        this.item = item.clone();
    }

    public Player buyer() {
        return buyer;
    }

    public UUID sellerId() {
        return trade.seller();
    }

    /** 거래 기록 (개수, 개당 가격, 합계, 수수료). */
    public Trade trade() {
        return trade;
    }

    /** 산 아이템 사본 (개수 포함). */
    public ItemStack item() {
        return item.clone();
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
