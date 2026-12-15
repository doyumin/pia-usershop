package pia.usershop.ui;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

/**
 * 유저상점의 모든 상자 화면의 바탕. 화면에 보이는 아이템은 <b>보여 주기용 사본</b>이고,
 * {@link MenuListener} 가 이 화면이 열려 있는 동안의 모든 클릭·드래그를 취소한다.
 * 실제 아이템은 버튼 처리 코드가 서비스를 거쳐서만 옮긴다. 그래서 화면으로는 아이템이 복사되지 않는다.
 */
public abstract class Menu implements InventoryHolder {

    /** 버튼 처리. */
    public interface Action {
        void click(Player player, ClickType click);
    }

    /** 플레이어 인벤토리(아래쪽) 칸 클릭. 판매자가 올릴 물건을 고를 때 쓴다. */
    public interface BottomAction {
        void click(Player player, int slot, ItemStack item, ClickType click);
    }

    private final Inventory inventory;
    private final Map<Integer, Action> actions = new HashMap<>();
    private BottomAction bottomAction;

    protected Menu(int rows, Component title) {
        this.inventory = Bukkit.createInventory(this, rows * 9, title);
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public void open(Player player) {
        player.openInventory(inventory);
    }

    /** 칸 하나에 아이템과 버튼을 둔다. action 이 null 이면 장식. */
    protected void set(int slot, ItemStack icon, Action action) {
        inventory.setItem(slot, icon);
        if (action == null) {
            actions.remove(slot);
        } else {
            actions.put(slot, action);
        }
    }

    protected void clear() {
        inventory.clear();
        actions.clear();
    }

    protected void onBottomClick(BottomAction action) {
        this.bottomAction = action;
    }

    void handleTop(Player player, int slot, ClickType click) {
        Action action = actions.get(slot);
        if (action != null) {
            action.click(player, click);
        }
    }

    void handleBottom(Player player, int slot, ItemStack item, ClickType click) {
        if (bottomAction != null && item != null && !item.isEmpty()) {
            bottomAction.click(player, slot, item.clone(), click);
        }
    }
}
