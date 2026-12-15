package pia.usershop.item;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.List;

/** 유저상점이 만드는 아이템 (노점 개설권). */
public final class UserShopItems {

    public static final String PERMIT_ID = "shop:stall_permit";

    private final ItemIdentity identity;

    public UserShopItems(ItemIdentity identity) {
        this.identity = identity;
    }

    public ItemStack permit(Material material, int amount) {
        ItemStack item = ItemStack.of(material, Math.max(1, amount));
        item.editMeta(meta -> {
            meta.displayName(Component.text("노점 개설권", NamedTextColor.GOLD).decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(
                    Component.text("들고 내 섬 바닥을 우클릭하면", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false),
                    Component.text("그 위에 노점이 생깁니다.", NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, false)));
        });
        identity.stamp(item, PERMIT_ID);
        return item;
    }

    public boolean isPermit(ItemStack item) {
        return PERMIT_ID.equals(identity.idOf(item));
    }
}
