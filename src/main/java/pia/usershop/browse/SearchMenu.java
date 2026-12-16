package pia.usershop.browse;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import pia.usershop.UserShopPlugin;
import pia.usershop.core.Listing;
import pia.usershop.core.SearchHit;
import pia.usershop.core.Stall;
import pia.usershop.hook.WalletHook;
import pia.usershop.ui.Menu;
import pia.usershop.ui.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 검색 화면. 위 5줄은 결과(보여 주기용 사본), 아래 한 줄은 조작 버튼.
 * 결과를 누르면 노점으로 이동한다. 여기서는 살 수 없다 (노점에 가서 산다).
 */
final class SearchMenu extends Menu {

    private static final int RESULT_SLOTS = SearchState.PAGE_SIZE;
    private static final int BASE = 45;

    private final UserShopPlugin plugin;
    private final SearchState state;

    private SearchMenu(UserShopPlugin plugin, String text) {
        super(6, Component.text("유저상점 검색"));
        this.plugin = plugin;
        this.state = new SearchState(text);
    }

    static void open(UserShopPlugin plugin, Player player, String text) {
        SearchMenu menu = new SearchMenu(plugin, text);
        menu.render(player);
        menu.open(player);
    }

    private void render(Player viewer) {
        clear();
        WalletHook wallet = plugin.service().wallet();
        List<SearchHit> hits = plugin.service().search(state.query());
        boolean hasNext = hits.size() > RESULT_SLOTS;
        int slot = 0;
        // 방문할 수 없는 노점은 걸러 낸다. 그래서 한 쪽에 45개보다 적게 보일 수 있다
        for (SearchHit hit : hits.subList(0, Math.min(hits.size(), RESULT_SLOTS))) {
            Location location = plugin.stalls().visitLocation(hit.stall());
            if (location == null || !plugin.hooks().stalls().canVisit(viewer, location)) {
                continue;
            }
            long stallId = hit.stall().id();
            set(slot++, icon(hit, wallet), (p, click) -> visit(p, stallId));
        }
        if (slot == 0) {
            set(22, Icons.button(Material.BARRIER, "검색 결과가 없습니다", NamedTextColor.RED,
                    "조건을 바꿔 보세요."), null);
        }
        renderControls(viewer, wallet, hasNext);
    }

    private void renderControls(Player viewer, WalletHook wallet, boolean hasNext) {
        ItemStack filler = Icons.button(Material.GRAY_STAINED_GLASS_PANE, " ");
        for (int i = 0; i < 9; i++) {
            set(BASE + i, filler, null);
        }
        if (state.page() > 0) {
            set(BASE, Icons.button(Material.ARROW, "이전 쪽", NamedTextColor.GREEN), (p, c) -> {
                state.prevPage();
                render(p);
            });
        }
        set(BASE + 1, Icons.button(Material.CHEST, "분류: " + (state.category() == null ? "전체"
                : state.category().label()), NamedTextColor.YELLOW,
                "클릭: 다음 분류", "오른쪽 클릭: 이전 분류"), (p, c) -> {
            state.cycleCategory(!c.isRightClick());
            render(p);
        });
        set(BASE + 2, Icons.button(Material.NETHER_STAR, "등급: " + (state.grade() == null ? "전체"
                : state.grade() + "등급"), NamedTextColor.YELLOW,
                "클릭: 다음 등급", "오른쪽 클릭: 이전 등급"), (p, c) -> {
            state.cycleGrade(!c.isRightClick());
            render(p);
        });
        set(BASE + 3, Icons.button(Material.COMPARATOR, "정렬: " + state.sort().label(), NamedTextColor.YELLOW,
                "클릭: 다음 정렬", "오른쪽 클릭: 이전 정렬"), (p, c) -> {
            state.cycleSort(!c.isRightClick());
            render(p);
        });
        set(BASE + 4, Icons.button(Material.NAME_TAG, "이름 검색", NamedTextColor.AQUA,
                state.text() == null ? "검색어 없음" : "현재: " + state.text(),
                "클릭: 검색어 입력 (비우면 지움)"), (p, c) -> askText(p));
        int mails = plugin.service().store().mailCount(viewer.getUniqueId());
        set(BASE + 5, Icons.button(Material.ENDER_CHEST, "수령함", NamedTextColor.GOLD,
                "받을 물건 " + mails + "건", "클릭: 수령함 열기"), (p, c) -> plugin.browse().openMailbox(p));
        set(BASE + 6, Icons.button(Material.GOLD_INGOT, "내 잔액", NamedTextColor.GOLD,
                wallet.format(wallet.balance(viewer.getUniqueId()))), null);
        set(BASE + 7, Icons.button(Material.PAPER, (state.page() + 1) + " 쪽", NamedTextColor.WHITE,
                "결과를 누르면 노점으로 이동합니다.", "구매는 노점에서 합니다."), null);
        if (hasNext) {
            set(BASE + 8, Icons.button(Material.ARROW, "다음 쪽", NamedTextColor.GREEN), (p, c) -> {
                state.nextPage();
                render(p);
            });
        }
    }

    private void askText(Player player) {
        plugin.dialogs().askText(player, "노점 검색", "아이템 이름이나 ID 의 일부를 입력해 주세요. 비워 두면 검색어를 지웁니다.",
                "검색어", state.text(), 30, text -> {
                    state.setText(text);
                    render(player);
                    open(player);
                });
    }

    private ItemStack icon(SearchHit hit, WalletHook wallet) {
        Listing listing = hit.listing();
        Stall stall = hit.stall();
        ItemStack item = plugin.codec().create(listing.item(), 1);
        List<Component> lore = new ArrayList<>();
        lore.add(Text.line(" "));
        lore.add(Text.line("개당 " + wallet.format(listing.unitPrice()), NamedTextColor.YELLOW));
        lore.add(Text.line("재고 " + listing.stock() + "개", NamedTextColor.WHITE));
        boolean custom = !listing.item().itemKey().startsWith("minecraft:");
        if (custom || listing.item().grade() > 1) {
            lore.add(Text.line("등급 " + listing.item().grade(), NamedTextColor.LIGHT_PURPLE));
        }
        lore.add(Text.line("분류 " + listing.item().category().label()));
        lore.add(Text.line("노점 " + stall.name()));
        lore.add(Text.line("판매자 " + ownerName(stall.owner())));
        lore.add(Text.line("위치 " + stall.world() + " " + stall.x() + " " + stall.y() + " " + stall.z()));
        plugin.service().averagePrice(listing.item().itemKey(), listing.item().grade())
                .ifPresent(avg -> lore.add(Text.line("최근 평균 " + wallet.format(avg), NamedTextColor.AQUA)));
        lore.add(Text.line(" "));
        lore.add(Text.line("클릭: 노점으로 이동", NamedTextColor.GREEN));
        return Icons.withLore(item, lore);
    }

    private void visit(Player player, long stallId) {
        Stall stall = plugin.service().stall(stallId).orElse(null);
        Location location = stall == null || stall.vacant() ? null : plugin.stalls().visitLocation(stall);
        if (location == null || !plugin.hooks().stalls().canVisit(player, location)) {
            Text.error(player, "이 노점으로는 이동할 수 없습니다.");
            render(player);
            return;
        }
        player.closeInventory();
        player.teleport(location);
        Text.ok(player, "'" + stall.name() + "' 앞으로 이동했습니다.");
    }

    static String ownerName(UUID owner) {
        if (owner == null) {
            return "알 수 없음";
        }
        String name = Bukkit.getOfflinePlayer(owner).getName();
        return name == null ? "알 수 없음" : name;
    }
}
