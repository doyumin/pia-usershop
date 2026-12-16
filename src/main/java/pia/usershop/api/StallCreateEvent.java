package pia.usershop.api;

import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import pia.usershop.core.StallKind;

/** 노점이 생기기 직전 (섬 노점 설치, 광장 칸 임대). 취소하면 노점이 생기지 않는다. [공용 계약] */
public final class StallCreateEvent extends Event implements Cancellable {

    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final Block block;
    private final StallKind kind;
    private boolean cancelled;

    public StallCreateEvent(Player player, Block block, StallKind kind) {
        this.player = player;
        this.block = block;
        this.kind = kind;
    }

    public Player player() {
        return player;
    }

    public Block block() {
        return block;
    }

    public StallKind kind() {
        return kind;
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}
