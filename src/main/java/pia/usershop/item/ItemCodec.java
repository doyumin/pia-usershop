package pia.usershop.item;

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.block.ShulkerBox;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BlockStateMeta;
import pia.usershop.core.Category;
import pia.usershop.core.ListingItem;

import java.util.Arrays;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/** ItemStack 과 저장용 {@link ListingItem} 사이 변환, 등록 가능 여부 판단. */
public final class ItemCodec {

    private final ItemIdentity identity;
    private final Supplier<Set<String>> bannedKeys;

    /** @param bannedKeys 올릴 수 없는 아이템 ID (소문자) */
    public ItemCodec(ItemIdentity identity, Supplier<Set<String>> bannedKeys) {
        this.identity = identity;
        this.bannedKeys = bannedKeys;
    }

    public ItemIdentity identity() {
        return identity;
    }

    /** 개수를 뺀 아이템 정보. */
    public ListingItem describe(ItemStack item) {
        String key = identity.idOf(item);
        boolean durable = item.getType().getMaxDurability() > 0;
        Category category = Category.of(key, item.getType().isBlock(), durable);
        String name = PlainTextComponentSerializer.plainText().serialize(item.effectiveName());
        return new ListingItem(item.asOne().serializeAsBytes(), key, identity.gradeOf(item), category, name);
    }

    /** 저장된 아이템을 {@code amount} 개로 되살린다. */
    public ItemStack create(ListingItem item, int amount) {
        return ItemStack.deserializeBytes(item.bytes()).asQuantity(amount);
    }

    /** 인벤토리의 아이템이 진열·수령함의 아이템과 같은 종류인지. */
    public boolean matches(ListingItem stored, ItemStack item) {
        if (item == null || item.isEmpty()) {
            return false;
        }
        return Arrays.equals(stored.bytes(), item.asOne().serializeAsBytes())
                || ItemStack.deserializeBytes(stored.bytes()).isSimilar(item);
    }

    /**
     * 유저상점에 올릴 수 없는 이유. 올릴 수 있으면 null.
     * 막는 것: 설정의 금지 목록, 내용물이 든 셜커 상자, 이름을 바꾼 아이템(커스텀 아이템 제외).
     */
    public String rejection(ItemStack item) {
        if (item == null || item.isEmpty()) {
            return "올릴 아이템이 없습니다.";
        }
        String key = Objects.requireNonNull(identity.idOf(item)).toLowerCase(Locale.ROOT);
        if (bannedKeys.get().contains(key) || key.equals(UserShopItems.PERMIT_ID)) {
            return "유저상점에 올릴 수 없는 아이템입니다.";
        }
        if (item.getItemMeta() instanceof BlockStateMeta meta && meta.hasBlockState()
                && meta.getBlockState() instanceof ShulkerBox box && !box.getInventory().isEmpty()) {
            return "내용물이 든 셜커 상자는 올릴 수 없습니다.";
        }
        if (!identity.isCustom(item) && item.getItemMeta() != null && item.getItemMeta().hasCustomName()) {
            return "이름을 바꾼 아이템은 올릴 수 없습니다.";
        }
        return null;
    }
}
