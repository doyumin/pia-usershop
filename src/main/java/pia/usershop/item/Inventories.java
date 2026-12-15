package pia.usershop.item;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Map;

/** 플레이어 인벤토리의 보관 칸(핫바+가방 36칸)만 다룬다. 갑옷·보조손은 건드리지 않는다. */
public final class Inventories {

    private Inventories() {
    }

    /** {@code template} 같은 아이템이 몇 개 더 들어갈 수 있는지. */
    public static int roomFor(Player player, ItemStack template) {
        int max = template.getMaxStackSize();
        int room = 0;
        for (ItemStack slot : player.getInventory().getStorageContents()) {
            if (slot == null || slot.isEmpty()) {
                room += max;
            } else if (slot.isSimilar(template)) {
                room += Math.max(0, max - slot.getAmount());
            }
        }
        return room;
    }

    /** {@code template} 을 {@code amount} 개 준다. 넘치는 것은 발밑에 떨어뜨린다 (보통 roomFor 로 먼저 막는다). */
    public static void give(Player player, ItemStack template, int amount) {
        int max = template.getMaxStackSize();
        PlayerInventory inventory = player.getInventory();
        while (amount > 0) {
            int part = Math.min(max, amount);
            amount -= part;
            Map<Integer, ItemStack> left = inventory.addItem(template.asQuantity(part));
            left.values().forEach(rest -> player.getWorld().dropItem(player.getLocation(), rest));
        }
    }

    /** 보관 칸에 있는 {@code template} 같은 아이템 수. */
    public static int count(Player player, ItemStack template) {
        int total = 0;
        for (ItemStack slot : player.getInventory().getStorageContents()) {
            if (slot != null && slot.isSimilar(template)) {
                total += slot.getAmount();
            }
        }
        return total;
    }

    /** 보관 칸에서 {@code template} 같은 아이템을 최대 {@code amount} 개 뺀다. 실제로 뺀 수를 돌려준다. */
    public static int remove(Player player, ItemStack template, int amount) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getStorageContents();
        int removed = 0;
        for (int i = 0; i < contents.length && removed < amount; i++) {
            ItemStack slot = contents[i];
            if (slot == null || !slot.isSimilar(template)) {
                continue;
            }
            int take = Math.min(slot.getAmount(), amount - removed);
            removed += take;
            contents[i] = slot.getAmount() == take ? null : slot.asQuantity(slot.getAmount() - take);
        }
        inventory.setStorageContents(contents);
        return removed;
    }
}
