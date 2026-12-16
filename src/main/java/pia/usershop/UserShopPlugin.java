package pia.usershop;

import org.bukkit.Statistic;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import pia.usershop.admin.AdminModule;
import pia.usershop.browse.BrowseModule;
import pia.usershop.core.ShopService;
import pia.usershop.core.ShopStore;
import pia.usershop.hook.BuiltinWallet;
import pia.usershop.hook.Hooks;
import pia.usershop.item.ItemCodec;
import pia.usershop.item.ItemIdentity;
import pia.usershop.item.UserShopItems;
import pia.usershop.stall.StallModule;
import pia.usershop.ui.Dialogs;
import pia.usershop.ui.MenuListener;

import java.io.File;
import java.util.List;

/**
 * 유저상점 플러그인 진입점. 모듈을 묶기만 한다.
 * <ul>
 *   <li>{@link StallModule} — 노점 블록, 섬 노점 설치·철거, 광장 상가 임대, 구매·관리 화면 (pia.usershop.stall)</li>
 *   <li>{@link BrowseModule} — 검색 화면, 수령함, 판매 알림 (pia.usershop.browse)</li>
 *   <li>{@link AdminModule} — 관리자 명령어, 테스트 지갑, 거래 기록 (pia.usershop.admin)</li>
 * </ul>
 * 규칙과 거래는 Bukkit 에 의존하지 않는 {@link ShopService} 가 맡는다.
 */
public final class UserShopPlugin extends JavaPlugin {

    private ShopSettings settings;
    private ShopStore store;
    private ShopService service;
    private Hooks hooks;
    private ItemCodec codec;
    private UserShopItems items;
    private Dialogs dialogs;
    private ShopCommand command;
    private StallModule stalls;
    private BrowseModule browse;
    private AdminModule admin;
    private List<ShopModule> modules = List.of();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        settings = ShopSettings.load(getConfig(), getLogger());
        ItemIdentity identity = new ItemIdentity(getConfig().getString("item-format.namespace", "pia"));
        codec = new ItemCodec(identity, () -> settings.bannedItems());
        items = new UserShopItems(identity);

        File file = new File(getDataFolder(), "shop.db");
        store = new ShopStore("jdbc:sqlite:" + file.getAbsolutePath());
        hooks = new Hooks(new BuiltinWallet(store));
        service = new ShopService(store, () -> settings.rules(), hooks::wallet, System::currentTimeMillis);
        dialogs = new Dialogs(this);
        command = new ShopCommand();

        getServer().getPluginManager().registerEvents(new MenuListener(this), this);
        stalls = new StallModule(this);
        browse = new BrowseModule(this);
        admin = new AdminModule(this);
        modules = List.of(stalls, browse, admin);
        modules.forEach(ShopModule::enable);

        registerCommand("ushop", "유저상점", List.of("usershop", "유저상점"), command);
        getLogger().info("유저상점 활성화: 노점 " + store.stalls().size() + "개");
    }

    @Override
    public void onDisable() {
        for (ShopModule module : modules) {
            try {
                module.disable();
            } catch (RuntimeException ex) {
                getLogger().warning("모듈 종료 중 오류: " + ex.getMessage());
            }
        }
        if (store != null) {
            store.close();
        }
    }

    /** config.yml 을 다시 읽는다 (/ushop admin reload). */
    public void reloadAll() {
        reloadConfig();
        settings = ShopSettings.load(getConfig(), getLogger());
        modules.forEach(ShopModule::reload);
    }

    /** 노점을 열 수 있을 만큼 접속했는지 (pia.usershop.bypass 면 항상 true). */
    public boolean playedEnough(Player player) {
        if (player.hasPermission("pia.usershop.bypass")) {
            return true;
        }
        long minutes = player.getStatistic(Statistic.PLAY_ONE_MINUTE) / 20L / 60L;
        return minutes >= settings.minPlaytimeMinutes();
    }

    public ShopSettings settings() {
        return settings;
    }

    public ShopService service() {
        return service;
    }

    public Hooks hooks() {
        return hooks;
    }

    public ItemCodec codec() {
        return codec;
    }

    public UserShopItems items() {
        return items;
    }

    public Dialogs dialogs() {
        return dialogs;
    }

    public ShopCommand commands() {
        return command;
    }

    public StallModule stalls() {
        return stalls;
    }

    public BrowseModule browse() {
        return browse;
    }
}
