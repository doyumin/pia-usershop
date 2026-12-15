package pia.usershop;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * /ushop &lt;하위명령&gt;. 각 모듈이 {@link #register} 로 하위 명령어를 추가한다.
 * 하위 명령어 없이 치면 {@link #setDefault} 로 정한 동작(검색 화면)을 한다.
 */
public final class ShopCommand implements BasicCommand {

    /** 하위 명령어. permission 이 null 이면 누구나. */
    public interface Subcommand {
        String permission();

        /** 도움말 한 줄 (예: "/ushop mail — 수령함 열기"). */
        String usage();

        void execute(CommandSender sender, String[] args);

        default Collection<String> suggest(CommandSender sender, String[] args) {
            return List.of();
        }
    }

    public static final String ADMIN = "pia.usershop.admin";

    private final Map<String, Subcommand> subcommands = new TreeMap<>();
    private Consumer<CommandSender> defaultAction = this::sendHelp;

    public void register(String name, Subcommand subcommand) {
        subcommands.put(name.toLowerCase(), subcommand);
    }

    public void setDefault(Consumer<CommandSender> action) {
        this.defaultAction = action;
    }

    @Override
    public void execute(CommandSourceStack source, String[] args) {
        CommandSender sender = source.getSender();
        if (args.length == 0) {
            defaultAction.accept(sender);
            return;
        }
        Subcommand sub = subcommands.get(args[0].toLowerCase());
        if (sub == null || !allowed(sender, sub)) {
            sendHelp(sender);
            return;
        }
        sub.execute(sender, Arrays.copyOfRange(args, 1, args.length));
    }

    @Override
    public Collection<String> suggest(CommandSourceStack source, String[] args) {
        CommandSender sender = source.getSender();
        if (args.length <= 1) {
            String prefix = args.length == 0 ? "" : args[0].toLowerCase();
            List<String> names = new ArrayList<>();
            subcommands.forEach((name, sub) -> {
                if (name.startsWith(prefix) && allowed(sender, sub)) {
                    names.add(name);
                }
            });
            return names;
        }
        Subcommand sub = subcommands.get(args[0].toLowerCase());
        if (sub == null || !allowed(sender, sub)) {
            return List.of();
        }
        return sub.suggest(sender, Arrays.copyOfRange(args, 1, args.length));
    }

    private static boolean allowed(CommandSender sender, Subcommand sub) {
        return sub.permission() == null || sender.hasPermission(sub.permission());
    }

    public void sendHelp(CommandSender sender) {
        sender.sendMessage(Component.text("유저상점 명령어", NamedTextColor.GOLD));
        subcommands.values().stream()
                .filter(sub -> allowed(sender, sub))
                .forEach(sub -> sender.sendMessage(Component.text(sub.usage(), NamedTextColor.YELLOW)));
    }
}
