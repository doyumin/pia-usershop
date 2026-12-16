package pia.usershop.ui;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

import java.time.Duration;
import java.util.List;
import java.util.function.Consumer;

/**
 * Paper 다이얼로그 화면 도우미 (가격·이름 입력, 확인). 버튼 처리는 서버 메인 스레드에서 부른다.
 */
public final class Dialogs {

    private static final ClickCallback.Options ONCE = ClickCallback.Options.builder()
            .uses(1).lifetime(Duration.ofMinutes(5)).build();

    private final Plugin plugin;

    public Dialogs(Plugin plugin) {
        this.plugin = plugin;
    }

    /**
     * 글자 한 줄을 입력받는다.
     *
     * @param onSubmit 확인을 누르면 입력값(앞뒤 공백 제거)으로 불린다. 취소하면 불리지 않는다
     */
    public void askText(Player player, String title, String body, String label, String initial, int maxLength,
                        Consumer<String> onSubmit) {
        ActionButton ok = ActionButton.builder(Component.text("확인", NamedTextColor.GREEN))
                .action(DialogAction.customClick((view, audience) -> {
                    String value = view.getText("value");
                    runSync(() -> onSubmit.accept(value == null ? "" : value.strip()));
                }, ONCE))
                .build();
        ActionButton cancel = ActionButton.builder(Component.text("취소")).build();
        Dialog dialog = Dialog.create(factory -> factory.empty()
                .base(DialogBase.builder(Component.text(title))
                        .body(body == null ? List.of() : List.of(DialogBody.plainMessage(Component.text(body))))
                        .inputs(List.of(DialogInput.text("value", Component.text(label))
                                .initial(initial == null ? "" : initial)
                                .maxLength(maxLength)
                                .build()))
                        .build())
                .type(DialogType.confirmation(ok, cancel)));
        player.showDialog(dialog);
    }

    /** 숫자(1 이상의 정수)를 입력받는다. 숫자가 아니면 오류 메시지를 보낸다. 쉼표는 무시한다. */
    public void askNumber(Player player, String title, String body, String label, Long initial,
                          Consumer<Long> onSubmit) {
        askText(player, title, body, label, initial == null ? "" : String.valueOf(initial), 12, text -> {
            Long value = parsePositive(text);
            if (value == null) {
                Text.error(player, "1 이상의 숫자로 입력해 주세요.");
                return;
            }
            onSubmit.accept(value);
        });
    }

    /** 예/아니오 확인. */
    public void confirm(Player player, String title, String body, String yesLabel, Runnable onYes) {
        ActionButton yes = ActionButton.builder(Component.text(yesLabel, NamedTextColor.GREEN))
                .action(DialogAction.customClick((view, audience) -> runSync(onYes), ONCE))
                .build();
        ActionButton no = ActionButton.builder(Component.text("취소")).build();
        Dialog dialog = Dialog.create(factory -> factory.empty()
                .base(DialogBase.builder(Component.text(title))
                        .body(List.of(DialogBody.plainMessage(Component.text(body))))
                        .build())
                .type(DialogType.confirmation(yes, no)));
        player.showDialog(dialog);
    }

    static Long parsePositive(String text) {
        if (text == null) {
            return null;
        }
        String digits = text.replace(",", "").replace(" ", "");
        if (digits.isEmpty() || digits.length() > 12 || !digits.chars().allMatch(Character::isDigit)) {
            return null;
        }
        long value = Long.parseLong(digits);
        return value >= 1 ? value : null;
    }

    private void runSync(Runnable task) {
        if (plugin.getServer().isPrimaryThread()) {
            task.run();
        } else {
            plugin.getServer().getScheduler().runTask(plugin, task);
        }
    }
}
