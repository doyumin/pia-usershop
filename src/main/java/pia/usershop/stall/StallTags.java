package pia.usershop.stall;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.TextDisplay;
import org.bukkit.persistence.PersistentDataType;
import pia.usershop.UserShopPlugin;
import pia.usershop.core.ShopRules;
import pia.usershop.core.Stall;
import pia.usershop.core.StallKind;
import pia.usershop.ui.Text;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** 노점 위에 띄우는 이름표 (TextDisplay). 저장하지 않고, 켤 때마다 다시 만든다. */
final class StallTags {

    private final UserShopPlugin plugin;
    private final NamespacedKey key;
    /** 노점 ID → 이름표 엔티티 */
    private final Map<Long, UUID> tags = new HashMap<>();

    StallTags(UserShopPlugin plugin) {
        this.plugin = plugin;
        this.key = new NamespacedKey(plugin, "stall_tag");
    }

    /** 이전 실행에서 남은 이름표를 모두 지운다. */
    void removeOrphans() {
        for (World world : Bukkit.getWorlds()) {
            for (TextDisplay display : world.getEntitiesByClass(TextDisplay.class)) {
                if (display.getPersistentDataContainer().has(key, PersistentDataType.LONG)) {
                    display.remove();
                }
            }
        }
    }

    /** 이름표를 새로 그린다. 청크가 로드되어 있지 않으면 만들지 않는다 (청크가 로드될 때 만든다). */
    void update(Stall stall) {
        World world = Bukkit.getWorld(stall.world());
        if (world == null || !world.isChunkLoaded(stall.x() >> 4, stall.z() >> 4)) {
            forget(stall.id());
            return;
        }
        Component text = text(stall);
        TextDisplay display = existing(stall.id());
        if (display == null) {
            Location at = new Location(world, stall.x() + 0.5, stall.y() + 1.5, stall.z() + 0.5);
            display = world.spawn(at, TextDisplay.class, d -> {
                d.setBillboard(Display.Billboard.CENTER);
                d.setAlignment(TextDisplay.TextAlignment.CENTER);
                d.setPersistent(false);
                d.setShadowed(true);
                d.getPersistentDataContainer().set(key, PersistentDataType.LONG, stall.id());
            });
            tags.put(stall.id(), display.getUniqueId());
        }
        display.text(text);
    }

    void remove(long stallId) {
        TextDisplay display = existing(stallId);
        if (display != null) {
            display.remove();
        }
        tags.remove(stallId);
    }

    /** 청크가 내려갈 때: 엔티티가 남아 있다면 지우고 기록도 지운다. */
    void remove(Stall stall) {
        remove(stall.id());
    }

    void removeAll() {
        for (Long id : Map.copyOf(tags).keySet()) {
            remove(id);
        }
        tags.clear();
    }

    private void forget(long stallId) {
        TextDisplay display = existing(stallId);
        if (display != null) {
            display.remove();
        }
        tags.remove(stallId);
    }

    private TextDisplay existing(long stallId) {
        UUID id = tags.get(stallId);
        if (id == null) {
            return null;
        }
        Entity entity = Bukkit.getEntity(id);
        if (entity instanceof TextDisplay display && display.isValid()) {
            return display;
        }
        tags.remove(stallId);
        return null;
    }

    private Component text(Stall stall) {
        ShopRules rules = plugin.service().rules();
        Component name = Component.text(stall.name(), NamedTextColor.GOLD, TextDecoration.BOLD);
        if (stall.vacant()) {
            long days = Math.max(1, rules.rentMillis() / ShopRules.DAY);
            String rent = plugin.hooks().wallet().format(rules.plazaRent());
            return name
                    .append(Component.newline())
                    .append(Component.text("임대료 " + rent + " / " + days + "일", NamedTextColor.YELLOW))
                    .append(Component.newline())
                    .append(Component.text("우클릭해서 임대", NamedTextColor.GRAY));
        }
        Component result = name.append(Component.newline())
                .append(Component.text(ownerName(stall), NamedTextColor.WHITE));
        if (stall.kind() == StallKind.PLAZA) {
            long left = stall.rentUntil() - plugin.service().now();
            result = result.append(Component.newline())
                    .append(Component.text("임대 " + Text.duration(left) + " 남음", NamedTextColor.GRAY));
        }
        return result;
    }

    static String ownerNameOf(UUID owner) {
        if (owner == null) {
            return "주인 없음";
        }
        String name = Bukkit.getOfflinePlayer(owner).getName();
        return name == null ? "알 수 없음" : name;
    }

    private String ownerName(Stall stall) {
        return ownerNameOf(stall.owner());
    }
}
