package pia.usershop.stall;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.inventory.ItemStack;
import pia.usershop.UserShopPlugin;
import pia.usershop.core.Listing;
import pia.usershop.core.ListingItem;
import pia.usershop.core.ShopException;
import pia.usershop.core.ShopRules;
import pia.usershop.core.Stall;
import pia.usershop.core.StallKind;
import pia.usershop.hook.WalletHook;
import pia.usershop.item.Inventories;
import pia.usershop.ui.Menu;
import pia.usershop.ui.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 주인용 관리 화면. 위쪽은 진열 목록, 아래쪽(내 인벤토리) 아이템을 클릭하면 올린다. */
final class ManageMenu extends Menu {

    private final UserShopPlugin plugin;
    private final StallModule module;
    private final long stallId;

    private ManageMenu(UserShopPlugin plugin, StallModule module, Stall stall) {
        super(BuyMenu.rowsFor(plugin), Component.text(stall.name() + " 관리"));
        this.plugin = plugin;
        this.module = module;
        this.stallId = stall.id();
        onBottomClick(this::addFromInventory);
    }

    static void open(UserShopPlugin plugin, StallModule module, Player player, Stall stall) {
        ManageMenu menu = new ManageMenu(plugin, module, stall);
        menu.render(player);
        menu.open(player);
    }

    // ================================================================ 그리기

    private boolean isOpenFor(Player player) {
        return player.getOpenInventory().getTopInventory().getHolder(false) == this;
    }

    private void render(Player viewer) {
        clear();
        Optional<Stall> found = plugin.service().stall(stallId);
        if (found.isEmpty() || !found.get().ownedBy(viewer.getUniqueId())) {
            viewer.closeInventory();
            return;
        }
        Stall stall = found.get();
        ShopRules rules = plugin.service().rules();
        WalletHook wallet = plugin.service().wallet();
        for (Listing listing : plugin.service().listings(stallId)) {
            if (listing.slot() < 0 || listing.slot() >= rules.listingSlots()) {
                continue;
            }
            ItemStack icon = plugin.codec().create(listing.item(), 1);
            List<Component> lore = new ArrayList<>();
            lore.add(Text.line(" "));
            lore.add(Text.line("개당 " + wallet.format(listing.unitPrice()), NamedTextColor.YELLOW));
            lore.add(Text.line("재고 " + listing.stock() + "개", NamedTextColor.WHITE));
            lore.add(Text.line(" "));
            lore.add(Text.line("클릭: 가격 변경", NamedTextColor.GREEN));
            lore.add(Text.line("쉬프트 클릭: 내리기", NamedTextColor.GREEN));
            set(listing.slot(), Icons.withLore(icon, lore), (p, click) -> onListing(p, listing.id(), click));
        }
        int base = getInventory().getSize() - 9;
        ItemStack filler = Icons.button(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 9; i++) {
            set(base + i, filler, null);
        }
        set(base, Icons.button(Material.NAME_TAG, "노점 이름 바꾸기", NamedTextColor.GREEN,
                "현재 이름: " + stall.name()), (p, click) -> rename(p));
        List<String> info = new ArrayList<>();
        info.add("잔액 " + wallet.format(wallet.balance(viewer.getUniqueId())));
        info.add("내 인벤토리의 아이템을 클릭하면 올립니다.");
        info.add("팔리지 않고 내려간 물건: /ushop mail");
        if (stall.kind() == StallKind.PLAZA) {
            info.add("임대 남은 시간 " + Text.duration(stall.rentUntil() - plugin.service().now()));
        }
        set(base + 4, Icons.button(Material.BOOK, "안내", NamedTextColor.GOLD, info.toArray(new String[0])), null);
        if (stall.kind() == StallKind.ISLAND) {
            set(base + 8, Icons.button(Material.TNT, "노점 철거", NamedTextColor.RED,
                    "진열 물건을 모두 내린 뒤 철거할 수 있습니다.", "철거하면 개설권을 돌려받습니다."),
                    (p, click) -> confirmRemove(p));
        } else {
            set(base + 8, Icons.button(Material.CLOCK, "임대 연장", NamedTextColor.AQUA,
                    "남은 시간 " + Text.duration(stall.rentUntil() - plugin.service().now()),
                    "연장 비용 " + wallet.format(rules.plazaRent())), (p, click) -> confirmExtend(p));
        }
    }

