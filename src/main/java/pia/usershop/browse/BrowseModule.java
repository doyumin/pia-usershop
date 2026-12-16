package pia.usershop.browse;

import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import pia.usershop.ShopCommand;
import pia.usershop.ShopModule;
import pia.usershop.UserShopPlugin;
import pia.usershop.core.SalesSummary;
import pia.usershop.core.Trade;
import pia.usershop.hook.WalletHook;
import pia.usershop.ui.Text;

import java.util.UUID;
import java.util.function.BiConsumer;

/** 검색 화면, 수령함, 판매 알림, 잔액 확인. */
public final class BrowseModule implements ShopModule, Listener {

    private static final long JOIN_DELAY_TICKS = 40L;

    private final UserShopPlugin plugin;

    public BrowseModule(UserShopPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        ShopCommand commands = plugin.commands();
        commands.setDefault(sender -> {
            if (sender instanceof Player player) {
                openSearch(player);
            } else {
                commands.sendHelp(sender);
            }
        });
        commands.register("search", new Sub("/ushop search [글자] — 노점 검색", (sender, args) -> {
            if (sender instanceof Player player) {
                SearchMenu.open(plugin, player, String.join(" ", args));
            } else {
                Text.error(sender, "게임 안에서만 쓸 수 있습니다.");
            }
        }));
        commands.register("mail", new Sub("/ushop mail — 수령함 열기", (sender, args) -> {
            if (sender instanceof Player player) {
                openMailbox(player);
            } else {
                Text.error(sender, "게임 안에서만 쓸 수 있습니다.");
            }
        }));
        commands.register("money", new Sub("/ushop money — 내 잔액 보기", (sender, args) -> {
            if (sender instanceof Player player) {
                WalletHook wallet = plugin.service().wallet();
                Text.info(player, "내 잔액: " + wallet.format(wallet.balance(player.getUniqueId())));
            } else {
                Text.error(sender, "게임 안에서만 쓸 수 있습니다.");
            }
        }));
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
    }

    /** 판매가 끝난 뒤 불린다. 판매자가 접속 중이면 알린다. */
    public void notifySale(Trade trade) {
        Player seller = plugin.getServer().getPlayer(trade.seller());
        if (seller == null) {
            return; // 접속할 때 요약으로 알린다
        }
        WalletHook wallet = plugin.service().wallet();
        Text.ok(seller, trade.name() + " " + trade.amount() + "개가 팔렸습니다 (+"
                + wallet.format(trade.sellerIncome()) + ")");
        plugin.service().store().markSalesSeen(trade.seller()); // 접속 요약에서 또 알리지 않는다
    }

    public void openSearch(Player player) {
        SearchMenu.open(plugin, player, null);
    }

    public void openMailbox(Player player) {
        MailMenu.open(plugin, player);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        UUID id = event.getPlayer().getUniqueId();
        plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            Player player = plugin.getServer().getPlayer(id);
            if (player != null) {
                welcome(player);
            }
        }, JOIN_DELAY_TICKS);
    }

    private void welcome(Player player) {
        try {
            SalesSummary summary = plugin.service().takeUnseenSales(player.getUniqueId());
            if (!summary.empty()) {
                Text.ok(player, "자리를 비운 동안 " + summary.trades() + "건 판매, 아이템 " + summary.items()
                        + "개, 수입 " + plugin.service().wallet().format(summary.income()));
            }
            int mails = plugin.service().store().mailCount(player.getUniqueId());
            if (mails > 0) {
                Text.info(player, "수령함에 받을 물건이 " + mails + "건 있습니다. /ushop mail");
            }
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("접속 알림 중 오류: " + ex.getMessage());
        }
    }

    /** 누구나 쓰는 하위 명령어. */
    private record Sub(String usage, BiConsumer<CommandSender, String[]> run) implements ShopCommand.Subcommand {
        @Override
        public String permission() {
            return null;
        }

        @Override
        public void execute(CommandSender sender, String[] args) {
            run.accept(sender, args);
        }
    }
}
