package pia.usershop.browse;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import pia.usershop.UserShopPlugin;
import pia.usershop.core.MailItem;
import pia.usershop.core.ShopException;
import pia.usershop.item.Inventories;
import pia.usershop.ui.Menu;
import pia.usershop.ui.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** 수령함 화면. 임대 만료·관리자 철거로 내려간 물건을 꺼낸다. */
final class MailMenu extends Menu {

    private static final int PER_PAGE = 45;
    private static final int BASE = 45;

    private final UserShopPlugin plugin;
    private final UUID owner;
    private int page;

    private MailMenu(UserShopPlugin plugin, UUID owner) {
        super(6, Component.text("수령함"));
        this.plugin = plugin;
        this.owner = owner;
    }

    static void open(UserShopPlugin plugin, Player player) {
        MailMenu menu = new MailMenu(plugin, player.getUniqueId());
        menu.render();
        menu.open(player);
    }

    private void render() {
        clear();
        List<MailItem> all = plugin.service().mail(owner);
        page = Paging.clamp(page, all.size(), PER_PAGE);
        int slot = 0;
        for (MailItem mail : Paging.slice(all, page, PER_PAGE)) {
            long id = mail.id();
            set(slot++, icon(mail), (p, click) -> take(p, id));
        }
        if (all.isEmpty()) {
            set(22, Icons.button(Material.BARRIER, "수령함이 비어 있습니다", NamedTextColor.GRAY), null);
        }
        ItemStack filler = Icons.button(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 9; i++) {
            set(BASE + i, filler, null);
        }
        if (page > 0) {
            set(BASE, Icons.button(Material.ARROW, "이전 쪽", NamedTextColor.GREEN), (p, c) -> {
                page--;
                render();
            });
        }
        set(BASE + 4, Icons.button(Material.COMPASS, "검색 화면", NamedTextColor.AQUA, "클릭: 검색 화면 열기"),
                (p, c) -> plugin.browse().openSearch(p));
        if (page < Paging.pageCount(all.size(), PER_PAGE) - 1) {
            set(BASE + 8, Icons.button(Material.ARROW, "다음 쪽", NamedTextColor.GREEN), (p, c) -> {
                page++;
                render();
            });
        }
    }

    private ItemStack icon(MailItem mail) {
        ItemStack item = plugin.codec().create(mail.item(), 1);
        List<Component> lore = new ArrayList<>();
        lore.add(Text.line(" "));
        lore.add(Text.line("수량 " + mail.amount() + "개", NamedTextColor.WHITE));
        lore.add(Text.line("사유 " + mail.reason()));
        lore.add(Text.line("날짜 " + TimeFormat.format(mail.createdAt())));
        lore.add(Text.line(" "));
        lore.add(Text.line("클릭: 인벤토리로 꺼내기", NamedTextColor.GREEN));
        return Icons.withLore(item, lore);
    }

    private void take(Player player, long mailId) {
        try {
            MailItem mail = plugin.service().store().mailItem(mailId)
                    .orElseThrow(() -> new ShopException(ShopException.Reason.NOT_FOUND));
            if (!mail.owner().equals(player.getUniqueId())) {
                throw new ShopException(ShopException.Reason.NOT_OWNER);
            }
            ItemStack template = plugin.codec().create(mail.item(), 1);
            int room = Inventories.roomFor(player, template);
            if (room <= 0) {
                Text.error(player, "인벤토리 자리가 부족합니다.");
            } else {
                // 서비스가 수량을 먼저 줄인 뒤에 아이템을 준다 (복사 방지)
                int taken = plugin.service().takeMail(player.getUniqueId(), mailId, Math.min(room, mail.amount()));
                Inventories.give(player, template, taken);
                Text.ok(player, mail.item().name() + " " + taken + "개를 꺼냈습니다.");
            }
        } catch (ShopException ex) {
            Text.error(player, ex.getMessage());
        }
        if (player.getOpenInventory().getTopInventory().getHolder(false) == this) {
            render();
        }
    }
}
