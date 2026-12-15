package pia.usershop.ui;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.command.CommandSender;

import java.time.Duration;

/** 메시지·아이템 설명 글자 도우미. 모든 채팅 메시지는 앞에 [유저상점] 을 붙인다. */
public final class Text {

    private static final Component PREFIX = Component.text("[유저상점] ", NamedTextColor.GOLD);

    private Text() {
    }

    public static void info(CommandSender to, String message) {
        to.sendMessage(PREFIX.append(Component.text(message, NamedTextColor.WHITE)));
    }

    public static void ok(CommandSender to, String message) {
        to.sendMessage(PREFIX.append(Component.text(message, NamedTextColor.GREEN)));
    }

    public static void error(CommandSender to, String message) {
        to.sendMessage(PREFIX.append(Component.text(message, NamedTextColor.RED)));
    }

    /** 아이템 이름·설명용: 기울임 없는 한 줄. */
    public static Component line(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    public static Component line(String text) {
        return line(text, NamedTextColor.GRAY);
    }

    /** 남은 시간 (예: "6일 23시간", "45분"). */
    public static String duration(long millis) {
        Duration d = Duration.ofMillis(Math.max(0, millis));
        long days = d.toDays();
        long hours = d.toHoursPart();
        long minutes = d.toMinutesPart();
        if (days > 0) {
            return days + "일 " + hours + "시간";
        }
        if (hours > 0) {
            return hours + "시간 " + minutes + "분";
        }
        return Math.max(1, minutes) + "분";
    }
}