    // ================================================================ 진열 칸 조작

    private void onListing(Player player, long listingId, ClickType click) {
        if (click.isShiftClick()) {
            takeBack(player, listingId);
            return;
        }
        Optional<Listing> listing = plugin.service().store().listing(listingId);
        if (listing.isEmpty()) {
            render(player);
            return;
        }
        plugin.dialogs().askNumber(player, "가격 변경", listing.get().item().name() + " 의 개당 가격을 입력해 주세요.",
                "개당 가격", listing.get().unitPrice(), price -> {
                    try {
                        plugin.service().setPrice(player.getUniqueId(), listingId, price);
                        Text.ok(player, "가격을 " + plugin.service().wallet().format(price) + "으로 바꿨습니다.");
                    } catch (ShopException ex) {
                        Text.error(player, ex.getMessage());
                    }
                    reopen(player);
                });
    }

    private void takeBack(Player player, long listingId) {
        try {
            Listing listing = plugin.service().store().listing(listingId)
                    .orElseThrow(() -> new ShopException(ShopException.Reason.NOT_FOUND));
            ItemStack template = plugin.codec().create(listing.item(), 1);
            int room = Inventories.roomFor(player, template);
            if (room <= 0) {
                Text.error(player, "인벤토리 자리가 부족합니다.");
                return;
            }
            int taken = plugin.service().takeBack(player.getUniqueId(), listingId, Math.min(room, listing.stock()));
            if (taken > 0) {
                Inventories.give(player, template, taken);
                Text.ok(player, listing.item().name() + " " + taken + "개를 내렸습니다.");
            }
        } catch (ShopException ex) {
            Text.error(player, ex.getMessage());
        }
        if (isOpenFor(player)) {
            render(player);
        }
    }

    // ================================================================ 아이템 올리기

    private void addFromInventory(Player player, int slot, ItemStack clicked, ClickType click) {
        try {
            String rejection = plugin.codec().rejection(clicked);
            if (rejection != null) {
                Text.error(player, rejection);
                return;
            }
            ItemStack template = clicked.asOne();
            int have = Inventories.count(player, template);
            if (have <= 0) {
                return;
            }
            int amount = click.isShiftClick() ? have : Math.min(clicked.getAmount(), have);
            UUID uuid = player.getUniqueId();
            for (Listing listing : plugin.service().listings(stallId)) {
                if (plugin.codec().matches(listing.item(), clicked)) {
                    addStock(player, listing, template, amount);
                    return;
                }
            }
            ShopRules rules = plugin.service().rules();
            if (plugin.service().listings(stallId).size() >= rules.listingSlots()) {
                Text.error(player, ShopException.Reason.STALL_FULL.message());
                return;
            }
            int toList = Math.min(amount, rules.maxStock());
            ListingItem described = plugin.codec().describe(template);
            plugin.dialogs().askNumber(player, "가격 입력", described.name() + " " + toList + "개를 올립니다.",
                    "개당 가격", null, price -> newListing(player, uuid, template, described, toList, price));
        } catch (ShopException ex) {
            Text.error(player, ex.getMessage());
        } finally {
            if (isOpenFor(player)) {
                render(player);
            }
        }
    }

    private void addStock(Player player, Listing listing, ItemStack template, int amount) {
        UUID uuid = player.getUniqueId();
        int accepted = plugin.service().addStock(uuid, listing.id(), listing.item(), amount);
        int removed = Inventories.remove(player, template, accepted);
        if (removed < accepted) {
            // 그사이 인벤토리가 바뀌었다. 더한 재고를 되돌린다.
            plugin.service().takeBack(uuid, listing.id(), accepted - removed);
        }
        if (removed > 0) {
            Text.ok(player, listing.item().name() + " " + removed + "개를 올렸습니다.");
        } else {
            Text.error(player, "인벤토리의 아이템이 바뀌어 올리지 못했습니다.");
        }
    }

