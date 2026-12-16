package pia.usershop.item;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

/**
 * 서버 공통 아이템 형식 읽기·찍기. 요리 플러그인(pia-cook)의 ItemIdentity 와 같은 형식이다.
 * <ul>
 *   <li>{@code <namespace>:item_id} (STRING) — 예: farm:tomato, food:tomato_soup, shop:stall_permit</li>
 *   <li>{@code <namespace>:grade} (INTEGER) — 1~5, 없으면 1</li>
 * </ul>
 * PDC 에 ID 가 없는 바닐라 아이템은 {@code minecraft:<키>} 로 취급한다.
 */
public final class ItemIdentity {

    public static final String VANILLA_PREFIX = "minecraft:";
    public static final int MIN_GRADE = 1;
    public static final int MAX_GRADE = 5;

    private final NamespacedKey idKey;
    private final NamespacedKey gradeKey;

    public ItemIdentity(String namespace) {
        this.idKey = new NamespacedKey(namespace, "item_id");
        this.gradeKey = new NamespacedKey(namespace, "grade");
    }

    /** 아이템 ID. null 이나 빈 아이템이면 null. */
    public String idOf(ItemStack item) {
        if (item == null || item.isEmpty()) {
            return null;
        }
        String id = item.getPersistentDataContainer().get(idKey, PersistentDataType.STRING);
        return id != null ? id : VANILLA_PREFIX + item.getType().getKey().getKey();
    }

    /** PDC 에 아이템 ID 가 찍힌 커스텀 아이템인지. */
    public boolean isCustom(ItemStack item) {
        return item != null && !item.isEmpty()
                && item.getPersistentDataContainer().has(idKey, PersistentDataType.STRING);
    }

    public int gradeOf(ItemStack item) {
        if (item == null || item.isEmpty()) {
            return MIN_GRADE;
        }
        Integer grade = item.getPersistentDataContainer().get(gradeKey, PersistentDataType.INTEGER);
        return grade == null ? MIN_GRADE : Math.max(MIN_GRADE, Math.min(MAX_GRADE, grade));
    }

    public void stamp(ItemStack item, String id) {
        item.editPersistentDataContainer(pdc -> pdc.set(idKey, PersistentDataType.STRING, id));
    }
}
