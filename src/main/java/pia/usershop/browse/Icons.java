package pia.usershop.browse;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import pia.usershop.ui.Text;

import java.util.ArrayList;
import java.util.List;

/** 화면에 쓰는 버튼 아이콘 도우미 (stall 패키지의 것과 같은 모양). */
final class Icons {

    private Icons() {
    }

    static ItemStack button(Material material, String name, TextColor color, String... lore) {
        ItemStack item = ItemStack.of(material);
        item.editMeta(meta -> {
            meta.displayName(Text.line(name, color));
            List<Component> lines = new ArrayList<>();
            for (String line : lore) {
                lines.add(Text.line(line));
            }
            meta.lore(lines);
        });
        return item;
    }

    static ItemStack button(Material material, String name, String... lore) {
        return button(material, name, NamedTextColor.WHITE, lore);
    }

    /** 기존 아이템 설명 뒤에 줄을 덧붙인다. */
    static ItemStack withLore(ItemStack item, List<Component> extra) {
        item.editMeta(meta -> {
            List<Component> lines = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
            lines.addAll(extra);
            meta.lore(lines);
        });
        return item;
    }
}
