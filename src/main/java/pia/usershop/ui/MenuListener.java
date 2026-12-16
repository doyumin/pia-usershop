package pia.usershop.ui;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.Plugin;

/**
 * {@link Menu} 화면이 열려 있으면 위·아래 칸의 모든 클릭과 드래그를 취소한다
 * (쉬프트 클릭, 숫자키, 더블클릭, 드래그, 보조손 교체 포함). 그 뒤 버튼 처리를 다음 틱에 부른다.
 */
public final class MenuListener implements Listener {

    private final Plugin plugin;

    public MenuListener(Plugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder(false) instanceof Menu menu)) {
            return;
        }
        event.setCancelled(true);
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        ClickType click = event.getClick();
        if (click == ClickType.DOUBLE_CLICK || click == ClickType.NUMBER_KEY || click == ClickType.SWAP_OFFHAND
                || click == ClickType.DROP || click == ClickType.CONTROL_DROP || click == ClickType.CREATIVE
                || click == ClickType.UNKNOWN) {
            return;
        }
        int raw = event.getRawSlot();
        if (raw < 0) {
            return;
        }
        if (raw < top.getSize()) {
            plugin.getServer().getScheduler().runTask(plugin, () -> menu.handleTop(player, raw, click));
        } else {
            var item = event.getCurrentItem();
            int slot = event.getSlot();
            var copy = item == null ? null : item.clone();
            plugin.getServer().getScheduler().runTask(plugin, () -> menu.handleBottom(player, slot, copy, click));
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof Menu) {
            event.setCancelled(true);
        }
    }
}
