package pia.usershop.stall;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;
import pia.usershop.ShopModule;
import pia.usershop.UserShopPlugin;
import pia.usershop.api.StallCreateEvent;
import pia.usershop.core.ShopException;
import pia.usershop.core.ShopRules;
import pia.usershop.core.ShopService;
import pia.usershop.core.Stall;
import pia.usershop.core.StallKind;
import pia.usershop.ui.Text;

import java.util.List;
import java.util.UUID;

/**
 * 노점 블록과 노점 화면. 섬 노점 설치, 광장 상가 임대, 보호, 이름표, 구매·관리 화면, 임대 만료 처리를 맡는다.
 */
public final class StallModule implements ShopModule {

    private static final long TIMER_PERIOD_TICKS = 20L * 60;

    private final UserShopPlugin plugin;
    private final StallIndex index = new StallIndex();
    private final StallTags tags;
    private BukkitTask timer;

    public StallModule(UserShopPlugin plugin) {
        this.plugin = plugin;
        this.tags = new StallTags(plugin);
    }

    @Override
    public void enable() {
        reloadIndex();
        tags.removeOrphans();
        // 켜기 전에 이미 로드된 청크(스폰, 강제 로드)는 ChunkLoadEvent 가 오지 않으므로 여기서 블록도 맞춘다
        for (Stall stall : index.all()) {
            placeBlock(stall);
            tags.update(stall);
        }
        plugin.getServer().getPluginManager().registerEvents(new StallListener(plugin, this), plugin);
        tick();
        timer = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, TIMER_PERIOD_TICKS,
                TIMER_PERIOD_TICKS);
    }

    @Override
    public void disable() {
        if (timer != null) {
            timer.cancel();
            timer = null;
        }
        tags.removeAll();
    }

    @Override
    public void reload() {
        reloadIndex();
        for (Stall stall : index.all()) {
            tags.update(stall);
        }
    }

    private void reloadIndex() {
        index.clear();
        for (Stall stall : plugin.service().store().stalls()) {
            index.put(stall);
        }
    }

    // ================================================================ 다른 모듈이 부르는 메서드

    /** 노점 정보(이름·주인·임대 상태)가 바뀐 뒤 블록과 이름표를 다시 그린다. */
    public void refresh(Stall stall) {
        index.put(stall);
        placeBlock(stall);
        tags.update(stall);
    }

    /** 노점이 저장소에서 지워진 뒤 블록과 이름표를 없앤다. */
    public void removed(Stall stall) {
        index.remove(stall);
        tags.remove(stall);
        Block block = blockOf(stall);
        if (block != null && block.getType() == plugin.settings().stallBlock()) {
            block.setType(Material.AIR);
        }
    }

    /** 노점 화면을 연다. 주인이면 관리 화면, 아니면 구매 화면, 빈 광장 칸이면 임대 안내. */
    public void open(Player player, Stall stall) {
        Stall fresh = plugin.service().stall(stall.id()).orElse(null);
        if (fresh == null) {
            Text.error(player, ShopException.Reason.NOT_FOUND.message());
            return;
        }
        if (fresh.vacant()) {
            askRent(player, fresh);
        } else if (fresh.ownedBy(player.getUniqueId())) {
            ManageMenu.open(plugin, this, player, fresh);
        } else {
            BuyMenu.open(plugin, player, fresh);
        }
    }

    /** 검색 화면의 ‘이동’ 이 데려갈 위치 (노점 앞, 노점을 바라봄). 월드가 없으면 null. */
    public Location visitLocation(Stall stall) {
        World world = Bukkit.getWorld(stall.world());
        if (world == null) {
            return null;
        }
        int[][] sides = StallGeometry.SIDES;
        // 1순위: 발 디딜 바닥이 있고 몸이 들어갈 자리, 2순위: 몸이 들어갈 자리
        for (boolean needGround : new boolean[]{true, false}) {
            boolean[] open = new boolean[sides.length];
            for (int i = 0; i < sides.length; i++) {
                open[i] = standable(world, stall.x() + sides[i][0], stall.y(), stall.z() + sides[i][1], needGround);
            }
            int pick = StallGeometry.firstOpen(open);
            if (pick >= 0) {
                int dx = sides[pick][0];
                int dz = sides[pick][1];
                return new Location(world, stall.x() + 0.5 + dx, stall.y(), stall.z() + 0.5 + dz,
                        StallGeometry.yawFacingStall(dx, dz), 0f);
            }
        }
        return new Location(world, stall.x() + 0.5, stall.y() + 1, stall.z() + 0.5, 0f, 0f);
    }

    private static boolean standable(World world, int x, int y, int z, boolean needGround) {
        Block feet = world.getBlockAt(x, y, z);
        Block head = world.getBlockAt(x, y + 1, z);
        if (!feet.isPassable() || !head.isPassable() || feet.isLiquid() || head.isLiquid()) {
            return false;
        }
        return !needGround || !world.getBlockAt(x, y - 1, z).isPassable();
    }

    // ================================================================ 모듈 안에서 쓰는 도우미

    /** 노점 블록의 위치. 월드가 없으면 null. */
    Block blockOf(Stall stall) {
        World world = Bukkit.getWorld(stall.world());
        return world == null ? null : world.getBlockAt(stall.x(), stall.y(), stall.z());
    }

    /** 이 블록이 노점 블록이면 그 노점 (캐시에서). */
    Stall stallAt(Block block) {
        if (block.getType() != plugin.settings().stallBlock()) {
            return null;
        }
        return index.at(block.getWorld().getName(), block.getX(), block.getY(), block.getZ());
    }

    boolean isStall(Block block) {
        return stallAt(block) != null;
    }

    void chunkLoaded(World world, int chunkX, int chunkZ) {
        for (Stall stall : index.inChunk(world.getName(), chunkX, chunkZ)) {
            placeBlock(stall);
            tags.update(stall);
        }
    }

    void chunkUnloaded(World world, int chunkX, int chunkZ) {
        for (Stall stall : index.inChunk(world.getName(), chunkX, chunkZ)) {
            tags.remove(stall);
        }
    }

    /** 새로 만든 섬 노점을 등록한다 (블록은 호출 쪽이 이미 놓았다). */
    void created(Stall stall) {
        refresh(stall);
    }

    private void placeBlock(Stall stall) {
        World world = Bukkit.getWorld(stall.world());
        if (world == null || !world.isChunkLoaded(stall.x() >> 4, stall.z() >> 4)) {
            return;
        }
        Block block = world.getBlockAt(stall.x(), stall.y(), stall.z());
        Material material = plugin.settings().stallBlock();
        if (block.getType() != material) {
            block.setType(material);
        }
    }

    // ================================================================ 광장 임대

    private void askRent(Player player, Stall plot) {
        ShopRules rules = plugin.service().rules();
        long days = Math.max(1, rules.rentMillis() / ShopRules.DAY);
        String rent = plugin.service().wallet().format(rules.plazaRent());
        plugin.dialogs().confirm(player, "광장 상가 임대",
                "임대료 " + rent + "을 내고 " + days + "일 동안 이 칸을 빌립니다. 임대할까요?", "임대",
                () -> rent(player, plot.id()));
    }

    private void rent(Player player, long plotId) {
        try {
            Stall plot = plugin.service().stall(plotId)
                    .orElseThrow(() -> new ShopException(ShopException.Reason.NOT_FOUND));
            if (!plugin.playedEnough(player)) {
                Text.error(player, "노점을 열려면 누적 접속 시간이 " + plugin.settings().minPlaytimeMinutes()
                        + "분 이상이어야 합니다.");
                return;
            }
            Block block = blockOf(plot);
            if (block == null) {
                Text.error(player, ShopException.Reason.NOT_FOUND.message());
                return;
            }
            StallCreateEvent event = new StallCreateEvent(player, block, StallKind.PLAZA);
            plugin.getServer().getPluginManager().callEvent(event);
            if (event.isCancelled()) {
                return;
            }
            Stall rented = plugin.service().rentPlot(player.getUniqueId(), plotId, player.getName() + "의 가게");
            refresh(rented);
            Text.ok(player, "광장 상가를 임대했습니다. 임대 기간 " + Text.duration(rented.rentUntil() - plugin.service().now())
                    + ". 노점을 우클릭해서 물건을 올려 보세요.");
        } catch (ShopException ex) {
            Text.error(player, ex.getMessage());
        }
    }

    // ================================================================ 주기 작업

    /** 1분마다: 만료된 임대 정리, 만료 알림, 이름표의 남은 시간 갱신. */
    private void tick() {
        ShopService service = plugin.service();
        try {
            for (Stall expired : service.expirePlots()) {
                Stall vacant = service.stall(expired.id()).orElse(null);
                if (vacant != null) {
                    refresh(vacant);
                }
                Player tenant = expired.owner() == null ? null : Bukkit.getPlayer(expired.owner());
                if (tenant != null) {
                    Text.error(tenant, "광장 상가 임대가 만료되었습니다. 진열 물건은 수령함으로 옮겼습니다. (/ushop mail)");
                }
            }
            for (ShopService.PlotNotice notice : service.dueNotices()) {
                UUID owner = notice.stall().owner();
                Player tenant = owner == null ? null : Bukkit.getPlayer(owner);
                if (tenant != null) {
                    Text.info(tenant, notice.stage() == 1
                            ? "광장 상가 임대가 하루 남았습니다."
                            : "광장 상가 임대가 한 시간 남았습니다.");
                }
            }
            List<Stall> rented = service.store().rentedPlots();
            for (Stall stall : rented) {
                tags.update(stall);
            }
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("광장 상가 점검 중 오류: " + ex.getMessage());
        }
    }
}
