package pia.usershop.stall;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import pia.usershop.UserShopPlugin;
import pia.usershop.api.UserShopPurchaseEvent;
import pia.usershop.core.Listing;
import pia.usershop.core.ShopException;
import pia.usershop.core.Stall;
import pia.usershop.core.Trade;
import pia.usershop.hook.WalletHook;
import pia.usershop.item.Inventories;
import pia.usershop.ui.Menu;
import pia.usershop.ui.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 구매 화면. 보이는 아이템은 사본이고, 구매는 서비스가 재고와 돈을 확정한 뒤에만 아이템을 준다. */
final class BuyMenu extends Menu {

    private final UserShopPlugin plugin;
    private final long stallId;

    private BuyMenu(UserShopPlugin plugin, Stall stall) {
        super(rowsFor(plugin), Component.text(stall.name()));
        this.plugin = plugin;
        this.stallId = stall.id();
    }

    static void open(UserShopPlugin plugin, Player player, Stall stall) {
        BuyMenu menu = new BuyMenu(plugin, stall);
        menu.render(player);
        menu.open(player);
    }

    static int rowsFor(UserShopPlugin plugin) {
        int slots = plugin.service().rules().listingSlots();
        return (slots + 8) / 9 + 1;
    }

    private void render(Player viewer) {
        clear();
        Optional<Stall> stall = plugin.service().stall(stallId);
        if (stall.isEmpty() || stall.get().vacant()) {
            viewer.closeInventory();
            return;
        }
        WalletHook wallet = plugin.service().wallet();
        int slots = plugin.service().rules().listingSlots();
        for (Listing listing : plugin.service().listings(stallId)) {
            if (listing.slot() < 0 || listing.slot() >= slots) {
                continue;
            }
            set(listing.slot(), icon(listing, wallet), (p, click) -> buy(p, listing.id(), listing.unitPrice(), click));
        }
        int base = (getInventory().getSize()) - 9;
        ItemStack filler = Icons.button(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 9; i++) {
            set(base + i, filler, null);
        }
        set(base + 4, Icons.button(Material.GOLD_INGOT, "내 잔액", NamedTextColor.GOLD,
                wallet.format(wallet.balance(viewer.getUniqueId())),
                "주인: " + StallTags.ownerNameOf(stall.get().owner())), null);
    }

    private ItemStack icon(Listing listing, WalletHook wallet) {
        ItemStack item = plugin.codec().create(listing.item(), 1);
        List<Component> lore = new ArrayList<>();
        lore.add(Text.line(" "));
        lore.add(Text.line("개당 " + wallet.format(listing.unitPrice()), NamedTextColor.YELLOW));
        if (listing.stock() > 0) {
            lore.add(Text.line("재고 " + listing.stock() + "개", NamedTextColor.WHITE));
        } else {
            lore.add(Text.line("품절", NamedTextColor.RED));
        }
        plugin.service().averagePrice(listing.item().itemKey(), listing.item().grade())
                .ifPresent(avg -> lore.add(Text.line("최근 평균 " + wallet.format(avg), NamedTextColor.AQUA)));
        if (listing.stock() > 0) {
            lore.add(Text.line(" "));
            lore.add(Text.line("클릭: 1개 구매", NamedTextColor.GREEN));
            lore.add(Text.line("쉬프트 클릭: 한 묶음 구매", NamedTextColor.GREEN));
        }
        return Icons.withLore(item, lore);
    }

    private void buy(Player player, long listingId, long shownPrice, ClickType click) {
        try {
            purchase(player, listingId, shownPrice, click.isShiftClick());
        } catch (ShopException ex) {
            Text.error(player, ex.getMessage());
        }
        if (player.getOpenInventory().getTopInventory().getHolder(false) == this) {
            render(player);
        }
    }

    private void purchase(Player player, long listingId, long shownPrice, boolean bundle) {
        // 1) 저장소에서 최신 진열을 다시 읽는다 (화면은 낡았을 수 있다)
        Listing listing = plugin.service().store().listing(listingId)
                .orElseThrow(() -> new ShopException(ShopException.Reason.NOT_FOUND));
        if (listing.stock() <= 0) {
            throw new ShopException(ShopException.Reason.OUT_OF_STOCK);
        }
        ItemStack template = plugin.codec().create(listing.item(), 1);
        int amount = bundle ? Math.min(template.getMaxStackSize(), listing.stock()) : 1;
        // 2) 인벤토리 자리를 먼저 확인한다
        if (Inventories.roomFor(player, template) < amount) {
            Text.error(player, "인벤토리 자리가 부족합니다.");
            return;
        }
        // 3) 서비스가 돈과 재고를 확정한다. 화면에 보인 가격과 다르면 거절된다
        Trade trade = plugin.service().purchase(player.getUniqueId(), listingId, amount, shownPrice);
        // 4) 확정된 뒤에 아이템을 준다
        Inventories.give(player, template, amount);
        plugin.getServer().getPluginManager()
                .callEvent(new UserShopPurchaseEvent(player, trade, template.asQuantity(amount)));
        plugin.browse().notifySale(trade);
        WalletHook wallet = plugin.service().wallet();
        Text.ok(player, listing.item().name() + " " + amount + "개를 " + wallet.format(trade.total())
                + "에 구매했습니다.");
    }
}
