package pia.usershop.admin;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import pia.usershop.ShopCommand;
import pia.usershop.ShopModule;
import pia.usershop.UserShopPlugin;
import pia.usershop.browse.TimeFormat;
import pia.usershop.core.ShopException;
import pia.usershop.core.Stall;
import pia.usershop.core.Trade;
import pia.usershop.hook.WalletHook;
import pia.usershop.item.Inventories;
import pia.usershop.ui.Text;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 관리자 명령어(/ushop admin ...), 테스트 지갑 조작, 거래 기록 조회. 콘솔에서도 쓸 수 있다. */
public final class AdminModule implements ShopModule {

    private static final int PAGE_SIZE = 10;
    private static final List<String> ACTIONS = List.of("permit", "money", "plot", "remove", "list", "ban",
            "unban", "log", "reload", "expire", "rent");

    private final UserShopPlugin plugin;

    public AdminModule(UserShopPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public void enable() {
        int deleted = plugin.service().pruneTrades(plugin.settings().retentionMillis());
        plugin.getLogger().info("오래된 거래 기록 " + deleted + "건을 지웠습니다.");
        plugin.commands().register("admin", new AdminCommand());
    }

    // ================================================================ 명령어

    private final class AdminCommand implements ShopCommand.Subcommand {
        @Override
        public String permission() {
            return ShopCommand.ADMIN;
        }

        @Override
        public String usage() {
            return "/ushop admin <permit|money|plot|remove|list|ban|unban|log|reload|expire> — 관리자 명령어";
        }

        @Override
        public void execute(CommandSender sender, String[] args) {
            if (args.length == 0) {
                help(sender);
                return;
            }
            String[] rest = java.util.Arrays.copyOfRange(args, 1, args.length);
            try {
                switch (args[0].toLowerCase()) {
                    case "permit" -> permit(sender, rest);
                    case "money" -> money(sender, rest);
                    case "plot" -> plot(sender, rest);
                    case "remove" -> removeStall(sender, rest);
                    case "list" -> list(sender, rest);
                    case "ban" -> ban(sender, rest);
                    case "unban" -> unban(sender, rest);
                    case "log" -> log(sender, rest);
                    case "reload" -> {
                        plugin.reloadAll();
                        Text.ok(sender, "설정을 다시 읽었습니다.");
                    }
                    case "expire" -> expire(sender);
                    case "rent" -> rent(sender, rest);
                    default -> help(sender);
                }
            } catch (ShopException ex) {
                Text.error(sender, ex.getMessage());
            }
        }

        @Override
        public Collection<String> suggest(CommandSender sender, String[] args) {
            if (args.length <= 1) {
                return AdminArgs.filterPrefix(ACTIONS, args.length == 0 ? "" : args[0]);
            }
            String last = args[args.length - 1];
            return switch (args[0].toLowerCase()) {
                case "permit", "ban", "unban", "log" -> args.length == 2
                        ? AdminArgs.filterPrefix(onlineNames(), last) : List.of();
                case "money" -> {
                    if (args.length == 2) {
                        yield AdminArgs.filterPrefix(List.of("give", "take", "set", "show"), last);
                    }
                    yield args.length == 3 ? AdminArgs.filterPrefix(onlineNames(), last) : List.<String>of();
                }
                case "plot" -> args.length == 2
                        ? AdminArgs.filterPrefix(List.of("add", "remove"), last) : List.<String>of();
                default -> List.<String>of();
            };
        }
    }

    private void help(CommandSender sender) {
        Text.info(sender, "/ushop admin permit [플레이어] [개수] — 노점 개설권 지급");
        Text.info(sender, "/ushop admin money give|take|set|show <플레이어> [금액] — 테스트 지갑");
        Text.info(sender, "/ushop admin plot add [<월드> <x> <y> <z>] — 광장 상가 칸 추가");
        Text.info(sender, "/ushop admin plot remove|remove [<노점 번호>] — 노점 강제 철거");
        Text.info(sender, "/ushop admin list [쪽] — 노점 목록");
        Text.info(sender, "/ushop admin ban <플레이어> [사유] / unban <플레이어> — 거래 정지");
        Text.info(sender, "/ushop admin log <플레이어> [쪽] — 거래 기록");
        Text.info(sender, "/ushop admin reload / expire — 설정 다시 읽기 / 임대 만료 즉시 처리");
        Text.info(sender, "/ushop admin rent <노점 번호> <분> — (테스트) 임대 남은 시간 맞추기");
    }

    // ================================================================ permit

    private void permit(CommandSender sender, String[] args) {
        Player target;
        long amount = 1;
        String name = null;
        String amountText = null;
        if (args.length >= 2) {
            name = args[0];
            amountText = args[1];
        } else if (args.length == 1) {
            if (AdminArgs.parseAmount(args[0], false) != null && sender instanceof Player) {
                amountText = args[0];
            } else {
                name = args[0];
            }
        }
        if (name == null) {
            if (!(sender instanceof Player self)) {
                Text.error(sender, "콘솔에서는 플레이어 이름을 적어 주세요. 예: /ushop admin permit <플레이어> [개수]");
                return;
            }
            target = self;
        } else {
            target = Bukkit.getPlayerExact(name);
            if (target == null) {
                Text.error(sender, "접속 중인 플레이어가 아닙니다: " + name);
                return;
            }
        }
        if (amountText != null) {
            Long parsed = AdminArgs.parseAmount(amountText, false);
            if (parsed == null || parsed > 64 * 36) {
                Text.error(sender, "개수는 1 이상의 숫자로 적어 주세요.");
                return;
            }
            amount = parsed;
        }
        var template = plugin.items().permit(plugin.settings().permitMaterial(), 1);
        Inventories.give(target, template, (int) amount);
        Text.ok(sender, target.getName() + " 님에게 노점 개설권 " + amount + "개를 주었습니다.");
        if (target != sender) {
            Text.info(target, "노점 개설권 " + amount + "개를 받았습니다.");
        }
    }

    // ================================================================ money

    private void money(CommandSender sender, String[] args) {
        if (!plugin.hooks().usingBuiltinWallet()) {
            Text.error(sender, "경제 플러그인이 연결되어 있습니다. 돈은 그쪽 명령어로 다뤄 주세요.");
            return;
        }
        if (args.length < 2) {
            Text.error(sender, "사용법: /ushop admin money give|take|set|show <플레이어> [금액]");
            return;
        }
        String action = args[0].toLowerCase();
        OfflinePlayer target = resolve(args[1]);
        if (target == null) {
            Text.error(sender, "알 수 없는 플레이어입니다: " + args[1]);
            return;
        }
        var wallet = plugin.hooks().builtinWallet();
        UUID id = target.getUniqueId();
        String who = args[1];
        if (action.equals("show")) {
            Text.info(sender, who + " 님의 잔액: " + wallet.format(wallet.balance(id)));
            return;
        }
        boolean set = action.equals("set");
        if (!set && !action.equals("give") && !action.equals("take")) {
            Text.error(sender, "사용법: /ushop admin money give|take|set|show <플레이어> [금액]");
            return;
        }
        Long amount = args.length >= 3 ? AdminArgs.parseAmount(args[2], set) : null;
        if (amount == null) {
            Text.error(sender, "금액을 " + (set ? "0 이상" : "1 이상") + "의 숫자로 적어 주세요.");
            return;
        }
        try {
            switch (action) {
                case "give" -> wallet.deposit(id, amount);
                case "take" -> {
                    if (!wallet.withdraw(id, amount)) {
                        Text.error(sender, who + " 님의 잔액이 모자랍니다. (" + wallet.format(wallet.balance(id)) + ")");
                        return;
                    }
                }
                default -> wallet.set(id, amount);
            }
        } catch (ArithmeticException ex) {
            Text.error(sender, "금액이 너무 큽니다.");
            return;
        }
        Text.ok(sender, who + " 님의 잔액: " + wallet.format(wallet.balance(id)));
    }

    // ================================================================ plot / remove

    private void plot(CommandSender sender, String[] args) {
        if (args.length == 0) {
            Text.error(sender, "사용법: /ushop admin plot add|remove");
            return;
        }
        String[] rest = java.util.Arrays.copyOfRange(args, 1, args.length);
        switch (args[0].toLowerCase()) {
            case "add" -> plotAdd(sender, rest);
            case "remove" -> removeStall(sender, rest);
            default -> Text.error(sender, "사용법: /ushop admin plot add|remove");
        }
    }

    private void plotAdd(CommandSender sender, String[] args) {
        String world;
        int x;
        int y;
        int z;
        if (args.length >= 4) {
            Integer px = AdminArgs.parseInt(args[1]);
            Integer py = AdminArgs.parseInt(args[2]);
            Integer pz = AdminArgs.parseInt(args[3]);
            World w = Bukkit.getWorld(args[0]);
            if (w == null || px == null || py == null || pz == null) {
                Text.error(sender, "사용법: /ushop admin plot add <월드> <x> <y> <z> (월드 이름과 좌표를 확인해 주세요)");
                return;
            }
            world = w.getName();
            x = px;
            y = py;
            z = pz;
        } else if (sender instanceof Player player) {
            Block target = player.getTargetBlockExact(6);
            if (target == null) {
                Text.error(sender, "6칸 안에서 바라보고 있는 블록이 없습니다. 노점을 놓을 바닥을 바라봐 주세요.");
                return;
            }
            // 바라본 블록 위에 노점이 선다
            world = target.getWorld().getName();
            x = target.getX();
            y = target.getY() + 1;
            z = target.getZ();
        } else {
            Text.error(sender, "콘솔에서는 좌표가 필요합니다: /ushop admin plot add <월드> <x> <y> <z>");
            return;
        }
        Stall plot = plugin.service().createPlot(world, x, y, z);
        plugin.stalls().refresh(plot);
        Text.ok(sender, "광장 상가 칸 #" + plot.id() + " 을 만들었습니다. (" + world + " " + x + " " + y + " " + z + ")");
    }

    private void removeStall(CommandSender sender, String[] args) {
        Stall stall;
        if (args.length >= 1) {
            Long id = AdminArgs.parseAmount(args[0], false);
            stall = id == null ? null : plugin.service().stall(id).orElse(null);
            if (stall == null) {
                Text.error(sender, "그 번호의 노점이 없습니다: " + args[0]);
                return;
            }
        } else if (sender instanceof Player player) {
            Block target = player.getTargetBlockExact(6);
            Optional<Stall> found = target == null ? Optional.empty()
                    : plugin.service().stallAt(target.getWorld().getName(), target.getX(), target.getY(), target.getZ());
            if (found.isEmpty()) {
                Text.error(sender, "바라보고 있는 블록이 노점이 아닙니다.");
                return;
            }
            stall = found.get();
        } else {
            Text.error(sender, "콘솔에서는 노점 번호가 필요합니다: /ushop admin remove <노점 번호>");
            return;
        }
        Stall removed = plugin.service().forceRemove(stall.id(), "관리자 철거");
        plugin.stalls().removed(removed);
        Text.ok(sender, "노점 #" + removed.id() + " (" + removed.name() + ") 을 철거했습니다.");
        Player owner = removed.owner() == null ? null : Bukkit.getPlayer(removed.owner());
        if (owner != null) {
            Text.error(owner, "관리자가 노점을 철거했습니다. 진열 물건은 수령함으로 옮겼습니다. (/ushop mail)");
        }
    }

    // ================================================================ list / ban / log

    private void list(CommandSender sender, String[] args) {
        List<Stall> stalls = plugin.service().store().stalls();
        int total = stalls.size();
        int pages = Math.max(1, (total + PAGE_SIZE - 1) / PAGE_SIZE);
        int page = Math.min(AdminArgs.pageIndex(args, 0), pages - 1);
        Text.info(sender, "노점 " + total + "개 (" + (page + 1) + "/" + pages + " 쪽)");
        long now = plugin.service().now();
        for (Stall s : stalls.subList(page * PAGE_SIZE, Math.min(total, (page + 1) * PAGE_SIZE))) {
            String owner = s.vacant() ? "비어 있음" : nameOf(s.owner());
            String rent = s.rentUntil() > 0 ? ", 임대 " + Text.duration(s.rentUntil() - now) + " 남음" : "";
            Text.info(sender, "#" + s.id() + " " + (s.kind() == pia.usershop.core.StallKind.PLAZA ? "광장" : "섬")
                    + " | " + owner + " | " + s.world() + " " + s.x() + " " + s.y() + " " + s.z()
                    + " | " + s.name() + rent);
        }
    }

    private void ban(CommandSender sender, String[] args) {
        if (args.length < 1) {
            Text.error(sender, "사용법: /ushop admin ban <플레이어> [사유]");
            return;
        }
        OfflinePlayer target = resolve(args[0]);
        if (target == null) {
            Text.error(sender, "알 수 없는 플레이어입니다: " + args[0]);
            return;
        }
        String reason = AdminArgs.joinFrom(args, 1);
        plugin.service().ban(target.getUniqueId(), reason.isEmpty() ? "관리자 조치" : reason);
        Text.ok(sender, args[0] + " 님의 거래를 정지했습니다.");
    }

    private void unban(CommandSender sender, String[] args) {
        if (args.length < 1) {
            Text.error(sender, "사용법: /ushop admin unban <플레이어>");
            return;
        }
        OfflinePlayer target = resolve(args[0]);
        if (target == null) {
            Text.error(sender, "알 수 없는 플레이어입니다: " + args[0]);
            return;
        }
        if (plugin.service().unban(target.getUniqueId())) {
            Text.ok(sender, args[0] + " 님의 거래 정지를 풀었습니다.");
        } else {
            Text.error(sender, args[0] + " 님은 거래가 정지된 상태가 아닙니다.");
        }
    }

    private void log(CommandSender sender, String[] args) {
        if (args.length < 1) {
            Text.error(sender, "사용법: /ushop admin log <플레이어> [쪽]");
            return;
        }
        OfflinePlayer target = resolve(args[0]);
        if (target == null) {
            Text.error(sender, "알 수 없는 플레이어입니다: " + args[0]);
            return;
        }
        UUID id = target.getUniqueId();
        int page = AdminArgs.pageIndex(args, 1);
        List<Trade> trades = plugin.service().trades(id, page * PAGE_SIZE, PAGE_SIZE);
        if (trades.isEmpty()) {
            Text.info(sender, "거래 기록이 없습니다. (" + (page + 1) + " 쪽)");
            return;
        }
        WalletHook wallet = plugin.service().wallet();
        Text.info(sender, args[0] + " 님의 거래 기록 (" + (page + 1) + " 쪽)");
        for (Trade t : trades) {
            boolean sold = t.seller().equals(id);
            UUID other = sold ? t.buyer() : t.seller();
            Text.info(sender, TimeFormat.format(t.time()) + " | " + (sold ? "판매" : "구매") + " | "
                    + nameOf(other) + " | " + t.name() + " ×" + t.amount() + " | 합계 " + wallet.format(t.total())
                    + " | 수수료 " + wallet.format(t.fee()));
        }
    }

    private void expire(CommandSender sender) {
        List<Stall> expired = plugin.service().expirePlots();
        for (Stall old : expired) {
            plugin.service().stall(old.id()).ifPresent(plugin.stalls()::refresh);
            Player tenant = old.owner() == null ? null : Bukkit.getPlayer(old.owner());
            if (tenant != null) {
                Text.error(tenant, "광장 상가 임대가 만료되었습니다. 진열 물건은 수령함으로 옮겼습니다. (/ushop mail)");
            }
        }
        Text.ok(sender, "만료된 광장 상가 " + expired.size() + "칸을 정리했습니다.");
    }

    private void rent(CommandSender sender, String[] args) {
        if (args.length < 2) {
            Text.error(sender, "/ushop admin rent <노점 번호> <분>");
            return;
        }
        long id;
        long minutes;
        try {
            id = Long.parseLong(args[0]);
            minutes = Long.parseLong(args[1]);
        } catch (NumberFormatException ex) {
            Text.error(sender, "숫자로 입력해 주세요.");
            return;
        }
        if (minutes < 0 || minutes > 60L * 24 * 365) {
            Text.error(sender, "0 ~ 525600 분 사이로 입력해 주세요.");
            return;
        }
        try {
            Stall stall = plugin.service().setRentRemaining(id, minutes * 60_000L);
            plugin.stalls().refresh(stall);
            Text.ok(sender, "노점 #" + id + " 의 임대 남은 시간을 " + minutes + "분으로 맞췄습니다. "
                    + "1분마다 만료와 알림을 확인합니다.");
        } catch (ShopException ex) {
            Text.error(sender, ex.getMessage());
        }
    }

    // ================================================================ 도우미

    /** 접속 중이거나 서버가 아는(캐시된) 플레이어. 없으면 null. */
    private static OfflinePlayer resolve(String name) {
        Player online = Bukkit.getPlayerExact(name);
        return online != null ? online : Bukkit.getOfflinePlayerIfCached(name);
    }

    private static String nameOf(UUID id) {
        if (id == null) {
            return "알 수 없음";
        }
        String name = Bukkit.getOfflinePlayer(id).getName();
        return name == null ? "알 수 없음" : name;
    }

    private static List<String> onlineNames() {
        List<String> names = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            names.add(p.getName());
        }
        return names;
    }
}