    private void newListing(Player player, UUID uuid, ItemStack template, ListingItem described, int amount,
                            long price) {
        try {
            if (Inventories.count(player, template) < amount) {
                Text.error(player, "인벤토리의 아이템이 바뀌어 올리지 못했습니다.");
                return;
            }
            Listing created = plugin.service().addListing(uuid, stallId, described, price, amount);
            int removed = Inventories.remove(player, template, amount);
            if (removed < amount) {
                plugin.service().takeBack(uuid, created.id(), amount - removed);
            }
            if (removed > 0) {
                Text.ok(player, described.name() + " " + removed + "개를 "
                        + plugin.service().wallet().format(price) + "에 올렸습니다.");
            } else {
                Text.error(player, "인벤토리의 아이템이 바뀌어 올리지 못했습니다.");
            }
        } catch (ShopException ex) {
            Text.error(player, ex.getMessage());
        }
        reopen(player);
    }

    // ================================================================ 하단 버튼

    private void rename(Player player) {
        plugin.service().stall(stallId).ifPresent(stall ->
                plugin.dialogs().askText(player, "노점 이름", "새 노점 이름을 입력해 주세요. (최대 24자)", "이름",
                        stall.name(), 24, text -> {
                            try {
                                Stall renamed = plugin.service().rename(player.getUniqueId(), stallId, text);
                                module.refresh(renamed);
                                Text.ok(player, "노점 이름을 '" + renamed.name() + "'(으)로 바꿨습니다.");
                            } catch (ShopException ex) {
                                Text.error(player, ex.getMessage());
                            }
                            reopen(player);
                        }));
    }

    private void confirmRemove(Player player) {
        plugin.dialogs().confirm(player, "노점 철거", "노점을 철거하고 개설권을 돌려받습니다. 철거할까요?", "철거", () -> {
            try {
                Stall stall = plugin.service().stall(stallId)
                        .orElseThrow(() -> new ShopException(ShopException.Reason.NOT_FOUND));
                Block block = module.blockOf(stall);
                if (block != null && !plugin.hooks().stalls().canPlaceStall(player, block)) {
                    Text.error(player, "이곳의 노점을 철거할 권한이 없습니다.");
                    return;
                }
                Stall removed = plugin.service().removeOwnStall(player.getUniqueId(), stallId);
                module.removed(removed);
                player.closeInventory();
                Inventories.give(player, plugin.items().permit(plugin.settings().permitMaterial(), 1), 1);
                Text.ok(player, "노점을 철거하고 개설권을 돌려받았습니다.");
            } catch (ShopException ex) {
                Text.error(player, ex.getMessage());
            }
        });
    }

    private void confirmExtend(Player player) {
        ShopRules rules = plugin.service().rules();
        String rent = plugin.service().wallet().format(rules.plazaRent());
        long days = Math.max(1, rules.rentMillis() / ShopRules.DAY);
        plugin.dialogs().confirm(player, "임대 연장", "임대료 " + rent + "을 내고 " + days + "일 연장합니다.", "연장", () -> {
            try {
                Stall extended = plugin.service().extendPlot(player.getUniqueId(), stallId);
                module.refresh(extended);
                Text.ok(player, "임대를 연장했습니다. 남은 시간 "
                        + Text.duration(extended.rentUntil() - plugin.service().now()));
            } catch (ShopException ex) {
                Text.error(player, ex.getMessage());
            }
            reopen(player);
        });
    }

    /** 다이얼로그가 닫힌 뒤 관리 화면을 다시 연다. */
    private void reopen(Player player) {
        if (!player.isOnline()) {
            return;
        }
        plugin.service().stall(stallId).filter(s -> s.ownedBy(player.getUniqueId())).ifPresent(stall -> {
            render(player);
            open(player);
        });
    }
}
